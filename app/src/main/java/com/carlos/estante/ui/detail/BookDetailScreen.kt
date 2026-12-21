package com.carlos.estante.ui.detail

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carlos.estante.data.local.entity.BookEntity
import com.carlos.estante.data.local.entity.ReadingHistoryEntity
import com.carlos.estante.data.local.model.BookFormat
import com.carlos.estante.data.local.model.HistoryEntryType
import com.carlos.estante.data.local.model.ReadingStatus
import com.carlos.estante.data.repository.BookRepository
import com.carlos.estante.ui.components.BookCover
import com.carlos.estante.ui.components.EditorialCard
import com.carlos.estante.ui.components.StarRatingBar
import com.carlos.estante.ui.components.StatusPillBadge
import com.carlos.estante.ui.components.formatDurationMinutes
import com.carlos.estante.ui.components.formatEpochDay
import com.carlos.estante.ui.components.formatEpochMillis
import com.carlos.estante.ui.components.formatEpochMillisDateOnly
import com.carlos.estante.ui.components.icon
import com.carlos.estante.ui.components.tactileClickable
import com.carlos.estante.ui.theme.EstanteThemeColors
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BookDetailScreen(
    bookId: Long,
    repository: BookRepository,
    onNavigateBack: () -> Unit,
    onEditBook: (Long) -> Unit,
    onGeneratePost: (Long) -> Unit,
    onOpenCharacterMap: (Long) -> Unit
) {
    var bookLoaded by remember(bookId) { mutableStateOf(false) }
    val book by remember(bookId) {
        repository.observeBook(bookId)
    }.collectAsStateWithLifecycle(initialValue = null)
    androidx.compose.runtime.LaunchedEffect(bookId, book) {
        if (book != null) {
            bookLoaded = true
        } else {
            kotlinx.coroutines.delay(250L)
            bookLoaded = true
        }
    }
    val history by repository.observeHistoryForBook(bookId).collectAsStateWithLifecycle(initialValue = emptyList())
    val allBooks by repository.observeAllBooks().collectAsStateWithLifecycle(initialValue = emptyList())
    val characterCount by repository.observeCharacterCount(bookId).collectAsStateWithLifecycle(initialValue = 0)
    val relationCount by repository.observeRelationCount(bookId).collectAsStateWithLifecycle(initialValue = 0)
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val ext = EstanteThemeColors.extended

    val exportMarkdownLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val md = repository.exportBookNotesMarkdown(bookId)
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(md.toByteArray(Charsets.UTF_8))
                        } ?: error("Não foi possível gravar o arquivo Markdown")
                    }
                }.onSuccess {
                    snackbarHostState.showSnackbar("Notas exportadas em Markdown (.md)!")
                }.onFailure { err ->
                    snackbarHostState.showSnackbar("Erro ao exportar notas: ${err.message}")
                }
            }
        }
    }

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAddHistoryDialog by remember { mutableStateOf(false) }
    var showAddNoteDialog by remember { mutableStateOf(false) }
    var selectedRecordsTab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(0) } // 0 = Histórico, 1 = Notas
    var showEditCommentDialog by remember { mutableStateOf(false) }
    var showEditTotalDialog by remember { mutableStateOf(false) }
    var showAddTagDialog by remember { mutableStateOf(false) }
    var showSeriesDialog by remember { mutableStateOf(false) }
    var showLoanDialog by remember { mutableStateOf(false) }
    var showRereadConfirm by remember { mutableStateOf(false) }
    var editingHistoryEntry by remember { mutableStateOf<ReadingHistoryEntity?>(null) }
    var datePickerTarget by remember { mutableStateOf<DateTarget?>(null) }
    var isUpdatingStatus by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        val currentBook = book
        if (currentBook == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (bookLoaded) {
                    Text("Livro não encontrado.", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedButton(onClick = onNavigateBack) {
                        Text("Voltar para a estante")
                    }
                }
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding()),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar (Stitch style: circular 36dp Back button + 1dp bottom divider)
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ext.cardBackground,
                                border = BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onNavigateBack() }
                            ) {
                                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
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
                                text = "Detalhes da edição",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        repository.toggleFavorite(bookId)
                                    }
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (currentBook.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = if (currentBook.isFavorite) "Remover dos favoritos" else "Favoritar",
                                    tint = if (currentBook.isFavorite) Color(0xFFEF4444) else MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { onGeneratePost(bookId) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Gerar post para redes sociais",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { onEditBook(bookId) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Editar edição",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { showDeleteConfirm = true },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Excluir livro",
                                    tint = ext.mutedText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = ext.cardBorder, thickness = 1.dp)
                }
            }

            // Hero Header
            item {
                BookHeroHeader(
                    book = currentBook,
                    onFormatSelected = { newFormat ->
                        scope.launch { repository.updateBookFormat(currentBook.id, newFormat) }
                    }
                )
            }

            // "Status e datas exatas" Card
            item {
                EditorialCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Status e datas exatas",
                                style = MaterialTheme.typography.titleMedium
                            )
                            StatusPillBadge(status = currentBook.status)
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // 3-way segmented control: Quero ler | Lendo | Lido (Stitch unified tray)
                        val mainStatuses = listOf(
                            ReadingStatus.WANT_TO_READ,
                            ReadingStatus.READING,
                            ReadingStatus.READ
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ext.softSurface,
                            border = BorderStroke(1.dp, ext.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                mainStatuses.forEach { status ->
                                    val selected = currentBook.status == status
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(36.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .tactileClickable(pressedScale = 0.95f) {
                                                if (selected || isUpdatingStatus) return@tactileClickable
                                                isUpdatingStatus = true
                                                scope.launch {
                                                    try {
                                                        repository.updateBookStatus(currentBook.id, status)
                                                    } finally {
                                                        isUpdatingStatus = false
                                                    }
                                                    val msg = when (status) {
                                                        ReadingStatus.READING -> "Início da leitura registrado!"
                                                        ReadingStatus.READ -> "Conclusão da leitura registrada hoje!"
                                                        else -> "Status atualizado para ${status.label}"
                                                    }
                                                    snackbarHostState.showSnackbar(msg)
                                                }
                                            }
                                    ) {
                                        androidx.compose.foundation.layout.Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = status.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimary else ext.mutedText,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Subtle Reread + Abandoned options
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (currentBook.status == ReadingStatus.READ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clickable { showRereadConfirm = true }
                                        .padding(vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Replay,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (currentBook.rereadCount > 0) {
                                            "Iniciar releitura (${currentBook.rereadCount}x)"
                                        } else {
                                            "Iniciar releitura"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            } else if (currentBook.rereadCount > 0) {
                                Text(
                                    text = "Releitura #${currentBook.rereadCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.tealAccent,
                                    fontWeight = FontWeight.SemiBold
                                )
                            } else {
                                Spacer(modifier = Modifier.width(1.dp))
                            }

                            val isAbandoned = currentBook.status == ReadingStatus.ABANDONED
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clickable {
                                        if (!isAbandoned) {
                                            scope.launch {
                                                repository.updateBookStatus(currentBook.id, ReadingStatus.ABANDONED)
                                                snackbarHostState.showSnackbar("Marcado como abandonado")
                                            }
                                        }
                                    }
                                    .padding(vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Block,
                                    contentDescription = null,
                                    tint = if (isAbandoned) MaterialTheme.colorScheme.error else ext.mutedText,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (isAbandoned) "Abandonado" else "Abandonar",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isAbandoned) MaterialTheme.colorScheme.error else ext.mutedText,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // 2 clickable date cards side by side (Stitch style)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ext.softSurface.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { datePickerTarget = DateTarget.START }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "Início",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.mutedText
                                    )
                                    Text(
                                        text = currentBook.startedAt?.let { formatEpochDay(it) } ?: "Definir data",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (currentBook.startedAt != null) MaterialTheme.colorScheme.onSurface else ext.mutedText
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ext.softSurface.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { datePickerTarget = DateTarget.FINISH }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "Conclusão",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.mutedText
                                    )
                                    val finishText = when {
                                        currentBook.finishedAt != null -> formatEpochDay(currentBook.finishedAt)
                                        currentBook.status == ReadingStatus.READING -> "Definir data"
                                        else -> "Definir data"
                                    }
                                    Text(
                                        text = finishText,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (currentBook.finishedAt != null) MaterialTheme.colorScheme.onSurface else ext.mutedText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Always-visible "Progresso da leitura" / "Progresso do áudio" Card with quick total editor
            item {
                EditorialCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (currentBook.isAudiobook) "Progresso do áudio" else "Progresso da leitura",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (currentBook.isAudiobook) "Editar duração" else "Editar páginas",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clickable { showEditTotalDialog = true }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        val animatedDetailProgress by animateFloatAsState(
                            targetValue = currentBook.progressFraction,
                            animationSpec = tween(durationMillis = 420),
                            label = "detailProgress"
                        )
                        LinearProgressIndicator(
                            progress = { animatedDetailProgress },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = ext.softSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        val hasTarget = if (currentBook.isAudiobook) {
                            currentBook.totalDurationMinutes > 0
                        } else {
                            currentBook.totalPages > 0
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val progressText = when {
                                currentBook.isAudiobook && currentBook.totalDurationMinutes > 0 ->
                                    "Ouvido ${formatDurationMinutes(currentBook.currentDurationMinutes)} de ${formatDurationMinutes(currentBook.totalDurationMinutes)}"
                                currentBook.isAudiobook ->
                                    "Ouvido ${formatDurationMinutes(currentBook.currentDurationMinutes)} • Defina a duração total"
                                currentBook.totalPages > 0 ->
                                    "Página ${currentBook.currentPage} de ${currentBook.totalPages}"
                                else ->
                                    "Página ${currentBook.currentPage} • Defina o total de páginas"
                            }
                            Text(
                                text = progressText,
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.mutedText,
                                modifier = Modifier.weight(1f)
                            )
                            if (hasTarget || currentBook.status == ReadingStatus.READ) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${currentBook.progressPercent}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { showAddHistoryDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                            ) {
                                Text(
                                    text = "+ Progresso",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ext.softSurface,
                                border = BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showAddNoteDialog = true }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "+ Nova nota",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // "Comentário sobre o livro" Section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Comentário sobre o livro",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Editar",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable { showEditCommentDialog = true }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }

                    EditorialCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { showEditCommentDialog = true }
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (currentBook.effectiveRating != null) {
                                StarRatingBar(rating = currentBook.effectiveRating, starSize = 20.dp)
                            }
                            Text(
                                text = currentBook.reviewComment?.takeIf { it.isNotBlank() }
                                    ?: "Toque em Editar para registrar sua avaliação e comentário geral sobre este livro.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (currentBook.reviewComment.isNullOrBlank()) {
                                    ext.mutedText
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
            }

            // Mapa de Personagens e Relações card
            item {
                EditorialCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onOpenCharacterMap(currentBook.id) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Hub,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Mapa de personagens",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                val subtitle = if (characterCount > 0) {
                                    "$characterCount ${if (characterCount == 1) "personagem" else "personagens"} · $relationCount ${if (relationCount == 1) "relação" else "relações"}"
                                } else {
                                    "Mapeie personagens, descrições e relações"
                                }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.mutedText
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Abrir mapa de personagens",
                            tint = ext.mutedText
                        )
                    }
                }
            }

            // Organização ("Tenho na estante", Tags personalizadas, Série & Empréstimos) — Stitch layout
            item {
                EditorialCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Organização",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Tenho na estante",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Switch(
                                checked = currentBook.isOwned,
                                onCheckedChange = {
                                    scope.launch { repository.toggleOwned(currentBook.id) }
                                }
                            )
                        }

                        // Pill-shaped custom tags
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            currentBook.tagList.forEach { tag ->
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.clickable {
                                        val remaining = currentBook.tagList.filterNot { it.equals(tag, ignoreCase = true) }
                                        scope.launch { repository.updateBookTags(currentBook.id, remaining) }
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = tag,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remover tag $tag",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ext.softSurface,
                                border = BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier.clickable { showAddTagDialog = true }
                            ) {
                                Text(
                                    text = "+ Tag",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        // Série / Saga container
                        val seriesBooks = remember(allBooks, currentBook.seriesName) {
                            val sName = currentBook.seriesName?.trim()?.takeIf { it.isNotEmpty() }
                            if (sName == null) emptyList()
                            else allBooks.filter { it.seriesName?.trim().equals(sName, ignoreCase = true) }
                                .sortedWith(compareBy<BookEntity> { it.seriesOrder ?: Float.MAX_VALUE }.thenBy { it.title })
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ext.softSurface.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, ext.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showSeriesDialog = true }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.LibraryBooks,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        val label = currentBook.formattedSeriesLabel
                                        Text(
                                            text = label?.let { "Série / Saga: $it" } ?: "Adicionar a uma série / saga",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (label != null) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (label != null) MaterialTheme.colorScheme.onSurface else ext.mutedText
                                        )
                                        if (seriesBooks.size > 1) {
                                            val readInSeries = seriesBooks.count { it.status == ReadingStatus.READ }
                                            Text(
                                                text = "$readInSeries de ${seriesBooks.size} lidos nesta série",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = ext.mutedText
                                            )
                                        }
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Editar série",
                                    tint = ext.mutedText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        // Empréstimo inner rounded container
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ext.softSurface.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, ext.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .then(if (!currentBook.isLent) Modifier.clickable { showLoanDialog = true } else Modifier)
                        ) {
                            if (currentBook.isLent) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.HowToReg,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        val sincePart = currentBook.lentAt?.let { " desde ${formatEpochDay(it).take(5)}" }.orEmpty()
                                        Text(
                                            text = "Emprestado para ${currentBook.lentTo}$sincePart",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = ext.tealContainer,
                                        modifier = Modifier.clickable {
                                            scope.launch {
                                                repository.updateBookLoan(currentBook.id, null, null)
                                                snackbarHostState.showSnackbar("Devolução registrada")
                                            }
                                        }
                                    ) {
                                        Text(
                                            text = "Devolvido",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ext.onTealContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.HowToReg,
                                        contentDescription = null,
                                        tint = ext.mutedText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Registrar empréstimo",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ext.mutedText,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Segmented "Histórico (X)" | "Notas (Y)" pill container — Stitch layout
            val progressHistory = history.filter { it.entryType != HistoryEntryType.NOTE }
            val bookNotes = history.filter {
                it.entryType == HistoryEntryType.NOTE ||
                    (it.entryType == HistoryEntryType.PROGRESS && it.note.isNotBlank())
            }

            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.softSurface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(
                            0 to "Histórico (${progressHistory.size})",
                            1 to "Notas (${bookNotes.size})"
                        ).forEach { (tabIdx, label) ->
                            val selected = selectedRecordsTab == tabIdx
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clickable { selectedRecordsTab = tabIdx }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else ext.mutedText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val displayedEntries = if (selectedRecordsTab == 0) progressHistory else bookNotes
            if (selectedRecordsTab == 1) {
                item {
                    OutlinedButton(
                        onClick = {
                            val slug = currentBook.title
                                .lowercase()
                                .replace(Regex("[^a-z0-9]+"), "-")
                                .trim('-')
                                .take(32)
                                .ifBlank { "livro" }
                            exportMarkdownLauncher.launch("notas-$slug.md")
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Exportar notas e citações (.md)")
                    }
                }
            }
            if (displayedEntries.isEmpty()) {
                item {
                    EditorialCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (selectedRecordsTab == 0) {
                                "Nenhum registro de progresso ainda. Toque em \"+ Progresso\" acima para atualizar páginas, tempo ou porcentagem."
                            } else {
                                "Nenhuma nota ainda. Toque em \"+ Nova nota\" acima ou escreva uma nota ao registrar seu progresso."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(displayedEntries.size, key = { idx -> "${selectedRecordsTab}_${displayedEntries[idx].id}" }) { index ->
                    val entry = displayedEntries[index]
                    val previousPage = if (selectedRecordsTab == 0) {
                        displayedEntries.drop(index + 1).firstNotNullOfOrNull { it.pageNumber }
                    } else null
                    EditorialHistoryCard(
                        entry = entry,
                        previousPage = previousPage,
                        isLatest = index == 0,
                        isNotesTab = selectedRecordsTab == 1,
                        onEdit = { editingHistoryEntry = entry },
                        onDelete = {
                            scope.launch { repository.deleteReadingHistoryEntry(entry.id) }
                        }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Excluir livro?") },
            text = { Text("Isso removerá o livro e todo o seu histórico de leituras e notas.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        scope.launch {
                            repository.deleteBook(bookId)
                            onNavigateBack()
                        }
                    }
                ) {
                    Text("Excluir", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    val currentBook = book
    if (showEditCommentDialog && currentBook != null) {
        var ratingDraft by remember(currentBook.effectiveRating) { mutableStateOf(currentBook.effectiveRating) }
        var commentDraft by remember(currentBook.reviewComment) {
            mutableStateOf(currentBook.reviewComment.orEmpty())
        }
        AlertDialog(
            onDismissRequest = { showEditCommentDialog = false },
            title = { Text("Comentário e avaliação") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Sua avaliação (toque 2x na estrela para meia estrela):", style = MaterialTheme.typography.labelMedium)
                    StarRatingBar(
                        rating = ratingDraft,
                        onRatingChange = { ratingDraft = it },
                        starSize = 30.dp
                    )
                    OutlinedTextField(
                        value = commentDraft,
                        onValueChange = { commentDraft = it },
                        label = { Text("Comentário sobre o livro") },
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEditCommentDialog = false
                        scope.launch {
                            repository.updateBookRatingAndReview(
                                bookId = currentBook.id,
                                rating = ratingDraft,
                                reviewComment = commentDraft
                            )
                            snackbarHostState.showSnackbar("Comentário atualizado")
                        }
                    }
                ) {
                    Text("Salvar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditCommentDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showAddTagDialog && currentBook != null) {
        var tagInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddTagDialog = false },
            title = { Text("Adicionar tag") },
            text = {
                OutlinedTextField(
                    value = tagInput,
                    onValueChange = { tagInput = it },
                    label = { Text("Ex.: Ficção Científica, Clássicos") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = tagInput.trim()
                        if (cleaned.isNotEmpty()) {
                            val updated = currentBook.tagList + cleaned
                            scope.launch { repository.updateBookTags(currentBook.id, updated) }
                        }
                        showAddTagDialog = false
                    }
                ) {
                    Text("Adicionar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddTagDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showLoanDialog && currentBook != null) {
        var borrowerInput by remember { mutableStateOf(currentBook.lentTo.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showLoanDialog = false },
            title = { Text("Registrar empréstimo") },
            text = {
                OutlinedTextField(
                    value = borrowerInput,
                    onValueChange = { borrowerInput = it },
                    label = { Text("Para quem você emprestou?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = borrowerInput.trim()
                        if (cleaned.isNotEmpty()) {
                            scope.launch {
                                repository.updateBookLoan(currentBook.id, cleaned, LocalDate.now().toEpochDay())
                                snackbarHostState.showSnackbar("Empréstimo registrado para $cleaned")
                            }
                        }
                        showLoanDialog = false
                    }
                ) {
                    Text("Salvar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLoanDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showRereadConfirm && currentBook != null) {
        AlertDialog(
            onDismissRequest = { showRereadConfirm = false },
            title = { Text("Iniciar releitura?") },
            text = {
                Text("O progresso será reiniciado para 0%, o status mudará para Lendo com data de início hoje e seu histórico anterior será preservado.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRereadConfirm = false
                        scope.launch {
                            repository.startReread(currentBook.id)
                            snackbarHostState.showSnackbar("Releitura iniciada!")
                        }
                    }
                ) {
                    Text("Iniciar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRereadConfirm = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showEditTotalDialog && currentBook != null) {
        EditTotalTargetDialog(
            book = currentBook,
            onDismiss = { showEditTotalDialog = false },
            onSave = { newTotalPages, newTotalDuration ->
                showEditTotalDialog = false
                scope.launch {
                    repository.updateBookTotalTarget(
                        bookId = currentBook.id,
                        totalPages = newTotalPages,
                        totalDurationMinutes = newTotalDuration
                    )
                    snackbarHostState.showSnackbar(
                        if (currentBook.isAudiobook) "Duração total atualizada" else "Total de páginas atualizado"
                    )
                }
            }
        )
    }

    if (showAddHistoryDialog && currentBook != null) {
        val curSummary = if (currentBook.isAudiobook) {
            "${currentBook.authors} · Atual: ${formatDurationMinutes(currentBook.currentDurationMinutes)}"
        } else if (currentBook.totalPages > 0) {
            "${currentBook.authors} · Atual: Pág. ${currentBook.currentPage} de ${currentBook.totalPages}"
        } else {
            "${currentBook.authors} · Atual: Pág. ${currentBook.currentPage}"
        }
        ReadingHistoryDialog(
            title = if (currentBook.isAudiobook) "Registrar progresso de áudio" else "Registrar progresso",
            bookTitle = currentBook.title,
            bookSubtitle = curSummary,
            isAudiobook = currentBook.isAudiobook,
            totalPages = currentBook.totalPages,
            totalDurationMinutes = currentBook.totalDurationMinutes,
            initialPage = currentBook.currentPage.takeIf { it > 0 },
            initialDurationMinutes = currentBook.currentDurationMinutes.takeIf { it > 0 },
            initialPercentage = null,
            initialNote = "",
            onDismiss = { showAddHistoryDialog = false },
            onConfirm = { page, durationMinutes, pct, note ->
                showAddHistoryDialog = false
                scope.launch {
                    repository.addReadingHistoryEntry(
                        bookId = currentBook.id,
                        pageNumber = page,
                        durationMinutes = durationMinutes,
                        percentage = pct,
                        note = note
                    )
                    snackbarHostState.showSnackbar("Progresso registrado no histórico")
                }
            }
        )
    }

    if (showAddNoteDialog && currentBook != null) {
        BookNoteDialog(
            title = "Nova nota",
            initialNote = "",
            initialReferencePage = null,
            onDismiss = { showAddNoteDialog = false },
            onConfirm = { noteText, refPage ->
                showAddNoteDialog = false
                selectedRecordsTab = 1
                scope.launch {
                    repository.addBookNote(
                        bookId = currentBook.id,
                        note = noteText,
                        referencePage = refPage
                    )
                    snackbarHostState.showSnackbar("Nota salva")
                }
            }
        )
    }

    val entryToEdit = editingHistoryEntry
    if (entryToEdit != null && currentBook != null) {
        if (entryToEdit.entryType == HistoryEntryType.NOTE) {
            BookNoteDialog(
                title = "Editar nota",
                initialNote = entryToEdit.note,
                initialReferencePage = entryToEdit.pageNumber,
                onDismiss = { editingHistoryEntry = null },
                onConfirm = { noteText, refPage ->
                    editingHistoryEntry = null
                    scope.launch {
                        repository.updateReadingHistoryEntry(
                            entryToEdit.copy(
                                pageNumber = refPage,
                                note = noteText.trim()
                            )
                        )
                    }
                }
            )
        } else {
            val curSummary = if (currentBook.isAudiobook) {
                "${currentBook.authors} · Atual: ${formatDurationMinutes(currentBook.currentDurationMinutes)}"
            } else if (currentBook.totalPages > 0) {
                "${currentBook.authors} · Atual: Pág. ${currentBook.currentPage} de ${currentBook.totalPages}"
            } else {
                "${currentBook.authors} · Atual: Pág. ${currentBook.currentPage}"
            }
            ReadingHistoryDialog(
                title = "Editar progresso",
                bookTitle = currentBook.title,
                bookSubtitle = curSummary,
                isAudiobook = currentBook.isAudiobook,
                totalPages = currentBook.totalPages,
                totalDurationMinutes = currentBook.totalDurationMinutes,
                initialPage = entryToEdit.pageNumber,
                initialDurationMinutes = entryToEdit.durationMinutes,
                initialPercentage = entryToEdit.percentage,
                initialNote = entryToEdit.note,
                onDismiss = { editingHistoryEntry = null },
                onConfirm = { page, durationMinutes, pct, note ->
                    editingHistoryEntry = null
                    scope.launch {
                        repository.updateReadingHistoryEntry(
                            entryToEdit.copy(
                                pageNumber = page,
                                durationMinutes = durationMinutes,
                                percentage = pct,
                                note = note.trim()
                            )
                        )
                    }
                }
            )
        }
    }

    val pickerTarget = datePickerTarget
    if (pickerTarget != null && currentBook != null) {
        val initialEpochDay = when (pickerTarget) {
            DateTarget.START -> currentBook.startedAt
            DateTarget.FINISH -> currentBook.finishedAt
        } ?: LocalDate.now().toEpochDay()

        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.ofEpochDay(initialEpochDay)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        )

        DatePickerDialog(
            onDismissRequest = { datePickerTarget = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedMillis = datePickerState.selectedDateMillis
                        if (selectedMillis != null) {
                            val selectedEpochDay = Instant.ofEpochMilli(selectedMillis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                                .toEpochDay()
                            scope.launch {
                                when (pickerTarget) {
                                    DateTarget.START -> {
                                        val finish = currentBook.finishedAt
                                        if (finish != null && selectedEpochDay > finish) {
                                            snackbarHostState.showSnackbar("A data de início não pode ser posterior à data de conclusão.")
                                        } else {
                                            repository.updateReadingDates(
                                                bookId = currentBook.id,
                                                startedAt = selectedEpochDay,
                                                finishedAt = finish
                                            )
                                        }
                                    }
                                    DateTarget.FINISH -> {
                                        val start = currentBook.startedAt
                                        if (start != null && selectedEpochDay < start) {
                                            snackbarHostState.showSnackbar("A data de conclusão não pode ser anterior à data de início.")
                                        } else {
                                            repository.updateReadingDates(
                                                bookId = currentBook.id,
                                                startedAt = start,
                                                finishedAt = selectedEpochDay
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        datePickerTarget = null
                    }
                ) {
                    Text("Confirmar")
                }
            },
            dismissButton = {
                TextButton(onClick = { datePickerTarget = null }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showSeriesDialog && currentBook != null) {
        var seriesNameInput by remember(currentBook.seriesName) {
            mutableStateOf(currentBook.seriesName.orEmpty())
        }
        var seriesOrderInput by remember(currentBook.seriesOrder) {
            mutableStateOf(
                currentBook.seriesOrder?.let { ord ->
                    if (ord % 1f == 0f) ord.toInt().toString() else ord.toString()
                }.orEmpty()
            )
        }
        AlertDialog(
            onDismissRequest = { showSeriesDialog = false },
            title = { Text("Série / Saga") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = seriesNameInput,
                        onValueChange = { seriesNameInput = it },
                        label = { Text("Nome da série") },
                        placeholder = { Text("Ex.: Duna, O Senhor dos Anéis") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = seriesOrderInput,
                        onValueChange = { raw ->
                            val norm = raw.replace(',', '.')
                            val filtered = buildString {
                                var dot = false
                                for (c in norm) {
                                    if (c.isDigit()) append(c)
                                    else if (c == '.' && !dot) {
                                        append(c)
                                        dot = true
                                    }
                                }
                            }.take(5)
                            seriesOrderInput = filtered
                        },
                        label = { Text("Número do volume (opcional)") },
                        placeholder = { Text("Ex.: 1, 2, 2.5") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleanName = seriesNameInput.trim().takeIf { it.isNotEmpty() }
                        val cleanOrder = seriesOrderInput.toFloatOrNull()?.takeIf { it > 0f && it.isFinite() }
                        scope.launch {
                            repository.updateBookSeries(currentBook.id, cleanName, cleanOrder)
                            snackbarHostState.showSnackbar(
                                if (cleanName != null) "Série atualizada!" else "Série removida."
                            )
                        }
                        showSeriesDialog = false
                    }
                ) {
                    Text("Salvar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSeriesDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

private enum class DateTarget { START, FINISH }

@Composable
private fun EditTotalTargetDialog(
    book: BookEntity,
    onDismiss: () -> Unit,
    onSave: (totalPages: Int?, totalDurationMinutes: Int?) -> Unit
) {
    var pagesInput by remember(book.totalPages) {
        mutableStateOf(book.totalPages.takeIf { it > 0 }?.toString().orEmpty())
    }
    var hoursInput by remember(book.totalDurationMinutes) {
        mutableStateOf((book.totalDurationMinutes / 60).takeIf { it > 0 }?.toString().orEmpty())
    }
    var minsInput by remember(book.totalDurationMinutes) {
        mutableStateOf((book.totalDurationMinutes % 60).takeIf { it > 0 }?.toString().orEmpty())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (book.isAudiobook) "Duração total do audiobook" else "Total de páginas do livro")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (book.isAudiobook) {
                        "Ajuste o tempo total caso queira ignorar créditos finais ou faixas bônus."
                    } else {
                        "Ajuste o total de páginas caso queira ignorar notas finais, posfácio ou nota do autor."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = EstanteThemeColors.extended.mutedText
                )
                if (book.isAudiobook) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = hoursInput,
                            onValueChange = { hoursInput = it.filter { c -> c.isDigit() } },
                            label = { Text("Horas") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = minsInput,
                            onValueChange = { minsInput = it.filter { c -> c.isDigit() } },
                            label = { Text("Minutos") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = pagesInput,
                        onValueChange = { pagesInput = it.filter { c -> c.isDigit() } },
                        label = { Text("Total de páginas") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (book.isAudiobook) {
                        val totalMins = ((hoursInput.toIntOrNull() ?: 0) * 60) + (minsInput.toIntOrNull() ?: 0)
                        onSave(null, totalMins)
                    } else {
                        onSave(pagesInput.toIntOrNull() ?: 0, null)
                    }
                }
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BookHeroHeader(
    book: BookEntity,
    onFormatSelected: (BookFormat) -> Unit
) {
    val ext = EstanteThemeColors.extended
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        BookCover(
            coverUrl = book.coverUrl,
            title = book.title,
            format = book.format,
            width = 112.dp,
            height = 168.dp
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = book.title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = book.authors,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                ),
                color = ext.mutedText
            )
            if (!book.narrator.isNullOrBlank()) {
                Text(
                    text = "Narrado por ${book.narrator}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.tealAccent
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            val lengthLabel = if (book.isAudiobook) {
                if (book.totalDurationMinutes > 0) {
                    "Duração: ${formatDurationMinutes(book.totalDurationMinutes)}"
                } else {
                    "Duração não informada"
                }
            } else {
                if (book.totalPages > 0) {
                    "${book.totalPages} páginas"
                } else {
                    "Páginas não informadas"
                }
            }
            val metaLine = listOfNotNull(
                book.publisher?.takeIf { it.isNotBlank() },
                book.publishedYear?.takeIf { it.isNotBlank() },
                lengthLabel
            ).joinToString(" · ")
            if (metaLine.isNotEmpty()) {
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText
                )
            }
            if (!book.isbn.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "ISBN ${book.isbn}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.mutedText
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BookFormat.entries.forEach { format ->
                    val selected = book.format == format
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (selected) MaterialTheme.colorScheme.primary else ext.cardBackground,
                        border = if (selected) null else BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onFormatSelected(format) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = format.icon(),
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.onPrimary else ext.mutedText,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = format.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorialHistoryCard(
    entry: ReadingHistoryEntity,
    previousPage: Int? = null,
    isLatest: Boolean = false,
    isNotesTab: Boolean = false,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = EstanteThemeColors.extended
    val isMilestone = entry.entryType == HistoryEntryType.STARTED ||
        entry.entryType == HistoryEntryType.FINISHED ||
        entry.entryType == HistoryEntryType.STATUS_CHANGE

    val primaryHeadline = when {
        isNotesTab -> entry.pageNumber?.let { "Nota · Pág. $it" } ?: "Nota"
        entry.entryType == HistoryEntryType.STARTED -> entry.note.ifBlank { "Leitura iniciada" }
        entry.entryType == HistoryEntryType.FINISHED -> "Leitura concluída"
        entry.durationMinutes != null -> "Ouvido: ${formatDurationMinutes(entry.durationMinutes)}"
        entry.pageNumber != null -> {
            if (previousPage != null && entry.pageNumber > previousPage) {
                val delta = entry.pageNumber - previousPage
                "Página $previousPage → ${entry.pageNumber} (+$delta págs.)"
            } else {
                "Página ${entry.pageNumber}"
            }
        }
        entry.percentage != null -> "Progresso: ${entry.percentage.toInt()}%"
        else -> "Registro de leitura"
    }

    EditorialCard(
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = if (isMilestone) ext.softSurface else ext.cardBackground
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = primaryHeadline,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isMilestone) ext.tealAccent else MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = formatEpochMillis(entry.recordedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.mutedText
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!isNotesTab && entry.percentage != null) {
                        Text(
                            text = "${entry.percentage.toInt()}%",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isLatest) MaterialTheme.colorScheme.primary else ext.mutedText,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                    }
                    if (!isMilestone) {
                        IconButton(onClick = onEdit, modifier = Modifier.size(28.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Editar",
                                tint = ext.mutedText,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Excluir",
                            tint = ext.mutedText,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            if (entry.note.isNotBlank() && !isMilestone) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = entry.note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun ReadingHistoryDialog(
    title: String,
    bookTitle: String,
    bookSubtitle: String,
    isAudiobook: Boolean,
    totalPages: Int,
    totalDurationMinutes: Int,
    initialPage: Int?,
    initialDurationMinutes: Int?,
    initialPercentage: Float?,
    initialNote: String,
    onDismiss: () -> Unit,
    onConfirm: (page: Int?, durationMinutes: Int?, percentage: Float?, note: String) -> Unit
) {
    com.carlos.estante.ui.components.ProgressNoteBottomSheet(
        eyebrowTitle = title,
        bookTitle = bookTitle,
        bookSubtitle = bookSubtitle,
        isAudiobook = isAudiobook,
        totalPages = totalPages,
        totalDurationMinutes = totalDurationMinutes,
        initialPage = initialPage,
        initialDurationMinutes = initialDurationMinutes,
        initialPercentage = initialPercentage,
        initialNote = initialNote,
        allowNoteOnly = false,
        onDismiss = onDismiss,
        onConfirm = onConfirm
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BookNoteDialog(
    title: String,
    initialNote: String,
    initialReferencePage: Int?,
    onDismiss: () -> Unit,
    onConfirm: (note: String, referencePage: Int?) -> Unit
) {
    val ext = EstanteThemeColors.extended
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var noteInput by remember { mutableStateOf(initialNote) }
    var refPageInput by remember { mutableStateOf(initialReferencePage?.toString().orEmpty()) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.background,
        unfocusedContainerColor = MaterialTheme.colorScheme.background,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = ext.cardBorder
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = ext.cardBackground,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = ext.cardBorder,
                modifier = Modifier
                    .width(40.dp)
                    .height(4.dp)
                    .align(Alignment.CenterHorizontally)
            ) {}

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Salve citações, ideias ou reflexões",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = ext.softSurface,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                ) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Fechar",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Nota / citação / reflexão",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    placeholder = { Text("Escreva uma citação ou pensamento sobre o livro...") },
                    minLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Página de referência (opcional)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = refPageInput,
                    onValueChange = { refPageInput = it.filter { ch -> ch.isDigit() } },
                    placeholder = { Text("Ex.: 142") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    color = ext.softSurface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Cancelar",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Button(
                    enabled = noteInput.isNotBlank(),
                    onClick = {
                        onConfirm(noteInput.trim(), refPageInput.toIntOrNull()?.takeIf { it > 0 })
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(
                        text = "Salvar",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
