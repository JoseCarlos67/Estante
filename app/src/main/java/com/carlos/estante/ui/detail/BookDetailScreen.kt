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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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
    onGeneratePost: (Long) -> Unit
) {
    val book by repository.observeBook(bookId).collectAsStateWithLifecycle(initialValue = null)
    val history by repository.observeHistoryForBook(bookId).collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val ext = EstanteThemeColors.extended

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAddHistoryDialog by remember { mutableStateOf(false) }
    var showAddNoteDialog by remember { mutableStateOf(false) }
    var showEditCommentDialog by remember { mutableStateOf(false) }
    var showEditTotalDialog by remember { mutableStateOf(false) }
    var showAddTagDialog by remember { mutableStateOf(false) }
    var showLoanDialog by remember { mutableStateOf(false) }
    var showRereadConfirm by remember { mutableStateOf(false) }
    var editingHistoryEntry by remember { mutableStateOf<ReadingHistoryEntity?>(null) }
    var datePickerTarget by remember { mutableStateOf<DateTarget?>(null) }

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
                Text("Livro não encontrado.", style = MaterialTheme.typography.titleMedium)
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
            // Top bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Voltar",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Detalhes da edição",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Row {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    repository.toggleFavorite(bookId)
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (currentBook.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = if (currentBook.isFavorite) "Remover dos favoritos" else "Favoritar",
                                tint = if (currentBook.isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground
                            )
                        }
                        IconButton(onClick = { onGeneratePost(bookId) }) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "Gerar post para redes sociais",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { onEditBook(bookId) }) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Editar edição",
                                tint = ext.mutedText
                            )
                        }
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Excluir livro",
                                tint = ext.mutedText
                            )
                        }
                    }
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

                        // 3-way segmented control: Quero ler | Lendo | Lido
                        val mainStatuses = listOf(
                            ReadingStatus.WANT_TO_READ,
                            ReadingStatus.READING,
                            ReadingStatus.READ
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            mainStatuses.forEach { status ->
                                val selected = currentBook.status == status
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary else ext.softSurface,
                                    border = if (selected) null else BorderStroke(1.dp, ext.cardBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .tactileClickable(pressedScale = 0.95f) {
                                            scope.launch {
                                                repository.updateBookStatus(currentBook.id, status)
                                                val msg = when (status) {
                                                    ReadingStatus.READING -> "Início da leitura registrado hoje!"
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
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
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
                                        imageVector = Icons.Filled.Replay,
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
                            Text(
                                text = if (isAbandoned) "Marcado como abandonado" else "Marcar como abandonado",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isAbandoned) MaterialTheme.colorScheme.error else ext.mutedText,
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
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = ext.cardBorder, thickness = 1.dp)
                        Spacer(modifier = Modifier.height(12.dp))

                        // Exact dates row (clickable for manual date adjustment)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { datePickerTarget = DateTarget.START }
                            ) {
                                Text(
                                    text = "Data de início",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.mutedText
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = currentBook.startedAt?.let { formatEpochDay(it) } ?: "Não iniciada",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { datePickerTarget = DateTarget.FINISH }
                            ) {
                                Text(
                                    text = "Data de conclusão",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.mutedText
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                val finishText = when {
                                    currentBook.finishedAt != null -> formatEpochDay(currentBook.finishedAt)
                                    currentBook.status == ReadingStatus.READING -> "Em andamento"
                                    else -> "—"
                                }
                                Text(
                                    text = finishText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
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

            // Organização (Posse, Tags personalizadas) & Empréstimos
            item {
                EditorialCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Tags e empréstimo",
                                style = MaterialTheme.typography.titleMedium
                            )
                            FilterChip(
                                selected = currentBook.isOwned,
                                onClick = {
                                    scope.launch { repository.toggleOwned(currentBook.id) }
                                },
                                label = {
                                    Text(
                                        text = if (currentBook.isOwned) "Tenho na estante" else "Marcar que tenho",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }

                        // Custom tags
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            currentBook.tagList.forEach { tag ->
                                FilterChip(
                                    selected = true,
                                    onClick = {
                                        val remaining = currentBook.tagList.filterNot { it.equals(tag, ignoreCase = true) }
                                        scope.launch { repository.updateBookTags(currentBook.id, remaining) }
                                    },
                                    label = { Text(tag, style = MaterialTheme.typography.labelSmall) },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Remover tag $tag",
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                )
                            }
                            FilterChip(
                                selected = false,
                                onClick = { showAddTagDialog = true },
                                label = { Text("+ Tag", style = MaterialTheme.typography.labelSmall) }
                            )
                        }

                        HorizontalDivider(color = ext.cardBorder, thickness = 1.dp)

                        // Empréstimo
                        if (currentBook.isLent) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Person,
                                        contentDescription = null,
                                        tint = ext.tealAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "Emprestado para ${currentBook.lentTo}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        currentBook.lentAt?.let { date ->
                                            Text(
                                                text = "Desde ${formatEpochDay(date)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ext.mutedText
                                            )
                                        }
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            repository.updateBookLoan(currentBook.id, null, null)
                                            snackbarHostState.showSnackbar("Devolução registrada")
                                        }
                                    }
                                ) {
                                    Text("Devolvido")
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = { showLoanDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Registrar empréstimo", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // "Histórico de leitura" (Progresso e marcos)
            val progressHistory = history.filter { it.entryType != HistoryEntryType.NOTE }
            val bookNotes = history.filter { it.entryType == HistoryEntryType.NOTE }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Histórico de leitura",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { showAddHistoryDialog = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Progresso",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }

            if (progressHistory.isEmpty()) {
                item {
                    EditorialCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Nenhum registro de progresso ainda. Toque em \"+ Progresso\" para atualizar páginas, tempo ou porcentagem.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(progressHistory, key = { "hist_${it.id}" }) { entry ->
                    EditorialHistoryCard(
                        entry = entry,
                        onEdit = { editingHistoryEntry = entry },
                        onDelete = {
                            scope.launch { repository.deleteReadingHistoryEntry(entry.id) }
                        }
                    )
                }
            }

            // "Notas e citações" (separado do histórico de progresso)
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Notas e citações",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ext.softSurface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.clickable { showAddNoteDialog = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Nova nota",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            if (bookNotes.isEmpty()) {
                item {
                    EditorialCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Nenhuma nota ainda. Toque em \"+ Nova nota\" para salvar citações, ideias ou reflexões sobre este livro.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(bookNotes, key = { "note_${it.id}" }) { entry ->
                    EditorialHistoryCard(
                        entry = entry,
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
        ReadingHistoryDialog(
            title = if (currentBook.isAudiobook) "Registrar progresso de áudio" else "Registrar progresso",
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
            initialReferencePage = currentBook.currentPage.takeIf { it > 0 },
            onDismiss = { showAddNoteDialog = false },
            onConfirm = { noteText, refPage ->
                showAddNoteDialog = false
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
            ReadingHistoryDialog(
                title = "Editar progresso",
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
                                    DateTarget.START -> repository.updateReadingDates(
                                        bookId = currentBook.id,
                                        startedAt = selectedEpochDay,
                                        finishedAt = currentBook.finishedAt
                                    )
                                    DateTarget.FINISH -> repository.updateReadingDates(
                                        bookId = currentBook.id,
                                        startedAt = currentBook.startedAt,
                                        finishedAt = selectedEpochDay
                                    )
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
            width = 92.dp,
            height = 136.dp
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
                style = MaterialTheme.typography.bodyMedium,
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
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else ext.softSurface,
                        border = if (selected) null else BorderStroke(0.5.dp, ext.cardBorder),
                        modifier = Modifier.clickable { onFormatSelected(format) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = format.icon(),
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.onPrimary else ext.mutedText,
                                modifier = Modifier.size(12.dp)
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
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = EstanteThemeColors.extended
    val isMilestone = entry.entryType == HistoryEntryType.STARTED || entry.entryType == HistoryEntryType.FINISHED

    EditorialCard(
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = if (isMilestone) ext.softSurface else ext.cardBackground
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val leftMeta = buildString {
                    append(formatEpochMillisDateOnly(entry.recordedAt))
                    if (entry.durationMinutes != null) {
                        append("  ·  ${formatDurationMinutes(entry.durationMinutes)}")
                    } else if (entry.pageNumber != null) {
                        append("  ·  Pág. ${entry.pageNumber}")
                    } else if (entry.percentage != null) {
                        append("  ·  ${entry.percentage.toInt()}%")
                    }
                }
                Text(
                    text = leftMeta,
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.mutedText
                )

                val badgeLabel = when (entry.entryType) {
                    HistoryEntryType.PROGRESS -> "Progresso"
                    HistoryEntryType.NOTE -> "Nota"
                    HistoryEntryType.STARTED -> "Leitura iniciada"
                    HistoryEntryType.FINISHED -> "Leitura concluída"
                    HistoryEntryType.STATUS_CHANGE -> "Status"
                }
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isMilestone) ext.tealAccent else ext.mutedText,
                    fontWeight = if (isMilestone) FontWeight.SemiBold else FontWeight.Medium
                )
            }

            if (entry.note.isNotBlank() && !isMilestone) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = entry.note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (!isMilestone) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Editar nota",
                            tint = ext.mutedText,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Excluir registro",
                        tint = ext.mutedText,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ReadingHistoryDialog(
    title: String,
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
    var usePercentage by remember {
        mutableStateOf(initialPage == null && initialDurationMinutes == null && initialPercentage != null)
    }
    var pageInput by remember { mutableStateOf(initialPage?.toString().orEmpty()) }
    var hoursInput by remember {
        mutableStateOf(((initialDurationMinutes ?: 0) / 60).takeIf { it > 0 }?.toString().orEmpty())
    }
    var minsInput by remember {
        mutableStateOf(((initialDurationMinutes ?: 0) % 60).takeIf { it > 0 }?.toString().orEmpty())
    }
    var percentInput by remember { mutableStateOf(initialPercentage?.toInt()?.toString().orEmpty()) }
    var noteInput by remember { mutableStateOf(initialNote) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !usePercentage,
                        onClick = { usePercentage = false },
                        label = { Text(if (isAudiobook) "Por tempo" else "Por página") }
                    )
                    FilterChip(
                        selected = usePercentage,
                        onClick = { usePercentage = true },
                        label = { Text("Por %") }
                    )
                }

                if (!usePercentage) {
                    if (isAudiobook) {
                        val hint = if (totalDurationMinutes > 0) {
                            "Duração total: ${formatDurationMinutes(totalDurationMinutes)}"
                        } else null
                        if (hint != null) {
                            Text(hint, style = MaterialTheme.typography.labelSmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = hoursInput,
                                onValueChange = { hoursInput = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Horas") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = minsInput,
                                onValueChange = { minsInput = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Minutos") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = pageInput,
                            onValueChange = { pageInput = it.filter { ch -> ch.isDigit() } },
                            label = {
                                Text(if (totalPages > 0) "Página atual (de $totalPages)" else "Página atual")
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = percentInput,
                        onValueChange = { percentInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text(if (isAudiobook) "Porcentagem ouvida (0 a 100)" else "Porcentagem lida (0 a 100)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("Observação (opcional)") },
                    placeholder = { Text("Ex: Capítulo 4 concluído") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val page = if (!usePercentage && !isAudiobook) pageInput.toIntOrNull() else null
                    val dur = if (!usePercentage && isAudiobook) {
                        val h = hoursInput.toIntOrNull() ?: 0
                        val m = minsInput.toIntOrNull() ?: 0
                        (h * 60 + m).takeIf { hoursInput.isNotBlank() || minsInput.isNotBlank() }
                    } else null
                    val pct = if (usePercentage) percentInput.toFloatOrNull() else null
                    if (page != null || dur != null || pct != null) {
                        onConfirm(page, dur, pct, noteInput)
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

@Composable
private fun BookNoteDialog(
    title: String,
    initialNote: String,
    initialReferencePage: Int?,
    onDismiss: () -> Unit,
    onConfirm: (note: String, referencePage: Int?) -> Unit
) {
    var noteInput by remember { mutableStateOf(initialNote) }
    var refPageInput by remember { mutableStateOf(initialReferencePage?.toString().orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("Nota / citação / reflexão") },
                    placeholder = { Text("Escreva uma citação ou pensamento sobre o livro...") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = refPageInput,
                    onValueChange = { refPageInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Página de referência (opcional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = noteInput.isNotBlank(),
                onClick = {
                    onConfirm(noteInput.trim(), refPageInput.toIntOrNull()?.takeIf { it > 0 })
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
