package com.carlos.estante

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.carlos.estante.data.backup.AutoDriveBackupCoordinator
import com.carlos.estante.data.backup.GoogleDriveBackupClient
import com.carlos.estante.data.local.EstanteDatabase
import com.carlos.estante.data.local.UserPreferencesRepository
import com.carlos.estante.data.remote.BookLookupService
import com.carlos.estante.data.repository.BookRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

class EstanteApplication : Application(), ImageLoaderFactory {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val database: EstanteDatabase by lazy { EstanteDatabase.getInstance(this) }
    val preferencesRepository: UserPreferencesRepository by lazy { UserPreferencesRepository(this) }
    val bookRepository: BookRepository by lazy {
        BookRepository(
            bookDao = database.bookDao(),
            characterDao = database.characterDao(),
            preferencesRepository = preferencesRepository
        )
    }
    private val sharedHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "EstanteAndroid/1.0")
                    .build()
                chain.proceed(req)
            }
            .build()
    }

    val bookLookupService: BookLookupService by lazy {
        BookLookupService(
            client = sharedHttpClient.newBuilder()
                .readTimeout(15, TimeUnit.SECONDS)
                .build()
        )
    }
    val driveBackupClient: GoogleDriveBackupClient by lazy {
        GoogleDriveBackupClient(
            client = sharedHttpClient.newBuilder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .writeTimeout(25, TimeUnit.SECONDS)
                .build()
        )
    }
    val autoDriveBackupCoordinator: AutoDriveBackupCoordinator by lazy {
        AutoDriveBackupCoordinator(
            context = this,
            repository = bookRepository,
            driveBackupClient = driveBackupClient
        )
    }

    override fun onCreate() {
        super.onCreate()
        // Run Drive auto-sync at application scope so screen rotations never cancel uploads
        applicationScope.launch {
            runCatching { autoDriveBackupCoordinator.observeAndSync() }
        }
        // Keep home screen widget synced with any library or reading progress update
        applicationScope.launch {
            runCatching {
                bookRepository.observeAllBooks().collect {
                    com.carlos.estante.widget.EstanteReadingWidgetProvider.requestUpdate(this@EstanteApplication)
                }
            }
        }
        // Quietly backfill missing covers and page counts once per app process start
        applicationScope.launch {
            runCatching {
                val savedBooks = bookRepository.observeAllBooks().first()
                val needsEnrichment = savedBooks.filter { book ->
                    book.coverUrl.isNullOrBlank() || (!book.isAudiobook && book.totalPages <= 0)
                }
                if (needsEnrichment.isNotEmpty()) {
                    bookRepository.enrichImportedBooks(
                        bookIds = needsEnrichment.map { it.id },
                        lookupService = bookLookupService
                    )
                }
            }
        }
    }

    override fun newImageLoader(): ImageLoader {
        val okHttp = sharedHttpClient.newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()

        return ImageLoader.Builder(this)
            .okHttpClient(okHttp)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(filesDir, "cover_cache"))
                    .maxSizeBytes(60L * 1024L * 1024L)
                    .build()
            }
            // Keep cached covers permanently available offline / when Open Library is down
            .respectCacheHeaders(false)
            .crossfade(true)
            .build()
    }
}
