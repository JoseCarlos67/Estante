package com.carlos.estante.ui.search

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carlos.estante.data.local.entity.BookEntity
import com.carlos.estante.data.local.model.BookFormat
import com.carlos.estante.data.local.model.ReadingStatus
import com.carlos.estante.data.remote.BookLookupService
import com.carlos.estante.data.remote.BookSearchResult
import com.carlos.estante.data.repository.AddBookResult
import com.carlos.estante.data.repository.BookRepository
import com.carlos.estante.domain.BookDuplicateMatcher
import com.carlos.estante.domain.StatusTransitionHelper
import com.carlos.estante.ui.components.BarcodeScannerIcon
import com.carlos.estante.ui.components.BookCover
import com.carlos.estante.ui.components.EditorialCard
import com.carlos.estante.ui.components.icon
import com.carlos.estante.ui.theme.EstanteThemeColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun SearchBookScreen(
    lookupService: BookLookupService,
    repository: BookRepository,
    initialQuery: String? = null,
    onNavigateBack: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenManualAdd: (prefillIsbn: String?) -> Unit,
    onBookAdded: (Long) -> Unit
) {
    var query by rememberSaveable { mutableStateOf(initialQuery.orEmpty()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var hasSearched by remember { mutableStateOf(false) }
    var searchedIsbn by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<BookSearchResult>>(emptyList()) }
    var expandedIndex by remember { mutableIntStateOf(0) }
    var selectedFormat by remember { mutableStateOf(BookFormat.PHYSICAL) }
    var isSaving by remember { mutableStateOf(false) }

    val existingBooks by repository.observeAllBooks().collectAsStateWithLifecycle(initialValue = emptyList())
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var searchJob by remember { mutableStateOf<Job?>(null) }
    val ext = EstanteThemeColors.extended

    fun performSearch(searchText: String) {
        val trimmed = searchText.trim()
        if (trimmed.isEmpty()) return
        searchJob?.cancel()
        searchJob = scope.launch {
            isLoading = true
            errorMessage = null
            hasSearched = true
            searchedIsbn = StatusTransitionHelper.normalizeIsbn(trimmed)
            expandedIndex = 0
            lookupService.search(trimmed)
                .onSuccess { list -> results = list }
                .onFailure { err ->
                    results = emptyList()
                    errorMessage = err.message ?: "Erro ao buscar livros. Verifique sua conexão."
                }
            isLoading = false
        }
    }

    LaunchedEffect(initialQuery) {
        if (!initialQuery.isNullOrBlank()) {
            query = initialQuery
            performSearch(initialQuery)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            // Stitch Top Header: circular Back + "Adicionar livro" + full-width 1dp divider
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = ext.cardBackground,
                            border = BorderStroke(1.dp, ext.cardBorder),
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable { onNavigateBack() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Voltar",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Adicionar livro",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                HorizontalDivider(color = ext.cardBorder, thickness = 1.dp)
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
            Spacer(modifier = Modifier.height(14.dp))

            // Single-row Search Input + Square Barcode Scanner Button (Stitch layout)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.cardBackground,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = ext.mutedText,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "Título, autor ou ISBN...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.mutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { performSearch(query) }),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = { query = "" },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Limpar",
                                    tint = ext.mutedText,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Button(
                            onClick = { performSearch(query) },
                            shape = RoundedCornerShape(9.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Buscar", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.cardBackground,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenScanner)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = BarcodeScannerIcon,
                            contentDescription = "Escanear código de barras",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            when {
                isLoading -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Buscando edições...", color = ext.mutedText)
                    }
                }

                errorMessage != null -> {
                    EditorialCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = { onOpenManualAdd(StatusTransitionHelper.normalizeIsbn(query)) },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Cadastrar manualmente")
                            }
                        }
                    }
                }

                hasSearched && results.isEmpty() -> {
                    EditorialCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Nenhuma edição encontrada",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Não encontramos \"$query\" nas bases públicas. Você pode cadastrar esta edição manualmente.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.mutedText
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = { onOpenManualAdd(StatusTransitionHelper.normalizeIsbn(query)) },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Cadastro manual")
                            }
                        }
                    }
                }

                results.isNotEmpty() -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Edições encontradas",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${results.size} ${if (results.size == 1) "edição" else "edições"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.mutedText
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(results) { index, item ->
                            val isExactIsbn = searchedIsbn != null && item.isbn == searchedIsbn
                            val existingMatch = remember(item, existingBooks) {
                                BookDuplicateMatcher.findDuplicate(item.toBookEntity(), existingBooks)
                            }
                            if (index == expandedIndex) {
                                ExpandedEditionCard(
                                    item = item,
                                    isExactIsbnMatch = isExactIsbn,
                                    existingBook = existingMatch,
                                    isSaving = isSaving,
                                    selectedFormat = selectedFormat,
                                    onSelectFormat = { selectedFormat = it },
                                    onOpenExisting = { existingId -> onBookAdded(existingId) },
                                    onAddWithStatus = { status ->
                                        if (isSaving) return@ExpandedEditionCard
                                        isSaving = true
                                        scope.launch {
                                            try {
                                                when (
                                                    val res = repository.addBook(
                                                        item.toBookEntity(format = selectedFormat, status = status)
                                                    )
                                                ) {
                                                    is AddBookResult.Added -> onBookAdded(res.bookId)
                                                    is AddBookResult.Duplicate -> {
                                                        isSaving = false
                                                        snackbarHostState.showSnackbar(
                                                            "\"${res.existingBook.title}\" já está na sua estante."
                                                        )
                                                    }
                                                }
                                            } catch (err: Throwable) {
                                                isSaving = false
                                                snackbarHostState.showSnackbar(
                                                    "Erro ao salvar livro: ${err.message}"
                                                )
                                            }
                                        }
                                    }
                                )
                            } else {
                                CompactEditionCard(
                                    item = item,
                                    existingBookId = existingMatch?.id,
                                    onOpenExisting = { existingId -> onBookAdded(existingId) },
                                    onExpandClick = { expandedIndex = index }
                                )
                            }
                        }

                        item {
                            OutlinedButton(
                                onClick = { onOpenManualAdd(StatusTransitionHelper.normalizeIsbn(query)) },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Não achou sua edição? Cadastrar manualmente")
                            }
                        }
                    }
                }

                else -> {
                    Spacer(modifier = Modifier.height(12.dp))
                    EditorialCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Encontre a edição exata",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Pesquise pelo título, digite o ISBN ou use o leitor de código de barras para puxar capa, editora e número de páginas automaticamente.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.mutedText
                            )
                            OutlinedButton(
                                onClick = { onOpenManualAdd(null) },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ou cadastrar livro manualmente")
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun ExpandedEditionCard(
    item: BookSearchResult,
    isExactIsbnMatch: Boolean,
    existingBook: BookEntity?,
    isSaving: Boolean,
    selectedFormat: BookFormat,
    onSelectFormat: (BookFormat) -> Unit,
    onOpenExisting: (Long) -> Unit,
    onAddWithStatus: (ReadingStatus) -> Unit
) {
    val ext = EstanteThemeColors.extended
    EditorialCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
        borderWidth = 1.5.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                BookCover(
                    coverUrl = item.coverUrl,
                    title = item.title,
                    format = selectedFormat,
                    width = 96.dp,
                    height = 144.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isExactIsbnMatch) "Correspondência exata ISBN" else "Edição encontrada",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.tealAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.authors,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaLine = listOfNotNull(
                        item.publishedYear?.takeIf { it.isNotBlank() },
                        item.totalPages.takeIf { it > 0 }?.let { "$it páginas" },
                        item.publisher?.takeIf { it.isNotBlank() }
                    ).joinToString(" · ")
                    if (metaLine.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!item.isbn.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "ISBN ${item.isbn}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = ext.mutedText
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (existingBook != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.tealContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, ext.tealAccent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = ext.tealAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Este livro já está na sua estante",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = ext.onTealContainer
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { onOpenExisting(existingBook.id) },
                            shape = RoundedCornerShape(9.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text("Abrir", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            } else {
                // 4-column format selector (Stitch style: Físico | Kindle | Celular | Áudio)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BookFormat.entries.forEach { format ->
                        val selected = selectedFormat == format
                        val shortLabel = if (format == BookFormat.AUDIOBOOK) "Áudio" else format.label
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else ext.softSurface.copy(alpha = 0.55f),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else ext.cardBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectFormat(format) }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 3-column actions: Quero ler | Lendo | Lido (Stitch style)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ext.softSurface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !isSaving) { onAddWithStatus(ReadingStatus.WANT_TO_READ) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Quero ler",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !isSaving) { onAddWithStatus(ReadingStatus.READING) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Lendo",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                maxLines = 1
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ext.tealContainer,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !isSaving) { onAddWithStatus(ReadingStatus.READ) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Lido",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = ext.onTealContainer,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactEditionCard(
    item: BookSearchResult,
    existingBookId: Long?,
    onOpenExisting: (Long) -> Unit,
    onExpandClick: () -> Unit
) {
    val ext = EstanteThemeColors.extended
    val alreadyInLibrary = existingBookId != null
    EditorialCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = { if (existingBookId != null) onOpenExisting(existingBookId) else onExpandClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BookCover(
                coverUrl = item.coverUrl,
                title = item.title,
                width = 48.dp,
                height = 72.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (alreadyInLibrary) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = ext.tealContainer
                    ) {
                        Text(
                            text = "Já na estante",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ext.onTealContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = listOfNotNull(
                    item.authors,
                    item.publisher,
                    item.publishedYear?.let { "($it)" },
                    item.totalPages.takeIf { it > 0 }?.let { "$it págs." }
                ).joinToString(" · ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!alreadyInLibrary && !item.isbn.isNullOrBlank()) {
                    Text(
                        text = "ISBN ${item.isbn}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = ext.mutedText
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (existingBookId != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenExisting(existingBookId) }
                ) {
                    Text(
                        text = "Abrir",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            } else {
                Surface(
                    shape = CircleShape,
                    color = ext.softSurface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onExpandClick)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Selecionar edição",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
