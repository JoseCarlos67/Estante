package com.carlos.estante.data.remote

import com.carlos.estante.domain.StatusTransitionHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

class BookLookupService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val isbnCache = ConcurrentHashMap<String, List<BookSearchResult>>()
    private val pageCountCache = ConcurrentHashMap<String, Int>()
    private val googleBooksBlockedUntilMillis = AtomicLong(0L)

    /**
     * Searches by ISBN (if the query is a valid ISBN-10 or ISBN-13) or by title/author.
     */
    suspend fun search(query: String): Result<List<BookSearchResult>> = withContext(Dispatchers.IO) {
        try {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@withContext Result.success(emptyList())

            val normalizedIsbn = StatusTransitionHelper.normalizeIsbn(trimmed)
            val result = if (normalizedIsbn != null) {
                lookupByIsbn(normalizedIsbn).getOrThrow()
            } else {
                coroutineScope {
                    val googleDeferred = async { searchGoogleBooks(trimmed) }
                    val openLibraryDeferred = async { searchOpenLibrary(trimmed) }
                    val google = googleDeferred.await()
                    val openLibrary = openLibraryDeferred.await()

                    val merged = mutableListOf<BookSearchResult>()
                    merged.addAll(google)
                    openLibrary.forEach { olItem ->
                        val alreadyPresent = merged.any { existing ->
                            (existing.isbn != null && existing.isbn == olItem.isbn) ||
                                (existing.title.equals(olItem.title, ignoreCase = true) &&
                                    existing.authors.equals(olItem.authors, ignoreCase = true))
                        }
                        if (!alreadyPresent) merged.add(olItem)
                    }
                    merged.take(20)
                }
            }
            Result.success(result)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    /**
     * Exact edition lookup by ISBN (used by barcode scanner and ISBN search).
     * Queries BrasilAPI, Google Books (if not rate-limited), and Open Library in parallel,
     * merging the best cover and page count automatically.
     */
    suspend fun lookupByIsbn(rawIsbn: String): Result<List<BookSearchResult>> = withContext(Dispatchers.IO) {
        try {
            val isbn = StatusTransitionHelper.normalizeIsbn(rawIsbn) ?: rawIsbn.trim()
            isbnCache[isbn]?.let { return@withContext Result.success(it) }

            val results = mutableListOf<BookSearchResult>()

            val (brasilApiBook, googleResults, openLibraryBook) = coroutineScope {
                val brasilDeferred = async { fetchBrasilApi(isbn) }
                val googleDeferred = async { searchGoogleBooks("isbn:$isbn") }
                val openLibraryDeferred = async { fetchOpenLibrary(isbn) }
                Triple(
                    brasilDeferred.await(),
                    googleDeferred.await(),
                    openLibraryDeferred.await()
                )
            }

            val googleCover = googleResults.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl
            val googlePages = googleResults.firstOrNull { it.totalPages > 0 }?.totalPages ?: 0

            if (brasilApiBook != null) {
                val resolvedCover = brasilApiBook.coverUrl?.takeIf { it.isNotBlank() }
                    ?: openLibraryBook?.coverUrl?.takeIf { it.isNotBlank() }
                    ?: resolveCoverUrlInternal(
                        isbn = brasilApiBook.isbn ?: isbn,
                        title = brasilApiBook.title,
                        publisher = brasilApiBook.publisher,
                        preferredCover = googleCover
                    )
                val resolvedPages = when {
                    brasilApiBook.totalPages > 0 -> brasilApiBook.totalPages
                    (openLibraryBook?.totalPages ?: 0) > 0 -> openLibraryBook!!.totalPages
                    googlePages > 0 -> googlePages
                    else -> resolvePageCountInternal(
                        isbn = brasilApiBook.isbn ?: isbn,
                        title = brasilApiBook.title,
                        authors = brasilApiBook.authors
                    )
                }
                results.add(
                    brasilApiBook.copy(
                        coverUrl = resolvedCover,
                        totalPages = resolvedPages
                    )
                )
            }

            googleResults.forEachIndexed { index, item ->
                if (results.none { it.isbn == item.isbn && it.title.equals(item.title, ignoreCase = true) }) {
                    val allowNetworkFallback = index < 3
                    val resolvedCover = item.coverUrl?.takeIf { it.isNotBlank() }
                        ?: openLibraryBook?.coverUrl?.takeIf { it.isNotBlank() }
                        ?: if (allowNetworkFallback) resolveCoverUrlInternal(item.isbn ?: isbn, item.title) else null
                    val resolvedPages = when {
                        item.totalPages > 0 -> item.totalPages
                        (openLibraryBook?.totalPages ?: 0) > 0 -> openLibraryBook!!.totalPages
                        allowNetworkFallback -> resolvePageCountInternal(item.isbn ?: isbn, item.title, item.authors)
                        else -> 0
                    }
                    results.add(item.copy(coverUrl = resolvedCover, totalPages = resolvedPages))
                }
            }

            if (results.isEmpty() && openLibraryBook != null) {
                val resolvedCover = openLibraryBook.coverUrl?.takeIf { it.isNotBlank() }
                    ?: resolveCoverUrlInternal(openLibraryBook.isbn ?: isbn, openLibraryBook.title)
                val resolvedPages = if (openLibraryBook.totalPages > 0) {
                    openLibraryBook.totalPages
                } else {
                    resolvePageCountInternal(openLibraryBook.isbn ?: isbn, openLibraryBook.title, openLibraryBook.authors)
                }
                results.add(openLibraryBook.copy(coverUrl = resolvedCover, totalPages = resolvedPages))
            }

            if (results.isNotEmpty() && isbnCache.size < MAX_CACHE_ENTRIES) {
                isbnCache[isbn] = results
            }
            Result.success(results)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    /**
     * Public cover resolver used to backfill covers for books already saved without a coverUrl.
     */
    suspend fun resolveCoverUrl(
        isbn: String?,
        title: String,
        publisher: String? = null
    ): String? = withContext(Dispatchers.IO) {
        resolveCoverUrlInternal(isbn = isbn, title = title, publisher = publisher)
    }

    /**
     * Public page-count resolver used to backfill missing totalPages (via Open Library ISBN API
     * and Open Library search `number_of_pages_median`).
     */
    suspend fun resolvePageCount(
        isbn: String?,
        title: String,
        authors: String? = null
    ): Int = withContext(Dispatchers.IO) {
        resolvePageCountInternal(isbn = isbn, title = title, authors = authors)
    }

    private fun resolvePageCountInternal(
        isbn: String?,
        title: String,
        authors: String? = null
    ): Int {
        val cacheKey = "${isbn.orEmpty()}|${title.trim().lowercase()}"
        pageCountCache[cacheKey]?.let { return it }

        // 1. Open Library exact ISBN lookup
        val cleanIsbn = isbn?.let { StatusTransitionHelper.normalizeIsbn(it) }
        if (cleanIsbn != null) {
            val exactPages = fetchOpenLibrary(cleanIsbn)?.totalPages ?: 0
            if (exactPages > 0) {
                if (pageCountCache.size < MAX_CACHE_ENTRIES) pageCountCache[cacheKey] = exactPages
                return exactPages
            }
        }

        // 2. Clean title (remove series tags like "(O Senhor dos Anéis #1)" or subtitles)
        val cleanTitle = cleanTitleForSearch(title)
        if (cleanTitle.isEmpty()) return 0

        val primaryAuthor = authors
            ?.substringBefore(",")
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals("Autor desconhecido", ignoreCase = true) }

        val resolved = (primaryAuthor?.let { fetchOpenLibraryPagesByQuery("$cleanTitle $it") }?.takeIf { it > 0 }
            ?: fetchOpenLibraryPagesByQuery(cleanTitle)?.takeIf { it > 0 })
            ?: 0

        if (resolved > 0 && pageCountCache.size < MAX_CACHE_ENTRIES) {
            pageCountCache[cacheKey] = resolved
        }
        return resolved
    }

    private fun cleanTitleForSearch(rawTitle: String): String {
        return rawTitle
            .replace(Regex("""\s*\([^)]*\)"""), "")
            .substringBefore(":")
            .replace(Regex("""#\d+"""), "")
            .trim()
            .ifBlank { rawTitle.trim() }
    }

    private fun fetchOpenLibraryPagesByQuery(query: String): Int? = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://openlibrary.org/search.json?q=$encoded&fields=title,number_of_pages_median&limit=5"
        val body = executeGet(url) ?: return@runCatching null
        val root = json.parseToJsonElement(body) as? JsonObject ?: return@runCatching null
        val docs = root["docs"] as? kotlinx.serialization.json.JsonArray ?: return@runCatching null
        docs.firstNotNullOfOrNull { doc ->
            (doc as? JsonObject)?.get("number_of_pages_median")
                ?.let { it as? kotlinx.serialization.json.JsonPrimitive }
                ?.intOrNull
                ?.takeIf { it > 0 }
        }
    }.getOrNull()

    private fun resolveCoverUrlInternal(
        isbn: String?,
        title: String,
        publisher: String? = null,
        preferredCover: String? = null
    ): String? {
        if (!preferredCover.isNullOrBlank()) return preferredCover.toHttpsUrl()

        // 1. Open Library direct ISBN cover CDN (fast HEAD check with default=false)
        if (!isbn.isNullOrBlank()) {
            val cleanIsbn = StatusTransitionHelper.normalizeIsbn(isbn) ?: isbn.trim()
            val checkUrl = "https://covers.openlibrary.org/b/isbn/$cleanIsbn-L.jpg?default=false"
            if (urlExists(checkUrl)) {
                return "https://covers.openlibrary.org/b/isbn/$cleanIsbn-L.jpg"
            }
        }

        // 2. Open Library Search by title + publisher first, then title only
        val mainTitle = cleanTitleForSearch(title)
        if (mainTitle.isNotEmpty()) {
            if (!publisher.isNullOrBlank()) {
                fetchOpenLibraryCoverByQuery("$mainTitle $publisher")?.let { return it }
            }
            fetchOpenLibraryCoverByTitle(mainTitle)?.let { return it }
            // 3. Google Books title fallback
            searchGoogleBooks(mainTitle)
                .firstOrNull { !it.coverUrl.isNullOrBlank() }
                ?.coverUrl
                ?.let { return it }
        }

        return null
    }

    private fun fetchOpenLibraryCoverByQuery(query: String): String? = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://openlibrary.org/search.json?q=$encoded&limit=5"
        val body = executeGet(url) ?: return@runCatching null
        val root = json.parseToJsonElement(body) as? JsonObject ?: return@runCatching null
        val docs = root["docs"] as? kotlinx.serialization.json.JsonArray ?: return@runCatching null
        val coverId = docs.firstNotNullOfOrNull { doc ->
            (doc as? JsonObject)?.get("cover_i")
                ?.let { it as? kotlinx.serialization.json.JsonPrimitive }
                ?.intOrNull
        } ?: return@runCatching null
        "https://covers.openlibrary.org/b/id/$coverId-L.jpg"
    }.getOrNull()

    private fun fetchOpenLibraryCoverByTitle(title: String): String? = runCatching {
        val encoded = URLEncoder.encode(title, "UTF-8")
        val url = "https://openlibrary.org/search.json?title=$encoded&limit=5"
        val body = executeGet(url) ?: return@runCatching null
        val root = json.parseToJsonElement(body) as? JsonObject ?: return@runCatching null
        val docs = root["docs"] as? kotlinx.serialization.json.JsonArray ?: return@runCatching null
        val coverId = docs.firstNotNullOfOrNull { doc ->
            (doc as? JsonObject)?.get("cover_i")
                ?.let { it as? kotlinx.serialization.json.JsonPrimitive }
                ?.intOrNull
        } ?: return@runCatching null
        "https://covers.openlibrary.org/b/id/$coverId-L.jpg"
    }.getOrNull()

    private fun searchOpenLibrary(query: String): List<BookSearchResult> {
        val exact = executeOpenLibrarySearch(query)
        if (exact.size >= 5) return exact

        // Prefix wildcard on the last word so partial queries like "o chamado de cthu" match!
        val trimmed = query.trim()
        val lastWord = trimmed.substringAfterLast(" ", trimmed)
        val wildcardQuery = if (lastWord.length >= 2 && !trimmed.endsWith("*")) {
            "$trimmed*"
        } else {
            return exact
        }

        val wildcardResults = executeOpenLibrarySearch(wildcardQuery)
        if (exact.isEmpty()) return wildcardResults

        val combined = exact.toMutableList()
        wildcardResults.forEach { item ->
            if (combined.none { it.title.equals(item.title, ignoreCase = true) && it.authors == item.authors }) {
                combined.add(item)
            }
        }
        return combined
    }

    private fun executeOpenLibrarySearch(query: String): List<BookSearchResult> = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val fields = "title,author_name,isbn,publisher,first_publish_year,number_of_pages_median,cover_i"
        val url = "https://openlibrary.org/search.json?q=$encoded&fields=$fields&limit=12"
        val body = executeGet(url) ?: return@runCatching emptyList()
        val root = json.parseToJsonElement(body) as? JsonObject ?: return@runCatching emptyList()
        val docs = root["docs"] as? kotlinx.serialization.json.JsonArray ?: return@runCatching emptyList()

        docs.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val title = (obj["title"] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            if (title.isEmpty()) return@mapNotNull null

            val authors = (obj["author_name"] as? kotlinx.serialization.json.JsonArray)
                ?.mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull }
                ?.joinToString(", ")
                .orEmpty()
                .ifBlank { "Autor desconhecido" }

            val isbn = (obj["isbn"] as? kotlinx.serialization.json.JsonArray)
                ?.mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull }
                ?.firstOrNull { it.length == 13 || it.length == 10 }
                ?.let { StatusTransitionHelper.normalizeIsbn(it) ?: it }

            val publisher = (obj["publisher"] as? kotlinx.serialization.json.JsonArray)
                ?.firstOrNull()?.let { it as? kotlinx.serialization.json.JsonPrimitive }?.contentOrNull
            val year = (obj["first_publish_year"] as? kotlinx.serialization.json.JsonPrimitive)?.intOrNull?.toString()
            val pages = (obj["number_of_pages_median"] as? kotlinx.serialization.json.JsonPrimitive)?.intOrNull ?: 0
            val coverId = (obj["cover_i"] as? kotlinx.serialization.json.JsonPrimitive)?.intOrNull
            val coverUrl = coverId?.let { "https://covers.openlibrary.org/b/id/$it-L.jpg" }

            BookSearchResult(
                title = title,
                authors = authors,
                isbn = isbn,
                publisher = publisher,
                publishedYear = year,
                totalPages = pages,
                coverUrl = coverUrl,
                description = null,
                source = "Open Library"
            )
        }
    }.getOrDefault(emptyList())

    private fun fetchBrasilApi(isbn: String): BookSearchResult? {
        val url = "https://brasilapi.com.br/api/isbn/v1/$isbn"
        val body = executeGet(url) ?: return null
        val dto = runCatching { json.decodeFromString<BrasilApiBookDto>(body) }.getOrNull() ?: return null
        val title = dto.title?.trim().orEmpty()
        if (title.isEmpty()) return null
        return BookSearchResult(
            title = title,
            authors = dto.authors.joinToString(", ").ifBlank { "Autor desconhecido" },
            isbn = StatusTransitionHelper.normalizeIsbn(dto.isbn ?: isbn) ?: isbn,
            publisher = dto.publisher?.trim()?.takeIf { it.isNotEmpty() },
            publishedYear = dto.year?.toString(),
            totalPages = dto.pageCount ?: 0,
            coverUrl = dto.coverUrl?.takeIf { it.isNotBlank() }?.toHttpsUrl(),
            description = dto.synopsis?.trim()?.takeIf { it.isNotEmpty() },
            source = "BrasilAPI"
        )
    }

    private fun searchGoogleBooks(query: String): List<BookSearchResult> {
        if (System.currentTimeMillis() < googleBooksBlockedUntilMillis.get()) {
            return emptyList()
        }
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://www.googleapis.com/books/v1/volumes?q=$encoded&maxResults=15&printType=books"
        val body = executeGet(url, trackGoogleRateLimit = true) ?: return emptyList()
        val response = runCatching { json.decodeFromString<GoogleBooksResponse>(body) }.getOrNull()
            ?: return emptyList()

        return response.items.mapNotNull { item ->
            val info = item.volumeInfo ?: return@mapNotNull null
            val title = info.title?.trim().orEmpty()
            if (title.isEmpty()) return@mapNotNull null

            val isbn13 = info.industryIdentifiers
                .firstOrNull { it.type == "ISBN_13" }?.identifier
            val isbn10 = info.industryIdentifiers
                .firstOrNull { it.type == "ISBN_10" }?.identifier
            val chosenIsbn = (isbn13 ?: isbn10)?.let { StatusTransitionHelper.normalizeIsbn(it) ?: it }

            val cover = (info.imageLinks?.thumbnail ?: info.imageLinks?.smallThumbnail)?.toHttpsUrl()
            val fullTitle = if (!info.subtitle.isNullOrBlank()) "$title: ${info.subtitle}" else title

            BookSearchResult(
                title = fullTitle,
                authors = info.authors.joinToString(", ").ifBlank { "Autor desconhecido" },
                isbn = chosenIsbn,
                publisher = info.publisher?.trim()?.takeIf { it.isNotEmpty() },
                publishedYear = info.publishedDate?.take(4),
                totalPages = info.pageCount ?: 0,
                coverUrl = cover,
                description = info.description?.trim()?.takeIf { it.isNotEmpty() },
                source = "Google Books"
            )
        }
    }

    private fun fetchOpenLibrary(isbn: String): BookSearchResult? = runCatching {
        val key = "ISBN:$isbn"
        val url = "https://openlibrary.org/api/books?bibkeys=$key&format=json&jscmd=data"
        val body = executeGet(url) ?: return@runCatching null
        val root = json.parseToJsonElement(body) as? JsonObject ?: return@runCatching null
        val bookObj: JsonObject = root[key] as? JsonObject ?: return@runCatching null

        val title = (bookObj["title"] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull?.trim().orEmpty()
        if (title.isEmpty()) return@runCatching null

        val authors = (bookObj["authors"] as? kotlinx.serialization.json.JsonArray)
            ?.mapNotNull { (it as? JsonObject)?.get("name")?.let { n -> n as? kotlinx.serialization.json.JsonPrimitive }?.contentOrNull }
            ?.joinToString(", ")
            .orEmpty()
            .ifBlank { "Autor desconhecido" }

        val publisher = (bookObj["publishers"] as? kotlinx.serialization.json.JsonArray)
            ?.firstOrNull()?.let { it as? JsonObject }?.get("name")
            ?.let { it as? kotlinx.serialization.json.JsonPrimitive }?.contentOrNull

        val publishDate = (bookObj["publish_date"] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull
        val yearRegex = Regex("\\b(19|20)\\d{2}\\b")
        val year = publishDate?.let { yearRegex.find(it)?.value }

        val pages = (bookObj["number_of_pages"] as? kotlinx.serialization.json.JsonPrimitive)?.intOrNull ?: 0
        val cover = (bookObj["cover"] as? JsonObject)?.let { c ->
            ((c["large"] ?: c["medium"] ?: c["small"]) as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull
        }?.toHttpsUrl()

        BookSearchResult(
            title = title,
            authors = authors,
            isbn = isbn,
            publisher = publisher,
            publishedYear = year,
            totalPages = pages,
            coverUrl = cover,
            description = null,
            source = "Open Library"
        )
    }.getOrNull()

    private fun urlExists(url: String): Boolean {
        val request = Request.Builder()
            .url(url)
            .head()
            .header("User-Agent", "EstanteAndroid/1.0")
            .build()
        return runCatching {
            client.newCall(request).execute().use { response ->
                response.isSuccessful
            }
        }.getOrDefault(false)
    }

    private fun executeGet(url: String, trackGoogleRateLimit: Boolean = false): String? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "EstanteAndroid/1.0")
            .build()

        repeat(2) { attempt ->
            try {
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        return response.body?.string()
                    }
                    if (trackGoogleRateLimit && (response.code == 429 || response.code == 403)) {
                        googleBooksBlockedUntilMillis.set(System.currentTimeMillis() + GOOGLE_COOLDOWN_MILLIS)
                        return null
                    }
                    // Retry once only on transient 5xx server errors
                    if (response.code !in 500..599 || attempt == 1) {
                        return null
                    }
                }
            } catch (_: IOException) {
                if (attempt == 1) return null
            } catch (_: Exception) {
                return null
            }
            try {
                Thread.sleep(250L)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                return null
            }
        }
        return null
    }

    private fun String.toHttpsUrl(): String =
        if (startsWith("http://")) replaceFirst("http://", "https://") else this

    companion object {
        private const val GOOGLE_COOLDOWN_MILLIS = 15L * 60L * 1000L // 15 min cooldown after HTTP 429/403
        private const val MAX_CACHE_ENTRIES = 200
    }
}

@Serializable
private data class BrasilApiBookDto(
    val isbn: String? = null,
    val title: String? = null,
    val authors: List<String> = emptyList(),
    val publisher: String? = null,
    val synopsis: String? = null,
    val year: Int? = null,
    @SerialName("page_count")
    val pageCount: Int? = null,
    @SerialName("cover_url")
    val coverUrl: String? = null
)

@Serializable
private data class GoogleBooksResponse(
    val items: List<GoogleVolumeItem> = emptyList()
)

@Serializable
private data class GoogleVolumeItem(
    val volumeInfo: GoogleVolumeInfo? = null
)

@Serializable
private data class GoogleVolumeInfo(
    val title: String? = null,
    val subtitle: String? = null,
    val authors: List<String> = emptyList(),
    val publisher: String? = null,
    val publishedDate: String? = null,
    val description: String? = null,
    val pageCount: Int? = null,
    val industryIdentifiers: List<GoogleIndustryIdentifier> = emptyList(),
    val imageLinks: GoogleImageLinks? = null
)

@Serializable
private data class GoogleIndustryIdentifier(
    val type: String? = null,
    val identifier: String? = null
)

@Serializable
private data class GoogleImageLinks(
    val smallThumbnail: String? = null,
    val thumbnail: String? = null
)
