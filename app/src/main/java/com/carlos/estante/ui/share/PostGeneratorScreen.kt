package com.carlos.estante.ui.share

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carlos.estante.data.repository.BookRepository
import com.carlos.estante.ui.components.EditorialCard
import com.carlos.estante.ui.theme.EstanteThemeColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PostGeneratorScreen(
    bookId: Long,
    repository: BookRepository,
    onNavigateBack: () -> Unit
) {
    val book by repository.observeBook(bookId).collectAsStateWithLifecycle(initialValue = null)
    val history by repository.observeHistoryForBook(bookId).collectAsStateWithLifecycle(initialValue = emptyList())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val ext = EstanteThemeColors.extended
    val primaryArgb = MaterialTheme.colorScheme.primary.toArgb()

    var config by remember {
        mutableStateOf(
            PostTemplateConfig(
                accentBorderColor = primaryArgb
            )
        )
    }
    var coverBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var generatedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isGenerating by remember { mutableStateOf(false) }
    var showCommentDropdown by remember { mutableStateOf(false) }

    // Load cover bitmap once
    LaunchedEffect(book?.coverUrl) {
        coverBitmap = PostImageRenderer.loadCoverBitmap(context, book?.coverUrl)
    }

    // Re-render lightweight live preview whenever config or cover changes (debounced for smooth slider drags)
    LaunchedEffect(book, coverBitmap, config) {
        val currentBook = book ?: return@LaunchedEffect
        kotlinx.coroutines.delay(90L)
        val rendered = withContext(Dispatchers.Default) {
            PostImageRenderer.renderBitmap(
                book = currentBook,
                coverBitmap = coverBitmap,
                config = config,
                scaleFactor = 0.45f
            )
        }
        previewBitmap = rendered
    }

    val commentOptions = remember(book?.reviewComment, history) {
        val list = mutableListOf<Pair<String, String?>>("Sem comentário" to null)
        book?.reviewComment?.takeIf { it.isNotBlank() }?.let { review ->
            list.add("Comentário do livro" to review)
        }
        history.filter { it.note.isNotBlank() && it.note != "Leitura iniciada" && it.note != "Leitura concluída" }
            .forEachIndexed { idx, entry ->
                val snippet = entry.note.take(32) + if (entry.note.length > 32) "..." else ""
                list.add("Nota ${idx + 1}: $snippet" to entry.note)
            }
        list
    }

    val selectedCommentLabel = commentOptions.firstOrNull { it.second == config.selectedComment }?.first
        ?: "Sem comentário"

    val titleColorSwatches = listOf(
        Color.White,
        Color(0xFFF6EFE4),
        Color(0xFF1A1918),
        Color(0xFFF0C66B),
        MaterialTheme.colorScheme.primary
    )

    val solidBgSwatches = listOf(
        Color(0xFF11141B),
        Color(0xFF1E355E),
        Color(0xFF0F544A),
        Color(0xFF3A296E),
        Color(0xFF231C16),
        Color(0xFFF6F8FB)
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        val currentBook = book
        if (currentBook == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Stitch Top bar: circular 36dp Back button + "Gerar post" + 1dp divider
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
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
                        text = "Gerar post",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = ext.cardBorder, thickness = 1.dp)
            }

            // Live Preview Section
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ext.softSurface)
                    .border(1.dp, ext.cardBorder, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                val bmp = previewBitmap
                if (bmp != null) {
                    val aspect = if (config.layoutType == PostLayoutType.STORY) 9f / 16f else 2f / 1f
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Prévia do post",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .then(
                                if (config.layoutType == PostLayoutType.STORY) {
                                    Modifier.heightIn(max = 320.dp).aspectRatio(aspect)
                                } else {
                                    Modifier.fillMaxWidth().aspectRatio(aspect)
                                }
                            )
                    )
                } else {
                    CircularProgressIndicator(modifier = Modifier.padding(32.dp))
                }
            }

            // Helper to render full-res bitmap for quick actions
            suspend fun renderFullRes(): Bitmap = withContext(Dispatchers.Default) {
                PostImageRenderer.renderBitmap(
                    book = currentBook,
                    coverBitmap = coverBitmap,
                    config = config,
                    scaleFactor = 1f
                )
            }

            // Generate Final Image CTA + 3 direct action buttons (Stitch layout)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        scope.launch {
                            isGenerating = true
                            generatedBitmap = renderFullRes()
                            isGenerating = false
                        }
                    },
                    enabled = !isGenerating,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.IosShare,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Gerar imagem final", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ext.cardBackground,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !isGenerating) {
                                scope.launch {
                                    isGenerating = true
                                    runCatching {
                                        val bmp = renderFullRes()
                                        val uri = PostImageRenderer.saveToShareCache(context, bmp)
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "image/png"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            clipData = ClipData.newRawUri("Estante Post", uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Compartilhar leitura"))
                                    }.onFailure { err ->
                                        snackbarHostState.showSnackbar("Erro ao compartilhar: ${err.message}")
                                    }
                                    isGenerating = false
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Compartilhar", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ext.cardBackground,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !isGenerating) {
                                scope.launch {
                                    isGenerating = true
                                    runCatching {
                                        val bmp = renderFullRes()
                                        val uri = PostImageRenderer.saveToShareCache(context, bmp)
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(
                                            ClipData.newUri(context.contentResolver, "Estante Post", uri)
                                        )
                                    }.onSuccess {
                                        snackbarHostState.showSnackbar("Imagem copiada para a área de transferência!")
                                    }.onFailure { err ->
                                        snackbarHostState.showSnackbar("Erro ao copiar: ${err.message}")
                                    }
                                    isGenerating = false
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copiar", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ext.cardBackground,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !isGenerating) {
                                scope.launch {
                                    isGenerating = true
                                    val bmp = renderFullRes()
                                    PostImageRenderer.saveToGallery(context, bmp, currentBook.title)
                                        .onSuccess {
                                            snackbarHostState.showSnackbar("Salvo na Galeria (Pictures/Estante)!")
                                        }
                                        .onFailure { err ->
                                            snackbarHostState.showSnackbar("Erro ao salvar: ${err.message}")
                                        }
                                    isGenerating = false
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Baixar", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }

            // Layout Type (Story / Miniatura) & Background Mode — Stitch segmented controls
            EditorialCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Tipo", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(8.dp))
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
                            PostLayoutType.entries.forEach { type ->
                                val selected = config.layoutType == type
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable { config = config.copy(layoutType = type) }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = type.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else ext.mutedText
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Personalização do fundo", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(8.dp))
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
                            PostBackgroundMode.entries.forEach { mode ->
                                val selected = config.backgroundMode == mode
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable { config = config.copy(backgroundMode = mode) }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = mode.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else ext.mutedText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (config.backgroundMode == PostBackgroundMode.BOOK_COVER) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Intensidade do desfoque", style = MaterialTheme.typography.labelMedium, color = ext.mutedText)
                        Slider(
                            value = config.blurIntensity,
                            onValueChange = { config = config.copy(blurIntensity = it) },
                            valueRange = 0f..1f
                        )
                    }

                    if (config.backgroundMode == PostBackgroundMode.SOLID_COLOR) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Cor do fundo", style = MaterialTheme.typography.labelMedium, color = ext.mutedText)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            solidBgSwatches.forEach { color ->
                                val selected = config.solidBgColor == color.toArgb()
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else ext.cardBorder,
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            config = config.copy(solidBgColor = color.toArgb())
                                        }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Cor do título", style = MaterialTheme.typography.labelMedium, color = ext.mutedText)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        titleColorSwatches.forEach { color ->
                            val selected = config.titleColor == color.toArgb()
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else ext.cardBorder,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        config = config.copy(titleColor = color.toArgb())
                                    }
                            )
                        }
                    }
                }
            }

            // Toggle checkboxes
            PostCheckboxRow(
                label = "Exibir capa do livro",
                checked = config.showCover,
                onCheckedChange = { config = config.copy(showCover = it) }
            )
            PostCheckboxRow(
                label = "Exibir título / autores",
                checked = config.showTitleAndAuthor,
                onCheckedChange = { config = config.copy(showTitleAndAuthor = it) }
            )
            PostCheckboxRow(
                label = "Exibir avaliação (estrelas)",
                checked = config.showRating,
                onCheckedChange = { config = config.copy(showRating = it) }
            )
            PostCheckboxRow(
                label = "Exibir progresso da leitura",
                checked = config.showProgress,
                onCheckedChange = { config = config.copy(showProgress = it) }
            )

            // Comment / Note selector
            EditorialCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { showCommentDropdown = true }
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Comentário ou nota no post",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.mutedText
                            )
                            Text(
                                text = selectedCommentLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = ext.mutedText)
                    }
                    DropdownMenu(
                        expanded = showCommentDropdown,
                        onDismissRequest = { showCommentDropdown = false }
                    ) {
                        commentOptions.forEach { (label, value) ->
                            DropdownMenuItem(
                                text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                onClick = {
                                    config = config.copy(selectedComment = value)
                                    showCommentDropdown = false
                                }
                            )
                        }
                    }
                }
            }

            PostCheckboxRow(
                label = "Exibir bordas arredondadas",
                checked = config.roundedCorners,
                onCheckedChange = { config = config.copy(roundedCorners = it) }
            )
            PostCheckboxRow(
                label = "Exibir borda colorida",
                checked = config.coloredBorder,
                onCheckedChange = {
                    config = config.copy(
                        coloredBorder = it,
                        accentBorderColor = primaryArgb
                    )
                }
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // "Imagem gerada" Modal (Compartilhar | Copiar | Download)
    val finalBmp = generatedBitmap
    val currentBook = book
    if (finalBmp != null && currentBook != null) {
        Dialog(onDismissRequest = { generatedBitmap = null }) {
            EditorialCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp
            ) {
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
                            text = "Imagem gerada",
                            style = MaterialTheme.typography.titleMedium
                        )
                        IconButton(
                            onClick = { generatedBitmap = null },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Fechar")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        val uri = PostImageRenderer.saveToShareCache(context, finalBmp)
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "image/png"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            clipData = ClipData.newRawUri("Estante Post", uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Compartilhar leitura"))
                                    }.onFailure { err ->
                                        snackbarHostState.showSnackbar("Erro ao compartilhar: ${err.message}")
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1.2f)
                                .height(40.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Compartilhar", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        val uri = PostImageRenderer.saveToShareCache(context, finalBmp)
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(
                                            ClipData.newUri(context.contentResolver, "Estante Post", uri)
                                        )
                                    }.onSuccess {
                                        snackbarHostState.showSnackbar("Imagem copiada para a área de transferência!")
                                    }.onFailure { err ->
                                        snackbarHostState.showSnackbar("Erro ao copiar: ${err.message}")
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ext.cardBorder),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(0.9f)
                                .height(40.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copiar", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    PostImageRenderer.saveToGallery(context, finalBmp, currentBook.title)
                                        .onSuccess {
                                            snackbarHostState.showSnackbar("Salvo na Galeria (Pictures/Estante)!")
                                        }
                                        .onFailure { err ->
                                            snackbarHostState.showSnackbar("Erro ao salvar: ${err.message}")
                                        }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ext.cardBorder),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Download", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ext.softSurface)
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = finalBmp.asImageBitmap(),
                            contentDescription = "Imagem final",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PostCheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    EditorialCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 12.dp,
        onClick = { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    }
}
