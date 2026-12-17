package com.carlos.estante.ui.stats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carlos.estante.data.local.AppThemeMode
import com.carlos.estante.data.local.UserPreferencesRepository
import com.carlos.estante.data.local.model.BookFormat
import com.carlos.estante.data.local.model.ReadingStatus
import com.carlos.estante.data.repository.BookRepository
import com.carlos.estante.domain.StatsCalculator
import com.carlos.estante.ui.components.EditorialCard
import com.carlos.estante.ui.components.formatDurationMinutes
import com.carlos.estante.ui.components.formatEpochMillisDateOnly
import com.carlos.estante.ui.components.icon
import com.carlos.estante.ui.share.WrappedImageRenderer
import com.carlos.estante.ui.theme.EstanteThemeColors
import kotlinx.coroutines.launch
import java.time.LocalDate

private val MONTH_LABELS = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")

@Composable
fun StatsScreen(
    repository: BookRepository,
    themeMode: AppThemeMode,
    onSelectTheme: (AppThemeMode) -> Unit,
    onOpenSettings: () -> Unit,
    onBookClick: (Long) -> Unit
) {
    val books by repository.observeAllBooks().collectAsStateWithLifecycle(initialValue = emptyList())
    val allHistory by repository.observeAllHistory().collectAsStateWithLifecycle(initialValue = emptyList())
    val recentHistory = remember(allHistory) { allHistory.take(50) }
    val annualGoal by repository.annualReadingGoal.collectAsStateWithLifecycle(
        initialValue = UserPreferencesRepository.DEFAULT_ANNUAL_GOAL
    )
    val currentYear = remember { LocalDate.now().year }
    val stats = remember(books, allHistory, currentYear) {
        StatsCalculator.calculate(books, currentYear, allHistory)
    }
    val booksById = remember(books) { books.associateBy { it.id } }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showGoalDialog by remember { mutableStateOf(false) }
    var isSharingWrapped by remember { mutableStateOf(false) }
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
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                val isCurrentlyDark = when (themeMode) {
                    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                    AppThemeMode.LIGHT -> false
                    AppThemeMode.DARK -> true
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Histórico",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Sua jornada literária e estatísticas",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = ext.cardBackground,
                            border = BorderStroke(1.dp, ext.cardBorder),
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable {
                                    val next = when (themeMode) {
                                        AppThemeMode.SYSTEM -> AppThemeMode.DARK
                                        AppThemeMode.DARK -> AppThemeMode.LIGHT
                                        AppThemeMode.LIGHT -> AppThemeMode.SYSTEM
                                    }
                                    onSelectTheme(next)
                                }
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

            // Annual Reading Goal — Stitch layout
            item {
                val goalProgress = if (annualGoal > 0) {
                    (stats.booksReadThisYear.toFloat() / annualGoal.toFloat()).coerceIn(0f, 1f)
                } else 0f
                val remaining = (annualGoal - stats.booksReadThisYear).coerceAtLeast(0)

                EditorialCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Meta anual de leitura",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.mutedText
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${stats.booksReadThisYear} de $annualGoal livros",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ext.softSurface,
                                border = BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier.clickable { showGoalDialog = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Alterar meta anual",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Editar",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { goalProgress },
                            color = ext.tealAccent,
                            trackColor = ext.softSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val pctText = "${(goalProgress * 100).toInt()}% concluído"
                        val remText = if (remaining > 0) {
                            "Faltam $remaining ${if (remaining == 1) "livro" else "livros"} para a meta de $currentYear"
                        } else {
                            "Meta de $currentYear atingida!"
                        }
                        Text(
                            text = "$pctText · $remText",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.mutedText
                        )
                    }
                }
            }

            // 2x2 Key Metrics Grid — Stitch layout
            item {
                val pagesFormatted = java.text.NumberFormat.getIntegerInstance(java.util.Locale("pt", "BR"))
                    .format(stats.totalPagesReadThisYear)
                val audioHoursText = if (stats.totalAudioMinutesThisYear >= 60) {
                    "${stats.totalAudioMinutesThisYear / 60}h"
                } else {
                    formatDurationMinutes(stats.totalAudioMinutesThisYear)
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EditorialMetricCard(
                            title = "Livros no ano",
                            value = stats.booksReadThisYear.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        EditorialMetricCard(
                            title = "Páginas lidas",
                            value = pagesFormatted,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EditorialMetricCard(
                            title = "Horas de audiobook",
                            value = audioHoursText,
                            modifier = Modifier.weight(1f)
                        )
                        EditorialMetricCard(
                            title = "Total no acervo",
                            value = stats.totalBooks.toString(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Monthly reading chart — Stitch layout (current month highlighted in teal)
            item {
                val currentMonthIdx = remember { LocalDate.now().monthValue - 1 }
                EditorialCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Leituras por mês",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = currentYear.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.mutedText
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        val maxCount = (stats.monthlyBooksFinished.maxOrNull() ?: 1).coerceAtLeast(1)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(116.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            stats.monthlyBooksFinished.forEachIndexed { index, count ->
                                val isCurrentMonth = index == currentMonthIdx
                                val barFraction = (count.toFloat() / maxCount.toFloat()).coerceIn(0f, 1f)
                                val barColor = when {
                                    isCurrentMonth && count > 0 -> ext.tealAccent
                                    isCurrentMonth -> ext.tealAccent.copy(alpha = 0.45f)
                                    count > 0 -> MaterialTheme.colorScheme.primary
                                    else -> ext.softSurface
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom
                                ) {
                                    if (count > 0) {
                                        Text(
                                            text = count.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isCurrentMonth) ext.tealAccent else MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(18.dp)
                                            .height((barFraction * 78f).dp.coerceAtLeast(6.dp))
                                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                            .background(barColor)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = MONTH_LABELS[index],
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isCurrentMonth) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isCurrentMonth) MaterialTheme.colorScheme.onSurface else ext.mutedText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Ritmo e destaques (2026) — Stitch 2x2 inner sub-cards + Retrospectiva CTA
            item {
                val primaryArgb = MaterialTheme.colorScheme.primary.toArgb()
                val avgRatingValue = stats.averageRatingThisYear ?: stats.averageRatingAllTime
                val avgRatingLabel = avgRatingValue?.let {
                    String.format(java.util.Locale("pt", "BR"), "%.1f ★", it)
                } ?: "—"

                EditorialCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Ritmo e destaques ($currentYear)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RhythmSubCard(
                                    label = "Páginas/dia",
                                    value = String.format(java.util.Locale("pt", "BR"), "%.1f", stats.averagePagesPerDay),
                                    valueColor = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                RhythmSubCard(
                                    label = "Livros/mês",
                                    value = String.format(java.util.Locale("pt", "BR"), "%.1f", stats.averageBooksPerMonth),
                                    valueColor = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RhythmSubCard(
                                    label = "Sequência (streak)",
                                    value = "${stats.currentStreakDays} ${if (stats.currentStreakDays == 1) "dia" else "dias"}",
                                    valueColor = ext.tealAccent,
                                    modifier = Modifier.weight(1f)
                                )
                                RhythmSubCard(
                                    label = "Nota média",
                                    value = avgRatingLabel,
                                    valueColor = Color(0xFFF59E0B),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        if (stats.topAuthors.isNotEmpty() || stats.topPublishers.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (stats.topAuthors.isNotEmpty()) {
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = "Top Autores: ",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = stats.topAuthors.take(3).joinToString(", ") { it.first },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.mutedText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                if (stats.topPublishers.isNotEmpty()) {
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = "Top Editoras: ",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = stats.topPublishers.take(3).joinToString(", ") { it.first },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.mutedText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                if (!isSharingWrapped) {
                                    isSharingWrapped = true
                                    scope.launch {
                                        val result = try {
                                            WrappedImageRenderer.renderAndShare(context, stats, primaryArgb)
                                        } finally {
                                            isSharingWrapped = false
                                        }
                                        result.onFailure { err ->
                                            snackbarHostState.showSnackbar("Erro ao gerar retrospectiva: ${err.message}")
                                        }
                                    }
                                }
                            },
                            enabled = !isSharingWrapped,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                        ) {
                            if (isSharingWrapped) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Compartilhar Retrospectiva $currentYear",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Breakdown by format & status (equal height)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EditorialCard(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Formatos", style = MaterialTheme.typography.titleSmall)
                            BookFormat.entries.forEach { format ->
                                val count = stats.countByFormat[format] ?: 0
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = format.icon(),
                                            contentDescription = null,
                                            tint = ext.mutedText,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(format.label, style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text(count.toString(), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }

                    EditorialCard(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Status", style = MaterialTheme.typography.titleSmall)
                            ReadingStatus.entries.forEach { status ->
                                val count = stats.countByStatus[status] ?: 0
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(status.label, style = MaterialTheme.typography.bodySmall)
                                    Text(count.toString(), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            // Recent reading history across all books
            if (recentHistory.isNotEmpty()) {
                item {
                    Text(
                        text = "Atividade recente",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(recentHistory.take(10), key = { it.id }) { entry ->
                    val book = booksById[entry.bookId]
                    if (book != null) {
                        EditorialCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onBookClick(book.id) }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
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
                                            imageVector = book.format.icon(),
                                            contentDescription = book.format.label,
                                            tint = if (book.isAudiobook) ext.tealAccent else ext.mutedText,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = book.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    val rightMeta = buildString {
                                        append(formatEpochMillisDateOnly(entry.recordedAt))
                                        if (entry.durationMinutes != null) {
                                            append(" · ${formatDurationMinutes(entry.durationMinutes)}")
                                        } else if (entry.pageNumber != null) {
                                            append(" · Pág. ${entry.pageNumber}")
                                        } else if (entry.percentage != null) {
                                            append(" · ${entry.percentage.toInt()}%")
                                        }
                                    }
                                    Text(
                                        text = rightMeta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.mutedText,
                                        maxLines = 1
                                    )
                                }
                                if (entry.note.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = entry.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.mutedText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showGoalDialog) {
        var goalInput by remember { mutableStateOf(annualGoal.toString()) }
        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            title = { Text("Meta anual de leitura") },
            text = {
                OutlinedTextField(
                    value = goalInput,
                    onValueChange = { goalInput = it.filter { c -> c.isDigit() } },
                    label = { Text("Quantos livros em $currentYear?") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = goalInput.toIntOrNull()
                        if (parsed != null && parsed > 0) {
                            scope.launch { repository.setAnnualReadingGoal(parsed) }
                            showGoalDialog = false
                        }
                    }
                ) {
                    Text("Salvar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showGoalDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun EditorialMetricCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val ext = EstanteThemeColors.extended
    EditorialCard(modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = ext.mutedText
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun RhythmSubCard(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val ext = EstanteThemeColors.extended
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ext.softSurface,
        border = BorderStroke(1.dp, ext.cardBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = ext.mutedText
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = valueColor
            )
        }
    }
}
