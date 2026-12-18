package com.carlos.estante.ui.library

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carlos.estante.data.local.AppThemeMode
import com.carlos.estante.data.local.ShelfViewMode
import com.carlos.estante.data.local.entity.BookEntity
import com.carlos.estante.data.local.model.BookFormat
import com.carlos.estante.data.local.model.ReadingStatus
import com.carlos.estante.data.repository.BookRepository
import com.carlos.estante.ui.components.BookCover
import com.carlos.estante.ui.components.EditorialCard
import com.carlos.estante.ui.components.FormatTagPill
import com.carlos.estante.ui.components.StatusPillBadge
import com.carlos.estante.ui.components.formatDurationMinutes
import com.carlos.estante.ui.components.formatEpochDay
import com.carlos.estante.ui.components.icon
import com.carlos.estante.ui.components.tactileClickable
import com.carlos.estante.ui.theme.EstanteThemeColors
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private enum class ShelfFilter(val label: String) {
    ALL("Todos"),
    FAVORITES("Favoritos"),
    READING("Lendo"),
    READ("Lido"),
    WANT_TO_READ("Quero ler"),
    LENT("Emprestados"),
    PHYSICAL("Físico"),
    KINDLE("Kindle"),
    MOBILE("Celular"),
    AUDIOBOOK("Audiobook"),
    ABANDONED("Abandonado")
}

private enum class LibrarySortOrder(val label: String) {
    RECENT("Recentes"),
    TITLE_ASC("Título (A–Z)"),
    AUTHOR_ASC("Autor (A–Z)"),
    HIGHEST_RATING("Melhor nota"),
    FINISHED_DESC("Data de conclusão"),
    MOST_PAGES("Mais páginas")
}

private fun bookYears(book: BookEntity): Set<Int> {
    val years = mutableSetOf<Int>()
    book.finishedAt?.let { years.add(LocalDate.ofEpochDay(it).year) }
    book.startedAt?.let { years.add(LocalDate.ofEpochDay(it).year) }
    if (years.isEmpty()) {
        years.add(Instant.ofEpochMilli(book.createdAt).atZone(ZoneId.systemDefault()).year)
    }
    return years
}

@Composable
fun LibraryScreen(
    repository: BookRepository,
    themeMode: AppThemeMode,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onBookClick: (Long) -> Unit,
    onScanBarcodeClick: () -> Unit
) {
    val booksState by repository.observeAllBooks().collectAsStateWithLifecycle(initialValue = null)
    val books = booksState.orEmpty()
    val isBooksLoaded = booksState != null
    val noteCounts by repository.observeNoteCounts().collectAsStateWithLifecycle(initialValue = emptyMap())
    val viewMode by repository.shelfViewMode.collectAsStateWithLifecycle(initialValue = repository.initialShelfViewMode)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var activeFilter by rememberSaveable { mutableStateOf(ShelfFilter.ALL) }
    var sortOrder by rememberSaveable { mutableStateOf(LibrarySortOrder.RECENT) }
    var showSortMenu by remember { mutableStateOf(false) }
    var selectedYear by rememberSaveable { mutableStateOf<Int?>(null) }
    var showYearMenu by remember { mutableStateOf(false) }
    var quickNoteBook by remember { mutableStateOf<BookEntity?>(null) }

    val readingBooks = remember(books) { books.filter { it.status == ReadingStatus.READING } }
    val availableYears = remember(books) {
        books.flatMap(::bookYears)
            .distinct()
            .sortedDescending()
    }
    val effectiveSelectedYear = selectedYear?.takeIf { it in availableYears }
    val todayFormatted = remember { LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) }

    val filteredBooks = remember(books, searchQuery, activeFilter, effectiveSelectedYear, sortOrder) {
        val filtered = books.filter { book ->
            val matchesQuery = searchQuery.isBlank() ||
                book.title.contains(searchQuery, ignoreCase = true) ||
                book.authors.contains(searchQuery, ignoreCase = true) ||
                book.tags.contains(searchQuery, ignoreCase = true) ||
                (book.lentTo?.contains(searchQuery, ignoreCase = true) == true) ||
                (book.seriesName?.contains(searchQuery, ignoreCase = true) == true) ||
                (book.isbn?.contains(searchQuery, ignoreCase = true) == true)

            val matchesFilter = when (activeFilter) {
                ShelfFilter.ALL -> true
                ShelfFilter.FAVORITES -> book.isFavorite
                ShelfFilter.READING -> book.status == ReadingStatus.READING
                ShelfFilter.LENT -> book.isLent
                ShelfFilter.PHYSICAL -> book.format == BookFormat.PHYSICAL
                ShelfFilter.KINDLE -> book.format == BookFormat.KINDLE
                ShelfFilter.MOBILE -> book.format == BookFormat.MOBILE
                ShelfFilter.AUDIOBOOK -> book.format == BookFormat.AUDIOBOOK
                ShelfFilter.READ -> book.status == ReadingStatus.READ
                ShelfFilter.WANT_TO_READ -> book.status == ReadingStatus.WANT_TO_READ
                ShelfFilter.ABANDONED -> book.status == ReadingStatus.ABANDONED
            }

            val matchesYear = effectiveSelectedYear == null || effectiveSelectedYear in bookYears(book)
            matchesQuery && matchesFilter && matchesYear
        }

        when (sortOrder) {
            LibrarySortOrder.RECENT -> filtered
            LibrarySortOrder.TITLE_ASC -> filtered.sortedBy { it.title.lowercase() }
            LibrarySortOrder.AUTHOR_ASC -> filtered.sortedBy { it.authors.lowercase() }
            LibrarySortOrder.HIGHEST_RATING -> filtered.sortedWith(
                compareByDescending<BookEntity> { it.effectiveRating ?: -1f }
                    .thenBy { it.title.lowercase() }
            )
            LibrarySortOrder.FINISHED_DESC -> filtered.sortedWith(
                compareByDescending<BookEntity> { it.finishedAt ?: Long.MIN_VALUE }
                    .thenByDescending { it.updatedAt }
            )
            LibrarySortOrder.MOST_PAGES -> filtered.sortedWith(
                compareByDescending<BookEntity> { it.totalPages }
                    .thenBy { it.title.lowercase() }
            )
        }
    }

    val ext = EstanteThemeColors.extended

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding()),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            // Editorial Top Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 14.dp, top = 16.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Minha Estante",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${books.size} ${if (books.size == 1) "livro catalogado" else "livros catalogados"} • ${readingBooks.size} em leitura",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = ext.softSurface,
                            border = BorderStroke(1.dp, ext.cardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarToday,
                                    contentDescription = null,
                                    tint = ext.mutedText,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = todayFormatted,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = ext.cardBackground,
                            border = BorderStroke(1.dp, ext.cardBorder),
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable { onToggleTheme() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = when (themeMode) {
                                        AppThemeMode.LIGHT -> Icons.Rounded.LightMode
                                        AppThemeMode.DARK -> Icons.Rounded.DarkMode
                                        AppThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                                    },
                                    contentDescription = "Alternar tema (${themeMode.label})",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = ext.cardBackground,
                            border = BorderStroke(1.dp, ext.cardBorder),
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable { onOpenSettings() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = "Configurações",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Editorial Search Bar with Barcode Icon inside
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = ext.softSurface,
                    border = BorderStroke(1.dp, ext.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = ext.mutedText,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Buscar título, autor ou ISBN...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.mutedText
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Limpar",
                                    tint = ext.mutedText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onScanBarcodeClick,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = "Ler código de barras",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }

            // "Lendo agora" Carousel Section
            if (readingBooks.isNotEmpty() && searchQuery.isBlank()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Lendo agora",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${readingBooks.size} ${if (readingBooks.size == 1) "ativo" else "ativos"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                item {
                    if (readingBooks.size == 1) {
                        val book = readingBooks.first()
                        ReadingNowCard(
                            book = book,
                            noteCount = noteCounts[book.id] ?: 0,
                            onClick = { onBookClick(book.id) },
                            onAddNoteClick = { quickNoteBook = book },
                            onMarkReadClick = {
                                scope.launch {
                                    repository.updateBookStatus(book.id, ReadingStatus.READ)
                                    snackbarHostState.showSnackbar("\"${book.title}\" marcado como Lido hoje!")
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                        )
                    } else {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(readingBooks, key = { "reading_${it.id}" }) { book ->
                                ReadingNowCard(
                                    book = book,
                                    noteCount = noteCounts[book.id] ?: 0,
                                    onClick = { onBookClick(book.id) },
                                    onAddNoteClick = { quickNoteBook = book },
                                    onMarkReadClick = {
                                        scope.launch {
                                            repository.updateBookStatus(book.id, ReadingStatus.READ)
                                            snackbarHostState.showSnackbar("\"${book.title}\" marcado como Lido hoje!")
                                        }
                                    },
                                    modifier = Modifier.width(296.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(22.dp))
                }
            }

            // "Acervo & formatos" Section Header + List/Grid Toggle
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Acervo & formatos",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${filteredBooks.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.mutedText
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Sort dropdown button
                        Box {
                            val isCustomSort = sortOrder != LibrarySortOrder.RECENT
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isCustomSort) MaterialTheme.colorScheme.primary else ext.softSurface,
                                border = BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier.clickable { showSortMenu = true }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                                    contentDescription = "Ordenar acervo",
                                    tint = if (isCustomSort) MaterialTheme.colorScheme.onPrimary else ext.mutedText,
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp, vertical = 7.dp)
                                        .size(18.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false }
                            ) {
                                LibrarySortOrder.entries.forEach { order ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = order.label,
                                                fontWeight = if (sortOrder == order) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            sortOrder = order
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        // Compact List / Grid / 3D Shelf view toggle
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ext.softSurface,
                            border = BorderStroke(1.dp, ext.cardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(2.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                val toggleItems = listOf(
                                    Triple(ShelfViewMode.LIST, Icons.AutoMirrored.Rounded.ViewList, "Exibir em lista"),
                                    Triple(ShelfViewMode.GRID, Icons.Rounded.GridView, "Exibir em grade"),
                                    Triple(ShelfViewMode.SHELF_3D, Icons.Rounded.ViewInAr, "Exibir estante 3D")
                                )
                                toggleItems.forEach { (mode, icon, desc) ->
                                    val selected = viewMode == mode
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primary else ext.softSurface,
                                        modifier = Modifier.clickable {
                                            scope.launch { repository.setShelfViewMode(mode) }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = desc,
                                            tint = if (selected) MaterialTheme.colorScheme.onPrimary else ext.mutedText,
                                            modifier = Modifier
                                                .padding(horizontal = 7.dp, vertical = 5.dp)
                                                .size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Filter Pills Row + Selective Year Dropdown
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Box {
                            val yearSelected = effectiveSelectedYear != null
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (yearSelected) MaterialTheme.colorScheme.primary else ext.cardBackground,
                                border = if (yearSelected) null else BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .tactileClickable(pressedScale = 0.94f) { showYearMenu = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, end = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarToday,
                                        contentDescription = null,
                                        tint = if (yearSelected) MaterialTheme.colorScheme.onPrimary else ext.mutedText,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = effectiveSelectedYear?.toString() ?: "Ano",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (yearSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowDropDown,
                                        contentDescription = "Selecionar ano",
                                        tint = if (yearSelected) MaterialTheme.colorScheme.onPrimary else ext.mutedText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = showYearMenu,
                                onDismissRequest = { showYearMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Todos os anos",
                                            fontWeight = if (selectedYear == null) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        selectedYear = null
                                        showYearMenu = false
                                    }
                                )
                                availableYears.forEach { year ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = year.toString(),
                                                fontWeight = if (selectedYear == year) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            selectedYear = year
                                            showYearMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    items(ShelfFilter.entries) { filter ->
                        val selected = activeFilter == filter
                        val icon = when (filter) {
                            ShelfFilter.PHYSICAL -> BookFormat.PHYSICAL.icon()
                            ShelfFilter.KINDLE -> BookFormat.KINDLE.icon()
                            ShelfFilter.MOBILE -> BookFormat.MOBILE.icon()
                            ShelfFilter.AUDIOBOOK -> BookFormat.AUDIOBOOK.icon()
                            else -> null
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else ext.cardBackground,
                            border = if (selected) null else BorderStroke(1.dp, ext.cardBorder),
                            modifier = Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .tactileClickable(pressedScale = 0.94f) { activeFilter = filter }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (icon != null) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) MaterialTheme.colorScheme.onPrimary else ext.mutedText,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                }
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Shelf List / Grid / 3D
            if (!isBooksLoaded) {
                item { Spacer(modifier = Modifier.height(120.dp)) }
            } else if (filteredBooks.isEmpty()) {
                item {
                    EditorialCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (books.isEmpty()) "Sua estante está vazia" else "Nenhum livro encontrado",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (books.isEmpty()) {
                                    "Toque em \"+ Adicionar\" abaixo para buscar por nome, ISBN ou ler o código de barras."
                                } else {
                                    "Tente outro filtro ou limpe a busca."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.mutedText
                            )
                        }
                    }
                }
            } else if (viewMode == ShelfViewMode.LIST) {
                items(filteredBooks, key = { it.id }) { book ->
                    ShelfBookCard(
                        book = book,
                        noteCount = noteCounts[book.id] ?: 0,
                        onClick = { onBookClick(book.id) },
                        modifier = Modifier
                            .animateItem()
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 5.dp)
                    )
                }
            } else if (viewMode == ShelfViewMode.GRID) {
                val rows = filteredBooks.chunked(2)
                items(rows, key = { row -> "grid_${row.first().id}" }) { rowBooks ->
                    Row(
                        modifier = Modifier
                            .animateItem()
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowBooks.forEach { book ->
                            ShelfBookGridCard(
                                book = book,
                                noteCount = noteCounts[book.id] ?: 0,
                                onClick = { onBookClick(book.id) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowBooks.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                val shelfRows = filteredBooks.chunked(3)
                items(shelfRows, key = { row -> "shelf3d_${row.first().id}" }) { rowBooks ->
                    Bookshelf3DRow(
                        books = rowBooks,
                        noteCounts = noteCounts,
                        onBookClick = onBookClick,
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }

    val noteTarget = quickNoteBook
    if (noteTarget != null) {
        QuickProgressNoteDialog(
            book = noteTarget,
            onDismiss = { quickNoteBook = null },
            onSave = { page, durationMinutes, pct, note ->
                quickNoteBook = null
                scope.launch {
                    repository.addReadingHistoryEntry(
                        bookId = noteTarget.id,
                        pageNumber = page,
                        durationMinutes = durationMinutes,
                        percentage = pct,
                        note = note
                    )
                    snackbarHostState.showSnackbar("Nota registrada em \"${noteTarget.title}\"")
                }
            }
        )
    }
}

@Composable
private fun ReadingNowCard(
    book: BookEntity,
    noteCount: Int,
    onClick: () -> Unit,
    onAddNoteClick: () -> Unit,
    onMarkReadClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = EstanteThemeColors.extended
    EditorialCard(
        modifier = modifier,
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                BookCover(
                    coverUrl = book.coverUrl,
                    title = book.title,
                    format = book.format,
                    width = 62.dp,
                    height = 88.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FormatTagPill(format = book.format)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = book.authors,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Início: ${formatEpochDay(book.startedAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.mutedText
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val animatedProgress by animateFloatAsState(
                targetValue = book.progressFraction,
                animationSpec = tween(durationMillis = 420),
                label = "readingProgress"
            )
            LinearProgressIndicator(
                progress = { animatedProgress },
                color = MaterialTheme.colorScheme.primary,
                trackColor = ext.softSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = when {
                        book.isAudiobook && book.totalDurationMinutes > 0 ->
                            "${formatDurationMinutes(book.currentDurationMinutes)} de ${formatDurationMinutes(book.totalDurationMinutes)}"
                        book.isAudiobook ->
                            "Ouvido: ${formatDurationMinutes(book.currentDurationMinutes)}"
                        book.totalPages > 0 ->
                            "Pág. ${book.currentPage} de ${book.totalPages}"
                        else ->
                            "Pág. ${book.currentPage}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.mutedText
                )
                Text(
                    text = if (book.isAudiobook) {
                        "${book.progressPercent}% ouvido"
                    } else {
                        "${book.progressPercent}% lido"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.tealAccent,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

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
                        .clickable(onClick = onAddNoteClick)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "+ Progresso",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Button(
                    onClick = onMarkReadClick,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.tealAccent,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1.1f)
                        .height(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Marcar lido",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ShelfBookCard(
    book: BookEntity,
    noteCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = EstanteThemeColors.extended
    EditorialCard(
        modifier = modifier,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            BookCover(
                coverUrl = book.coverUrl,
                title = book.title,
                format = book.format,
                width = 50.dp,
                height = 72.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val eyebrow = listOfNotNull(
                            book.format.label,
                            book.publisher?.takeIf { it.isNotBlank() }
                        ).joinToString(" · ")
                        Text(
                            text = eyebrow,
                            style = MaterialTheme.typography.labelSmall,
                            color = when (book.format) {
                                BookFormat.KINDLE -> ext.tealAccent
                                BookFormat.AUDIOBOOK -> ext.tealAccent
                                BookFormat.MOBILE -> MaterialTheme.colorScheme.tertiary
                                BookFormat.PHYSICAL -> MaterialTheme.colorScheme.primary
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = book.title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusPillBadge(status = book.status)
                }

                val lengthMeta = if (book.isAudiobook) {
                    book.totalDurationMinutes.takeIf { it > 0 }?.let { formatDurationMinutes(it) }
                } else {
                    book.totalPages.takeIf { it > 0 }?.let { "$it págs." }
                }
                val authorLine = listOfNotNull(
                    book.authors.takeIf { it.isNotBlank() },
                    lengthMeta
                ).joinToString(" · ")
                Text(
                    text = authorLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val leftFooter = when {
                        book.status == ReadingStatus.READ && book.finishedAt != null ->
                            formatEpochDay(book.finishedAt)
                        book.status == ReadingStatus.READING && book.startedAt != null ->
                            "Início ${formatEpochDay(book.startedAt)}"
                        !book.isbn.isNullOrBlank() -> "ISBN ${book.isbn}"
                        else -> ""
                    }
                    Text(
                        text = leftFooter,
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val pctText = if (book.isAudiobook) "${book.progressPercent}% ouvido" else "${book.progressPercent}% lido"
                    val rightFooter = if (noteCount > 0) {
                        "$pctText · $noteCount ${if (noteCount == 1) "nota" else "notas"}"
                    } else {
                        pctText
                    }
                    Text(
                        text = rightFooter,
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.tealAccent,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ShelfBookGridCard(
    book: BookEntity,
    noteCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = EstanteThemeColors.extended
    EditorialCard(
        modifier = modifier,
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            ) {
                BookCover(
                    coverUrl = book.coverUrl,
                    title = book.title,
                    format = book.format,
                    width = 160.dp,
                    height = 176.dp,
                    modifier = Modifier.fillMaxSize()
                )
                StatusPillBadge(
                    status = book.status,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                )
                FormatTagPill(
                    format = book.format,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = book.title,
                style = MaterialTheme.typography.titleSmall,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = book.authors,
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (book.isAudiobook) "${book.progressPercent}% ouvido" else "${book.progressPercent}% lido",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    text = if (noteCount > 0) "$noteCount ${if (noteCount == 1) "nota" else "notas"}" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.tealAccent,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun QuickProgressNoteDialog(
    book: BookEntity,
    onDismiss: () -> Unit,
    onSave: (page: Int?, durationMinutes: Int?, pct: Float?, note: String) -> Unit
) {
    val ext = EstanteThemeColors.extended
    var usePercentage by remember { mutableStateOf(false) }
    var pageInput by remember { mutableStateOf(book.currentPage.takeIf { it > 0 }?.toString().orEmpty()) }
    var hoursInput by remember { mutableStateOf((book.currentDurationMinutes / 60).takeIf { it > 0 }?.toString().orEmpty()) }
    var minsInput by remember { mutableStateOf((book.currentDurationMinutes % 60).takeIf { it > 0 }?.toString().orEmpty()) }
    var percentInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = ext.softSurface,
        unfocusedContainerColor = ext.softSurface,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = ext.cardBorder
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = ext.cardBackground,
            border = BorderStroke(1.dp, ext.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Registrar progresso",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = book.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Fechar",
                            tint = ext.mutedText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Stitch pill segmented toggle
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.softSurface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            false to (if (book.isAudiobook) "Por tempo" else "Por página"),
                            true to "Por %"
                        ).forEach { (isPct, label) ->
                            val selected = usePercentage == isPct
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clickable { usePercentage = isPct }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else ext.mutedText
                                    )
                                }
                            }
                        }
                    }
                }

                if (!usePercentage) {
                    if (book.isAudiobook) {
                        if (book.totalDurationMinutes > 0) {
                            Text(
                                text = "Duração total: ${formatDurationMinutes(book.totalDurationMinutes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.mutedText
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = hoursInput,
                                onValueChange = { hoursInput = it.filter { c -> c.isDigit() } },
                                label = { Text("Horas") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = fieldColors,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = minsInput,
                                onValueChange = { minsInput = it.filter { c -> c.isDigit() }.take(4) },
                                label = { Text("Minutos") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = fieldColors,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = pageInput,
                            onValueChange = { pageInput = it.filter { c -> c.isDigit() }.take(6) },
                            label = {
                                Text(if (book.totalPages > 0) "Página atual (de ${book.totalPages})" else "Página atual")
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = percentInput,
                        onValueChange = { raw ->
                            val normalized = raw.replace(',', '.')
                            val filtered = buildString {
                                var dotSeen = false
                                for (c in normalized) {
                                    if (c.isDigit()) {
                                        append(c)
                                    } else if (c == '.' && !dotSeen) {
                                        append(c)
                                        dotSeen = true
                                    }
                                }
                            }.take(6)
                            percentInput = filtered
                        },
                        label = { Text(if (book.isAudiobook) "Porcentagem ouvida (0 a 100)" else "Porcentagem lida (0 a 100)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("Nota / reflexão (opcional)") },
                    placeholder = { Text("Se quiser, anote um trecho ou pensamento...") },
                    minLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                val pageVal = if (!usePercentage && !book.isAudiobook) pageInput.toIntOrNull() else null
                val durVal = if (!usePercentage && book.isAudiobook) {
                    val h = hoursInput.toIntOrNull() ?: 0
                    val m = minsInput.toIntOrNull() ?: 0
                    (h * 60 + m).takeIf { hoursInput.isNotBlank() || minsInput.isNotBlank() }
                } else null
                val pctVal = if (usePercentage) percentInput.toFloatOrNull() else null
                val canSave = pageVal != null || durVal != null || pctVal != null || noteInput.isNotBlank()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Text("Cancelar", style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        enabled = canSave,
                        onClick = { onSave(pageVal, durVal, pctVal, noteInput) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Text("Salvar", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
