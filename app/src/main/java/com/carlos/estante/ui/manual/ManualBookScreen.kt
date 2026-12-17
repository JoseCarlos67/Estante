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

    var title by remember { mutableStateOf("") }
    var authors by remember { mutableStateOf("") }
    var isbn by remember { mutableStateOf(prefillIsbn.orEmpty()) }
    var publisher by remember { mutableStateOf("") }
    var publishedYear by remember { mutableStateOf("") }
    var totalPages by remember { mutableStateOf("") }
    var narrator by remember { mutableStateOf("") }
    var durationHours by remember { mutableStateOf("") }
    var durationMinutes by remember { mutableStateOf("") }
    var coverUrl by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var format by remember { mutableStateOf(BookFormat.PHYSICAL) }
    var status by remember { mutableStateOf(ReadingStatus.WANT_TO_READ) }
    var titleError by remember { mutableStateOf(false) }
    var initialized by remember { mutableStateOf(false) }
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
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            destFile.outputStream().use { output -> input.copyTo(output) }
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
                enabled = !isSaving,
                onClick = {
                    if (title.isBlank()) {
                        titleError = true
                        return@Button
                    }
                    if (isSaving) return@Button
                    isSaving = true
                    scope.launch {
                        val cleanedIsbn = isbn.trim().takeIf { it.isNotEmpty() }?.let {
                            StatusTransitionHelper.normalizeIsbn(it) ?: it
                        }
                        val computedDuration = ((durationHours.toIntOrNull() ?: 0) * 60) +
                            (durationMinutes.toIntOrNull() ?: 0)
                        val current = existingBook
                        if (current != null) {
                            repository.updateBook(
                                current.copy(
                                    title = title.trim(),
                                    authors = authors.trim().ifBlank { "Autor desconhecido" },
                                    isbn = cleanedIsbn,
                                    publisher = publisher.trim().takeIf { it.isNotEmpty() },
                                    publishedYear = publishedYear.trim().takeIf { it.isNotEmpty() },
                                    totalPages = totalPages.toIntOrNull() ?: 0,
                                    narrator = narrator.trim().takeIf { it.isNotEmpty() },
                                    totalDurationMinutes = computedDuration,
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
                                        totalPages = totalPages.toIntOrNull() ?: 0,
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
