package com.carlos.estante.ui.manual

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.text.input.KeyboardType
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Text(
                        text = if (bookId == null) "Cadastro Manual" else "Editar Edição",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        width = 66.dp,
                        height = 98.dp
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Capa da edição",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Use uma foto da galeria ou cole uma URL abaixo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText
                        )
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ext.cardBorder)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Escolher da galeria", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    titleError = false
                },
                label = { Text("Título *") },
                isError = titleError,
                supportingText = if (titleError) {
                    { Text("Informe o título do livro") }
                } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = authors,
                onValueChange = { authors = it },
                label = { Text("Autor(es)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = isbn,
                onValueChange = { isbn = it },
                label = { Text("ISBN (10 ou 13 dígitos)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = publisher,
                    onValueChange = { publisher = it },
                    label = { Text("Editora") },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f)
                )
                OutlinedTextField(
                    value = publishedYear,
                    onValueChange = { publishedYear = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("Ano") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = seriesName,
                    onValueChange = { seriesName = it },
                    label = { Text("Série / Saga (opcional)") },
                    placeholder = { Text("Ex.: Duna, Harry Potter") },
                    singleLine = true,
                    modifier = Modifier.weight(1.5f)
                )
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
                    label = { Text("Vol. #") },
                    placeholder = { Text("1") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(0.7f)
                )
            }

            Text("Formato", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BookFormat.entries.forEach { item ->
                    FilterChip(
                        selected = format == item,
                        onClick = { format = item },
                        leadingIcon = {
                            Icon(item.icon(), contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(item.label) }
                    )
                }
            }

            if (format == BookFormat.AUDIOBOOK) {
                OutlinedTextField(
                    value = narrator,
                    onValueChange = { narrator = it },
                    label = { Text("Narrador(a)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = durationHours,
                        onValueChange = { durationHours = it.filter { c -> c.isDigit() } },
                        label = { Text("Duração (horas)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = durationMinutes,
                        onValueChange = { durationMinutes = it.filter { c -> c.isDigit() } },
                        label = { Text("Minutos") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                OutlinedTextField(
                    value = totalPages,
                    onValueChange = { totalPages = it.filter { c -> c.isDigit() } },
                    label = { Text("Número de páginas") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = coverUrl,
                onValueChange = { coverUrl = it },
                label = { Text("URL ou arquivo da capa (opcional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (bookId == null) {
                Text("Status inicial", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReadingStatus.entries.forEach { item ->
                        FilterChip(
                            selected = status == item,
                            onClick = { status = item },
                            label = { Text(item.label) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Sinopse (opcional)") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(6.dp))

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
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (bookId == null) "Salvar na estante" else "Salvar alterações")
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
