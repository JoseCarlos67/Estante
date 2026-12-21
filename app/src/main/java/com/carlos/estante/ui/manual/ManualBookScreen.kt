package com.carlos.estante.ui.manual

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carlos.estante.data.local.entity.BookEntity
import com.carlos.estante.data.local.model.BookFormat
import com.carlos.estante.data.local.model.ReadingStatus
import com.carlos.estante.data.repository.AddBookResult
import com.carlos.estante.data.repository.BookRepository
import com.carlos.estante.domain.StatusTransitionHelper
import com.carlos.estante.ui.components.BookCover
import com.carlos.estante.ui.components.EditorialCard
import com.carlos.estante.ui.components.icon
import com.carlos.estante.ui.theme.EstanteThemeColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManualBookScreen(
    repository: BookRepository,
    bookId: Long? = null,
    prefillIsbn: String? = null,
    onNavigateBack: () -> Unit,
    onSaved: (Long) -> Unit
) {
    val existingBook by if (bookId != null) {
        repository.observeBook(bookId).collectAsStateWithLifecycle(initialValue = null)
    } else {
        remember { mutableStateOf<BookEntity?>(null) }
    }

    var title by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var authors by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var isbn by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(prefillIsbn.orEmpty()) }
    var publisher by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var publishedYear by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var seriesName by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var seriesOrder by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var totalPages by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var narrator by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var durationHours by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var durationMinutes by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var coverUrl by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var description by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var format by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(BookFormat.PHYSICAL) }
    var status by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(ReadingStatus.WANT_TO_READ) }
    var titleError by remember { mutableStateOf(false) }
    var initialized by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var duplicateBook by remember { mutableStateOf<BookEntity?>(null) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ext = EstanteThemeColors.extended

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val savedPath = withContext(Dispatchers.IO) {
                    runCatching {
                        val coversDir = File(context.filesDir, "covers").apply { mkdirs() }
                        val destFile = File(coversDir, "cover_${System.currentTimeMillis()}.jpg")
                        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: return@runCatching null
                        // Downscale large gallery photos to max 1080px to avoid OOM in cover rendering
                        val boundsOpts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
                        val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
                        var sampleSize = 1
                        while (maxDim / sampleSize > 1080) sampleSize *= 2
                        val decodeOpts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sampleSize }
                        val decoded = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                        if (decoded != null) {
                            try {
                                destFile.outputStream().use { out ->
                                    decoded.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, out)
                                }
                            } finally {
                                decoded.recycle()
                            }
                        } else {
                            destFile.writeBytes(bytes)
                        }
                        Uri.fromFile(destFile).toString()
                    }.getOrNull()
                }
                if (savedPath != null) {
                    coverUrl = savedPath
                }
            }
        }
    }

    LaunchedEffect(existingBook) {
        val current = existingBook
        if (current != null && !initialized) {
            title = current.title
            authors = current.authors
            isbn = current.isbn.orEmpty()
            publisher = current.publisher.orEmpty()
            publishedYear = current.publishedYear.orEmpty()
            seriesName = current.seriesName.orEmpty()
            seriesOrder = current.seriesOrder?.let { ord ->
                if (ord % 1f == 0f) ord.toInt().toString() else ord.toString()
            }.orEmpty()
            totalPages = current.totalPages.takeIf { it > 0 }?.toString().orEmpty()
            narrator = current.narrator.orEmpty()
            durationHours = (current.totalDurationMinutes / 60).takeIf { it > 0 }?.toString().orEmpty()
            durationMinutes = (current.totalDurationMinutes % 60).takeIf { it > 0 }?.toString().orEmpty()
            coverUrl = current.coverUrl.orEmpty()
            description = current.description.orEmpty()
            format = current.format
            status = current.status
            initialized = true
        }
    }

    val fieldShape = RoundedCornerShape(12.dp)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = ext.cardBackground,
        unfocusedContainerColor = ext.cardBackground,
        disabledContainerColor = ext.cardBackground,
        errorContainerColor = ext.cardBackground,
        unfocusedBorderColor = ext.cardBorder,
        focusedBorderColor = MaterialTheme.colorScheme.primary
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = onNavigateBack,
                        shape = CircleShape,
                        color = ext.cardBackground,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.size(36.dp)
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
                    Text(
                        text = if (bookId == null) "Cadastro manual" else "Editar edição",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = ext.cardBorder)
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Cover preview + gallery picker
            EditorialCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BookCover(
                        coverUrl = coverUrl.takeIf { it.isNotBlank() },
                        title = title.ifBlank { "Capa" },
                        format = format,
                        width = 80.dp,
                        height = 120.dp
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Capa da edição",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Use uma foto da galeria ou cole uma URL abaixo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText
                        )
                        Surface(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = ext.softSurface,
                            border = BorderStroke(1.dp, ext.cardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = "Escolher da galeria",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            StitchLabeledField(label = "Título *") {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        titleError = false
                    },
                    placeholder = { Text("Ex.: Duna") },
                    isError = titleError,
                    supportingText = if (titleError) {
                        { Text("Informe o título do livro") }
                    } else null,
                    singleLine = true,
                    shape = fieldShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            StitchLabeledField(label = "Autor(es)") {
                OutlinedTextField(
                    value = authors,
                    onValueChange = { authors = it },
                    placeholder = { Text("Ex.: Frank Herbert") },
                    singleLine = true,
                    shape = fieldShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            StitchLabeledField(label = "ISBN (10 ou 13 dígitos)") {
                OutlinedTextField(
                    value = isbn,
                    onValueChange = { isbn = it },
                    placeholder = { Text("978-8576573135") },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    singleLine = true,
                    shape = fieldShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StitchLabeledField(
                    label = "Editora",
                    modifier = Modifier.weight(2f)
                ) {
                    OutlinedTextField(
                        value = publisher,
                        onValueChange = { publisher = it },
                        placeholder = { Text("Ex.: Aleph") },
                        singleLine = true,
                        shape = fieldShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                StitchLabeledField(
                    label = "Ano",
                    modifier = Modifier.weight(1f)
                ) {
                    OutlinedTextField(
                        value = publishedYear,
                        onValueChange = { publishedYear = it.filter { c -> c.isDigit() }.take(4) },
                        placeholder = { Text("2021") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = fieldShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StitchLabeledField(
                    label = "Série / Saga",
                    modifier = Modifier.weight(2f)
                ) {
                    OutlinedTextField(
                        value = seriesName,
                        onValueChange = { seriesName = it },
                        placeholder = { Text("Ex.: Crônicas de Duna") },
                        singleLine = true,
                        shape = fieldShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                StitchLabeledField(
                    label = "Vol. #",
                    modifier = Modifier.weight(1f)
                ) {
                    OutlinedTextField(
                        value = seriesOrder,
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
                            seriesOrder = filtered
                        },
                        placeholder = { Text("1") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = fieldShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            StitchLabeledField(label = "Formato") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BookFormat.entries.forEach { item ->
                        val selected = format == item
                        Surface(
                            onClick = { format = item },
                            shape = CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.primary else ext.cardBackground,
                            border = if (selected) null else BorderStroke(1.dp, ext.cardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = item.icon(),
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else ext.mutedText,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (format == BookFormat.AUDIOBOOK) {
                StitchLabeledField(label = "Narrador(a)") {
                    OutlinedTextField(
                        value = narrator,
                        onValueChange = { narrator = it },
                        singleLine = true,
                        shape = fieldShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StitchLabeledField(
                        label = "Duração (horas)",
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = durationHours,
                            onValueChange = { durationHours = it.filter { c -> c.isDigit() } },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = fieldShape,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    StitchLabeledField(
                        label = "Minutos",
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = durationMinutes,
                            onValueChange = { durationMinutes = it.filter { c -> c.isDigit() } },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = fieldShape,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else {
                StitchLabeledField(label = "Páginas") {
                    OutlinedTextField(
                        value = totalPages,
                        onValueChange = { totalPages = it.filter { c -> c.isDigit() } },
                        placeholder = { Text("Ex.: 680") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = fieldShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            StitchLabeledField(label = "URL ou arquivo da capa (opcional)") {
                OutlinedTextField(
                    value = coverUrl,
                    onValueChange = { coverUrl = it },
                    placeholder = { Text("https://...") },
                    singleLine = true,
                    shape = fieldShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (bookId == null) {
                val primaryStatuses = listOf(
                    ReadingStatus.WANT_TO_READ,
                    ReadingStatus.READING,
                    ReadingStatus.READ
                )
                StitchLabeledField(label = "Status") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        primaryStatuses.forEach { item ->
                            val selected = status == item
                            Surface(
                                onClick = { status = item },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else ext.cardBackground,
                                border = if (selected) null else BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            StitchLabeledField(label = "Sinopse") {
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    placeholder = { Text("Resumo ou anotações sobre a edição (opcional)") },
                    minLines = 3,
                    shape = fieldShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                enabled = !isSaving && (bookId == null || existingBook != null),
                onClick = {
                    if (title.isBlank()) {
                        titleError = true
                        return@Button
                    }
                    if (isSaving) return@Button
                    if (bookId != null && existingBook == null) return@Button
                    isSaving = true
                    scope.launch {
                        try {
                            val cleanedIsbn = isbn.trim().takeIf { it.isNotEmpty() }?.let {
                                StatusTransitionHelper.normalizeIsbn(it) ?: it
                            }
                            val parsedPages = totalPages.take(6).toIntOrNull()?.coerceAtLeast(0) ?: 0
                            val parsedHours = durationHours.take(4).toIntOrNull()?.coerceAtLeast(0) ?: 0
                            val parsedMins = durationMinutes.take(4).toIntOrNull()?.coerceAtLeast(0) ?: 0
                            val computedDuration = (parsedHours * 60) + parsedMins
                            val cleanSeriesName = seriesName.trim().takeIf { it.isNotEmpty() }
                            val cleanSeriesOrder = if (cleanSeriesName != null) {
                                seriesOrder.toFloatOrNull()?.takeIf { it > 0f && it.isFinite() }
                            } else {
                                null
                            }
                            val current = existingBook
                            if (current != null) {
                                val clampedCurrentPage = if (parsedPages > 0) {
                                    current.currentPage.coerceIn(0, parsedPages)
                                } else {
                                    current.currentPage
                                }
                                val clampedCurrentDuration = if (computedDuration > 0) {
                                    current.currentDurationMinutes.coerceIn(0, computedDuration)
                                } else {
                                    current.currentDurationMinutes
                                }
                                repository.updateBook(
                                    current.copy(
                                        title = title.trim(),
                                        authors = authors.trim().ifBlank { "Autor desconhecido" },
                                        isbn = cleanedIsbn,
                                        publisher = publisher.trim().takeIf { it.isNotEmpty() },
                                        publishedYear = publishedYear.trim().takeIf { it.isNotEmpty() },
                                        seriesName = cleanSeriesName,
                                        seriesOrder = cleanSeriesOrder,
                                        totalPages = parsedPages,
                                        currentPage = clampedCurrentPage,
                                        narrator = narrator.trim().takeIf { it.isNotEmpty() },
                                        totalDurationMinutes = computedDuration,
                                        currentDurationMinutes = clampedCurrentDuration,
                                        coverUrl = coverUrl.trim().takeIf { it.isNotEmpty() },
                                        description = description.trim().takeIf { it.isNotEmpty() },
                                        format = format
                                    )
                                )
                                onSaved(current.id)
                            } else {
                                when (
                                    val result = repository.addBook(
                                        BookEntity(
                                            title = title.trim(),
                                            authors = authors.trim().ifBlank { "Autor desconhecido" },
                                            isbn = cleanedIsbn,
                                            publisher = publisher.trim().takeIf { it.isNotEmpty() },
                                            publishedYear = publishedYear.trim().takeIf { it.isNotEmpty() },
                                            seriesName = cleanSeriesName,
                                            seriesOrder = cleanSeriesOrder,
                                            totalPages = parsedPages,
                                            narrator = narrator.trim().takeIf { it.isNotEmpty() },
                                            totalDurationMinutes = computedDuration,
                                            coverUrl = coverUrl.trim().takeIf { it.isNotEmpty() },
                                            description = description.trim().takeIf { it.isNotEmpty() },
                                            format = format,
                                            status = status
                                        )
                                    )
                                ) {
                                    is AddBookResult.Added -> onSaved(result.bookId)
                                    is AddBookResult.Duplicate -> {
                                        isSaving = false
                                        duplicateBook = result.existingBook
                                    }
                                }
                            }
                        } catch (_: Throwable) {
                            isSaving = false
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(
                    text = if (bookId == null) "Salvar na estante" else "Salvar alterações",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    val existingDuplicate = duplicateBook
    if (existingDuplicate != null) {
        AlertDialog(
            onDismissRequest = { duplicateBook = null },
            title = { Text("Livro já cadastrado") },
            text = {
                Text("\"${existingDuplicate.title}\" (${existingDuplicate.authors}) já está na sua estante. Não é possível cadastrá-lo novamente.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        duplicateBook = null
                        onSaved(existingDuplicate.id)
                    }
                ) {
                    Text("Abrir livro")
                }
            },
            dismissButton = {
                TextButton(onClick = { duplicateBook = null }) {
                    Text("Fechar")
                }
            }
        )
    }
}

@Composable
private fun StitchLabeledField(
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        content()
    }
}
