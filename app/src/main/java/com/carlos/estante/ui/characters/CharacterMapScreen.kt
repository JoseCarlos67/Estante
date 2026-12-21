package com.carlos.estante.ui.characters

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carlos.estante.data.local.entity.BookCharacterEntity
import com.carlos.estante.data.local.entity.BookEntity
import com.carlos.estante.data.local.entity.CharacterRelationEntity
import com.carlos.estante.data.local.model.CharacterRole
import com.carlos.estante.data.local.model.RelationType
import com.carlos.estante.data.repository.BookRepository
import com.carlos.estante.ui.components.EditorialCard
import com.carlos.estante.ui.theme.EstanteThemeColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

fun CharacterRole.accentColor(): Color = when (this) {
    CharacterRole.PROTAGONIST -> Color(0xFF6366F1)
    CharacterRole.ANTAGONIST -> Color(0xFFEF4444)
    CharacterRole.ALLY -> Color(0xFF14B8A6)
    CharacterRole.FAMILY -> Color(0xFFF59E0B)
    CharacterRole.MENTOR -> Color(0xFF8B5CF6)
    CharacterRole.ROMANCE -> Color(0xFFEC4899)
    CharacterRole.RIVAL -> Color(0xFFF97316)
    CharacterRole.HISTORICAL -> Color(0xFF06B6D4)
    CharacterRole.FACTION -> Color(0xFF10B981)
    CharacterRole.SUPPORTING -> Color(0xFF94A3B8)
}

private val CUSTOM_GROUP_PALETTE: List<Pair<String, Color>> = listOf(
    "#8B5CF6" to Color(0xFF8B5CF6), // Violeta
    "#06B6D4" to Color(0xFF06B6D4), // Ciano
    "#10B981" to Color(0xFF10B981), // Esmeralda
    "#F59E0B" to Color(0xFFF59E0B), // Âmbar
    "#EC4899" to Color(0xFFEC4899), // Rosa
    "#F97316" to Color(0xFFF97316), // Laranja
    "#3B82F6" to Color(0xFF3B82F6), // Azul
    "#E11D48" to Color(0xFFE11D48)  // Carmesim
)

private fun parseGroupHexColor(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    val cleaned = hex.trim().removePrefix("#")
    val parsed = cleaned.toLongOrNull(16) ?: return null
    return when (cleaned.length) {
        6 -> Color(0xFF000000L or parsed)
        8 -> Color(parsed)
        else -> null
    }
}

fun BookCharacterEntity.displayRoleLabel(): String =
    customGroup?.takeIf { it.isNotBlank() } ?: role.label

fun BookCharacterEntity.displayAccentColor(): Color =
    parseGroupHexColor(customColorHex) ?: role.accentColor()

fun RelationType.lineColor(): Color = when (this) {
    RelationType.FAMILY -> Color(0xFFF59E0B)
    RelationType.ROMANCE -> Color(0xFFEC4899)
    RelationType.ALLY -> Color(0xFF14B8A6)
    RelationType.CONFLICT -> Color(0xFFEF4444)
    RelationType.NEUTRAL -> Color(0xFF94A3B8)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterMapScreen(
    bookId: Long,
    repository: BookRepository,
    onNavigateBack: () -> Unit
) {
    val book by repository.observeBook(bookId).collectAsStateWithLifecycle(initialValue = null)
    val characters by repository.observeCharactersForBook(bookId).collectAsStateWithLifecycle(initialValue = emptyList())
    val relations by repository.observeRelationsForBook(bookId).collectAsStateWithLifecycle(initialValue = emptyList())
    val allBooks by repository.observeAllBooks().collectAsStateWithLifecycle(initialValue = emptyList())
    val charCountsByBook by repository.observeCharacterCountsByBook().collectAsStateWithLifecycle(initialValue = emptyMap())

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val ext = EstanteThemeColors.extended
    val liveDragPositions = remember(bookId) { mutableStateMapOf<Long, Offset>() }
    var didAutoFit by remember(bookId) { mutableStateOf(false) }
    var pendingAutoFitAfterLayout by remember(bookId) { mutableStateOf(false) }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val rawJson = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                            ?: error("Não foi possível ler o arquivo")
                    }
                    repository.importCharacterMapJson(bookId, rawJson).getOrThrow()
                }.onSuccess { (addedChars, addedRels) ->
                    liveDragPositions.clear()
                    didAutoFit = false
                    snackbarHostState.showSnackbar("Mapa importado: $addedChars personagens e $addedRels relações.")
                }.onFailure { err ->
                    snackbarHostState.showSnackbar("Erro ao importar mapa: ${err.message}")
                }
            }
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val rawJson = repository.exportCharacterMapJson(bookId)
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(rawJson.toByteArray(Charsets.UTF_8))
                        } ?: error("Não foi possível gravar o arquivo")
                    }
                }.onSuccess {
                    snackbarHostState.showSnackbar("Mapa de personagens exportado!")
                }.onFailure { err ->
                    snackbarHostState.showSnackbar("Erro ao exportar mapa: ${err.message}")
                }
            }
        }
    }

    var activeTab by androidx.compose.runtime.saveable.rememberSaveable(bookId) { mutableIntStateOf(0) } // 0 = Mapa, 1 = Lista
    var selectedCharacterId by remember(bookId) { mutableStateOf<Long?>(null) }
    var searchQuery by androidx.compose.runtime.saveable.rememberSaveable(bookId) { mutableStateOf("") }

    var showAddCharacterDialog by remember { mutableStateOf(false) }
    var editingCharacter by remember { mutableStateOf<BookCharacterEntity?>(null) }
    var deletingCharacter by remember { mutableStateOf<BookCharacterEntity?>(null) }

    var showAddRelationDialog by remember { mutableStateOf(false) }
    var preselectedFromId by remember { mutableStateOf<Long?>(null) }
    var editingRelation by remember { mutableStateOf<CharacterRelationEntity?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }

    // Canvas pan/zoom state
    var scale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    val latestCharacters by rememberUpdatedState(characters)

    val importableBooks = remember(allBooks, charCountsByBook, bookId) {
        allBooks.filter { it.id != bookId && (charCountsByBook[it.id] ?: 0) > 0 }
    }
    val charactersById = remember(characters) { characters.associateBy { it.id } }
    val bookCustomGroups = remember(characters) {
        val seen = LinkedHashMap<String, Pair<String, String>>()
        characters.forEach { ch ->
            val group = ch.customGroup?.trim()?.takeIf { it.isNotEmpty() } ?: return@forEach
            val key = group.lowercase()
            if (key !in seen) {
                seen[key] = group to (ch.customColorHex ?: CUSTOM_GROUP_PALETTE.first().first)
            }
        }
        seen.values.toList()
    }
    val selectedCharacter = selectedCharacterId?.let { charactersById[it] }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            // In Map mode (activeTab == 0), floating controls live cleanly INSIDE the framed canvas
            if (activeTab == 1 && selectedCharacter == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (characters.size >= 2) {
                        Surface(
                            shape = CircleShape,
                            color = ext.cardBackground,
                            border = BorderStroke(1.dp, ext.cardBorder),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable {
                                    preselectedFromId = null
                                    showAddRelationDialog = true
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Link,
                                    contentDescription = "Nova conexão",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        shadowElevation = 5.dp,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .clickable { showAddCharacterDialog = true }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PersonAdd,
                                contentDescription = "Novo personagem",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            // Top bar (Stitch style: circular 36dp buttons + 1dp bottom divider)
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Mapa de personagens",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val bookSubtitle = listOfNotNull(
                                book?.title?.takeIf { it.isNotBlank() },
                                book?.authors?.takeIf { it.isNotBlank() }
                            ).joinToString(" · ")
                            Text(
                                text = bookSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = ext.cardBackground,
                            border = BorderStroke(1.dp, ext.cardBorder),
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable { showImportDialog = true }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Upload,
                                    contentDescription = "Importar mapa",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (characters.isNotEmpty()) {
                            var showExportMenu by remember { mutableStateOf(false) }
                            Box {
                                Surface(
                                    shape = CircleShape,
                                    color = ext.cardBackground,
                                    border = BorderStroke(1.dp, ext.cardBorder),
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .clickable { showExportMenu = true }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Download,
                                            contentDescription = "Exportar mapa",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                androidx.compose.material3.DropdownMenu(
                                    expanded = showExportMenu,
                                    onDismissRequest = { showExportMenu = false }
                                ) {
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text("Exportar JSON (Desktop / Backup)") },
                                        onClick = {
                                            showExportMenu = false
                                            val slug = (book?.title ?: "mapa")
                                                .lowercase()
                                                .replace(Regex("[^a-z0-9]+"), "-")
                                                .trim('-')
                                                .ifBlank { "mapa" }
                                            exportJsonLauncher.launch("mapa-$slug.json")
                                        }
                                    )
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text("Salvar imagem PNG na Galeria") },
                                        onClick = {
                                            showExportMenu = false
                                            scope.launch {
                                                CharacterMapPngRenderer.renderAndSaveToGallery(
                                                    context = context,
                                                    bookTitle = book?.title ?: "Estante",
                                                    characters = characters,
                                                    relations = relations
                                                ).onSuccess {
                                                    snackbarHostState.showSnackbar("Mapa salvo em Pictures/Estante!")
                                                }.onFailure { err ->
                                                    snackbarHostState.showSnackbar("Erro ao gerar PNG: ${err.message}")
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                        if (activeTab == 0 && characters.isNotEmpty()) {
                            Surface(
                                shape = CircleShape,
                                color = ext.cardBackground,
                                border = BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        scope.launch {
                                            pendingAutoFitAfterLayout = true
                                            repository.autoLayoutCharacters(bookId)
                                            liveDragPositions.clear()
                                            snackbarHostState.showSnackbar("Mapa reorganizado com repulsão")
                                        }
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoFixHigh,
                                        contentDescription = "Auto-organizar mapa",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                androidx.compose.material3.HorizontalDivider(color = ext.cardBorder, thickness = 1.dp)
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Segmented Toggle: Mapa | Lista (Stitch softSurface tray)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ext.softSurface,
                border = BorderStroke(1.dp, ext.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        0 to "Mapa (${characters.size})",
                        1 to "Lista (${relations.size} relações)"
                    ).forEach { (idx, label) ->
                        val selected = activeTab == idx
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clickable { activeTab = idx }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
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

            Spacer(modifier = Modifier.height(10.dp))

            if (characters.isEmpty()) {
                // Empty State
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Nenhum personagem ainda",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Adicione os personagens deste livro e conecte suas relações para nunca mais se perder na história.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = { showAddCharacterDialog = true },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Adicionar primeiro personagem")
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showImportDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ext.cardBorder)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Importar mapa (JSON ou outro livro)")
                    }
                }
            } else if (activeTab == 0) {
                // Interactive Graph Canvas Mode (Stitch framed dotted canvas)
                val isDarkTheme = MaterialTheme.colorScheme.background.red < 0.5f
                val canvasBg = if (isDarkTheme) MaterialTheme.colorScheme.surfaceContainerLowest else ext.softSurface.copy(alpha = 0.45f)
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(canvasBg)
                        .border(1.dp, ext.cardBorder, RoundedCornerShape(20.dp))
                        .pointerInput(Unit) {
                            detectTapGestures(onTap = { selectedCharacterId = null })
                        }
                        .pointerInput(Unit) {
                            detectTransformGestures { centroid, pan, zoom, _ ->
                                val oldScale = scale
                                val newScale = (oldScale * zoom).coerceIn(0.3f, 2.2f)
                                val zoomRatio = newScale / oldScale
                                val canvasCenter = Offset(size.width / 2f, size.height / 2f)
                                val focus = centroid - canvasCenter
                                panOffset = focus + (panOffset - focus) * zoomRatio + pan
                                scale = newScale
                            }
                        }
                ) {
                    val density = LocalDensity.current
                    val dpToPx = density.density
                    val centerX = with(density) { (maxWidth / 2).toPx() }
                    val centerY = with(density) { (maxHeight / 2).toPx() }
                    val viewportWidthDp = maxWidth.value
                    val viewportHeightDp = maxHeight.value
                    val dotColor = ext.cardBorder.copy(alpha = 0.45f)

                    fun fitAllNodes() {
                        if (characters.isEmpty()) return
                        val minX = characters.minOf { it.posX } - 96f
                        val maxX = characters.maxOf { it.posX } + 96f
                        val minY = characters.minOf { it.posY } - 56f
                        val maxY = characters.maxOf { it.posY } + 56f
                        val spanW = (maxX - minX).coerceAtLeast(180f)
                        val spanH = (maxY - minY).coerceAtLeast(120f)
                        val availW = (viewportWidthDp - 24f).coerceAtLeast(200f)
                        val availH = (viewportHeightDp - 56f).coerceAtLeast(200f)
                        val fitScale = minOf(availW / spanW, availH / spanH).coerceIn(0.22f, 1.1f)
                        val worldCenterX = (minX + maxX) / 2f
                        val worldCenterY = (minY + maxY) / 2f
                        scale = fitScale
                        panOffset = Offset(
                            x = -worldCenterX * dpToPx * fitScale,
                            y = -worldCenterY * dpToPx * fitScale
                        )
                    }

                    // Auto-fit all nodes cleanly into viewport on first load or after auto-layout updates positions
                    LaunchedEffect(characters, viewportWidthDp, viewportHeightDp) {
                        if (characters.isNotEmpty() && (!didAutoFit || pendingAutoFitAfterLayout)) {
                            didAutoFit = true
                            pendingAutoFitAfterLayout = false
                            fitAllNodes()
                        }
                    }

                    // #1 Focus Mode: IDs directly connected to the selected character
                    val connectedToSelectedIds = remember(selectedCharacterId, relations) {
                        val sel = selectedCharacterId ?: return@remember emptySet<Long>()
                        buildSet {
                            add(sel)
                            relations.forEach { rel ->
                                if (rel.fromCharacterId == sel) add(rel.toCharacterId)
                                if (rel.toCharacterId == sel) add(rel.fromCharacterId)
                            }
                        }
                    }

                    fun screenPos(ch: BookCharacterEntity): Offset {
                        val world = liveDragPositions[ch.id] ?: Offset(ch.posX, ch.posY)
                        return Offset(
                            x = centerX + world.x * dpToPx * scale + panOffset.x,
                            y = centerY + world.y * dpToPx * scale + panOffset.y
                        )
                    }

                    // Precompute perpendicular offsets for parallel relations between the same pair of characters
                    val relationOffsets = remember(relations) {
                        val grouped = relations.groupBy { rel ->
                            minOf(rel.fromCharacterId, rel.toCharacterId) to maxOf(rel.fromCharacterId, rel.toCharacterId)
                        }
                        buildMap<Long, Float> {
                            grouped.values.forEach { group ->
                                val count = group.size
                                group.forEachIndexed { idx, rel ->
                                    val centered = idx - (count - 1) / 2f
                                    put(rel.id, centered * 32f)
                                }
                            }
                        }
                    }

                    // Helper computing smooth quadratic Bézier control point that avoids blocking nodes
                    fun edgeControlPoint(rel: CharacterRelationEntity, p1: Offset, p2: Offset): Offset {
                        val dx = p2.x - p1.x
                        val dy = p2.y - p1.y
                        val dist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
                        val nx = -dy / dist
                        val ny = dx / dist
                        val parallelOffset = (relationOffsets[rel.id] ?: 0f) * dpToPx * scale
                        val midX = (p1.x + p2.x) / 2f
                        val midY = (p1.y + p2.y) / 2f

                        // Check if any OTHER character node sits near the midpoint and would overlap the pill
                        val clearW = 105f * dpToPx * scale
                        val clearH = 54f * dpToPx * scale
                        var avoidBend = 0f
                        for (other in characters) {
                            if (other.id == rel.fromCharacterId || other.id == rel.toCharacterId) continue
                            val op = screenPos(other)
                            if (kotlin.math.abs(op.x - midX) < clearW && kotlin.math.abs(op.y - midY) < clearH) {
                                // Push curve away from the blocking node along normal vector
                                val dot = (op.x - midX) * nx + (op.y - midY) * ny
                                val pushDir = if (dot >= 0f) -1f else 1f
                                avoidBend = pushDir * (145f * dpToPx * scale)
                                break
                            }
                        }

                        // Gentle organic arc for long edges if not already bent
                        val autoBend = if (parallelOffset == 0f && avoidBend == 0f && dist > 175f * dpToPx * scale) {
                            val sign = if (rel.fromCharacterId < rel.toCharacterId) 1f else -1f
                            sign * (dist * 0.10f).coerceIn(14f, 44f)
                        } else {
                            0f
                        }
                        val bend = parallelOffset * 1.6f + avoidBend + autoBend
                        return Offset(midX + nx * bend, midY + ny * bend)
                    }

                    // Background dot grid + curved relation edges
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Subtle dot grid
                        val step = (44f * scale).coerceAtLeast(24f)
                        val startX = ((panOffset.x % step) + step) % step
                        val startY = ((panOffset.y % step) + step) % step
                        var gx = startX
                        while (gx < size.width) {
                            var gy = startY
                            while (gy < size.height) {
                                drawCircle(color = dotColor, radius = 1.6f, center = Offset(gx, gy))
                                gy += step
                            }
                            gx += step
                        }

                        val conflictDash = PathEffect.dashPathEffect(floatArrayOf(14f, 9f), 0f)

                        // Curved relation edges (#2 Bézier + dashed conflict style)
                        relations.forEach { rel ->
                            val fromCh = charactersById[rel.fromCharacterId] ?: return@forEach
                            val toCh = charactersById[rel.toCharacterId] ?: return@forEach
                            val p1 = screenPos(fromCh)
                            val p2 = screenPos(toCh)
                            val ctrl = edgeControlPoint(rel, p1, p2)

                            val isHighlighted = selectedCharacterId == null ||
                                selectedCharacterId == rel.fromCharacterId ||
                                selectedCharacterId == rel.toCharacterId
                            val baseColor = rel.relationType.lineColor()
                            val strokeColor = if (isHighlighted) baseColor.copy(alpha = 0.88f) else baseColor.copy(alpha = 0.20f)
                            val strokeWidth = if (isHighlighted) 3.5f else 2f

                            val edgePath = Path().apply {
                                moveTo(p1.x, p1.y)
                                quadraticTo(ctrl.x, ctrl.y, p2.x, p2.y)
                            }
                            drawPath(
                                path = edgePath,
                                color = strokeColor,
                                style = Stroke(
                                    width = strokeWidth,
                                    cap = StrokeCap.Round,
                                    pathEffect = if (rel.relationType == RelationType.CONFLICT) conflictDash else null
                                )
                            )

                            if (rel.isDirected) {
                                // Tangent angle of quadratic Bézier at target p2 points from ctrl -> p2
                                val angle = atan2((p2.y - ctrl.y).toDouble(), (p2.x - ctrl.x).toDouble())
                                val dist = kotlin.math.hypot((p2.x - p1.x).toDouble(), (p2.y - p1.y).toDouble()).toFloat().coerceAtLeast(1f)
                                val halfW = 74f * dpToPx * scale
                                val halfH = 30f * dpToPx * scale
                                val absCos = kotlin.math.abs(cos(angle)).toFloat().coerceAtLeast(0.01f)
                                val absSin = kotlin.math.abs(sin(angle)).toFloat().coerceAtLeast(0.01f)
                                val arrowDist = minOf(halfW / absCos, halfH / absSin, dist * 0.45f)
                                val tip = Offset(
                                    x = p2.x - (arrowDist * cos(angle)).toFloat(),
                                    y = p2.y - (arrowDist * sin(angle)).toFloat()
                                )
                                val arrowSize = (10f * dpToPx * scale).coerceIn(8f, 22f)
                                val arrowPath = Path().apply {
                                    moveTo(tip.x, tip.y)
                                    lineTo(
                                        tip.x - (arrowSize * cos(angle - 0.5)).toFloat(),
                                        tip.y - (arrowSize * sin(angle - 0.5)).toFloat()
                                    )
                                    lineTo(
                                        tip.x - (arrowSize * cos(angle + 0.5)).toFloat(),
                                        tip.y - (arrowSize * sin(angle + 0.5)).toFloat()
                                    )
                                    close()
                                }
                                drawPath(path = arrowPath, color = strokeColor)
                            }
                        }
                    }

                    // Draggable character nodes (#1 Focus Mode dimming for unconnected nodes)
                    characters.forEach { character ->
                        val pos = screenPos(character)
                        val isSelected = selectedCharacterId == character.id
                        val isInFocus = selectedCharacterId == null || character.id in connectedToSelectedIds
                        val roleColor = character.displayAccentColor()

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ext.cardBackground,
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.2.dp,
                                color = if (isSelected) roleColor else roleColor.copy(alpha = 0.55f)
                            ),
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .zIndex(if (isSelected) 2f else 1f)
                                .layout { measurable, constraints ->
                                    val placeable = measurable.measure(constraints)
                                    layout(placeable.width, placeable.height) {
                                        placeable.placeRelative(
                                            x = (pos.x - placeable.width / 2f).roundToInt(),
                                            y = (pos.y - placeable.height / 2f).roundToInt()
                                        )
                                    }
                                }
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    alpha = if (isInFocus) 1f else 0.28f
                                }
                                .widthIn(min = 124.dp, max = 168.dp)
                                .pointerInput(character.id, scale, dpToPx) {
                                    detectDragGestures(
                                        onDragStart = {
                                            latestCharacters.forEach { ch ->
                                                if (ch.id !in liveDragPositions) {
                                                    liveDragPositions[ch.id] = Offset(ch.posX, ch.posY)
                                                }
                                            }
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            val current = liveDragPositions[character.id]
                                                ?: Offset(character.posX, character.posY)
                                            val nextX = current.x + dragAmount.x / dpToPx
                                            val nextY = current.y + dragAmount.y / dpToPx

                                            val snapshot = latestCharacters.associate { ch ->
                                                val p = liveDragPositions[ch.id] ?: Offset(ch.posX, ch.posY)
                                                ch.id to (p.x to p.y)
                                            }
                                            val resolved = CharacterGraphPhysics.applyDragRepulsion(
                                                positions = snapshot,
                                                draggedId = character.id,
                                                targetX = nextX,
                                                targetY = nextY
                                            )
                                            resolved.forEach { (id, posPair) ->
                                                liveDragPositions[id] = Offset(posPair.first, posPair.second)
                                            }
                                        },
                                        onDragEnd = {
                                            val moved = liveDragPositions.mapValues { (_, off) -> off.x to off.y }
                                            if (moved.isNotEmpty()) {
                                                scope.launch {
                                                    repository.updateCharacterPositions(moved, bookId)
                                                    liveDragPositions.clear()
                                                }
                                            } else {
                                                liveDragPositions.clear()
                                            }
                                        },
                                        onDragCancel = {
                                            val moved = liveDragPositions.mapValues { (_, off) -> off.x to off.y }
                                            if (moved.isNotEmpty()) {
                                                scope.launch {
                                                    repository.updateCharacterPositions(moved, bookId)
                                                    liveDragPositions.clear()
                                                }
                                            } else {
                                                liveDragPositions.clear()
                                            }
                                        }
                                    )
                                }
                                .clickable {
                                    selectedCharacterId = if (isSelected) null else character.id
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(roleColor)
                                    )
                                    Text(
                                        text = character.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = character.displayRoleLabel(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = roleColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Relation midpoint pill labels drawn ABOVE character nodes so nodes never hide them
                    relations.forEach { rel ->
                        val fromCh = charactersById[rel.fromCharacterId] ?: return@forEach
                        val toCh = charactersById[rel.toCharacterId] ?: return@forEach
                        val p1 = screenPos(fromCh)
                        val p2 = screenPos(toCh)
                        val ctrl = edgeControlPoint(rel, p1, p2)
                        // Exact Bézier point at t = 0.5: 0.25*p1 + 0.5*ctrl + 0.25*p2
                        val mid = Offset(
                            x = 0.25f * p1.x + 0.5f * ctrl.x + 0.25f * p2.x,
                            y = 0.25f * p1.y + 0.5f * ctrl.y + 0.25f * p2.y
                        )
                        val isHighlighted = selectedCharacterId == null ||
                            selectedCharacterId == rel.fromCharacterId ||
                            selectedCharacterId == rel.toCharacterId
                        val pillScale = if (selectedCharacterId != null && isHighlighted) {
                            scale.coerceAtLeast(0.76f)
                        } else {
                            scale.coerceAtLeast(0.56f)
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = ext.softSurface.copy(alpha = if (isHighlighted) 0.98f else 0.35f),
                            border = BorderStroke(
                                1.dp,
                                if (isHighlighted) ext.cardBorder else ext.cardBorder.copy(alpha = 0.35f)
                            ),
                            shadowElevation = if (isHighlighted) 2.dp else 0.dp,
                            modifier = Modifier
                                .zIndex(10f)
                                .layout { measurable, constraints ->
                                    val placeable = measurable.measure(constraints)
                                    layout(placeable.width, placeable.height) {
                                        placeable.placeRelative(
                                            x = (mid.x - placeable.width / 2f).roundToInt(),
                                            y = (mid.y - placeable.height / 2f).roundToInt()
                                        )
                                    }
                                }
                                .graphicsLayer {
                                    scaleX = pillScale
                                    scaleY = pillScale
                                    alpha = if (isHighlighted) 1f else 0.35f
                                }
                                .clickable { editingRelation = rel }
                        ) {
                            Text(
                                text = rel.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isHighlighted) MaterialTheme.colorScheme.onSurface else ext.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .widthIn(max = 108.dp)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // Unified bottom floating controls INSIDE the framed canvas (Stitch circular style, never clipping border)
                    if (selectedCharacter == null) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .zIndex(20f)
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Bottom-left: Center / Fit All
                            Surface(
                                shape = CircleShape,
                                color = ext.cardBackground.copy(alpha = 0.95f),
                                border = BorderStroke(1.dp, ext.cardBorder),
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable { fitAllNodes() }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.CenterFocusStrong,
                                        contentDescription = "Centralizar mapa",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            // Bottom-right: Create Link + Add Character
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (characters.size >= 2) {
                                    Surface(
                                        shape = CircleShape,
                                        color = ext.cardBackground.copy(alpha = 0.95f),
                                        border = BorderStroke(1.dp, ext.cardBorder),
                                        shadowElevation = 4.dp,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                preselectedFromId = null
                                                showAddRelationDialog = true
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Link,
                                                contentDescription = "Nova conexão",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    shadowElevation = 5.dp,
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .clickable { showAddCharacterDialog = true }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.PersonAdd,
                                            contentDescription = "Novo personagem",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bottom inspector card when a character is selected
                    if (selectedCharacter != null) {
                        val charRelations = relations.filter {
                            it.fromCharacterId == selectedCharacter.id || it.toCharacterId == selectedCharacter.id
                        }
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = ext.cardBackground,
                            border = BorderStroke(1.dp, ext.cardBorder),
                            shadowElevation = 10.dp,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .zIndex(25f)
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                                .pointerInput(Unit) {
                                    detectTapGestures { /* consume taps so canvas does not dismiss card */ }
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(10.dp)
                                                        .clip(CircleShape)
                                                        .background(selectedCharacter.displayAccentColor())
                                                )
                                                Text(
                                                    text = selectedCharacter.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = selectedCharacter.displayAccentColor().copy(alpha = 0.18f)
                                            ) {
                                                Text(
                                                    text = selectedCharacter.displayRoleLabel(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = selectedCharacter.displayAccentColor(),
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        if (!selectedCharacter.alias.isNullOrBlank()) {
                                            Text(
                                                text = "Também chamado de: ${selectedCharacter.alias}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ext.mutedText
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { selectedCharacterId = null },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = ext.mutedText, modifier = Modifier.size(18.dp))
                                    }
                                }

                                if (selectedCharacter.description.isNotBlank() || charRelations.isNotEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 260.dp)
                                            .verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        if (selectedCharacter.description.isNotBlank()) {
                                            Text(
                                                text = selectedCharacter.description,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }

                                        if (charRelations.isNotEmpty()) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                charRelations.forEach { rel ->
                                                    val isFrom = rel.fromCharacterId == selectedCharacter.id
                                                    val other = charactersById[if (isFrom) rel.toCharacterId else rel.fromCharacterId]
                                                        ?: return@forEach
                                                    val arrow = when {
                                                        !rel.isDirected -> "—"
                                                        isFrom -> "→"
                                                        else -> "←"
                                                    }
                                                    Surface(
                                                        shape = RoundedCornerShape(50),
                                                        color = rel.relationType.lineColor().copy(alpha = 0.16f),
                                                        modifier = Modifier.clickable { editingRelation = rel }
                                                    ) {
                                                        Text(
                                                            text = "$arrow ${rel.label} · ${other.name}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (characters.size >= 2) {
                                        Button(
                                            onClick = {
                                                preselectedFromId = selectedCharacter.id
                                                showAddRelationDialog = true
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(38.dp)
                                        ) {
                                            Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Conectar", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = ext.softSurface,
                                        border = BorderStroke(1.dp, ext.cardBorder),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { editingCharacter = selectedCharacter }
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxSize(),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Editar", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { deletingCharacter = selectedCharacter }
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxSize(),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = "Excluir personagem",
                                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Excluir", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onErrorContainer)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // List Mode with quick search
                val filteredCharacters = remember(characters, searchQuery) {
                    if (searchQuery.isBlank()) characters
                    else characters.filter {
                        it.name.contains(searchQuery, ignoreCase = true) ||
                            (it.alias?.contains(searchQuery, ignoreCase = true) == true) ||
                            it.description.contains(searchQuery, ignoreCase = true) ||
                            it.displayRoleLabel().contains(searchQuery, ignoreCase = true)
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Buscar personagem, apelido ou descrição...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = ext.mutedText) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Limpar", tint = ext.mutedText)
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ext.cardBackground,
                        unfocusedContainerColor = ext.cardBackground,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = ext.cardBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredCharacters, key = { it.id }) { character ->
                        val charRelations = relations.filter {
                            it.fromCharacterId == character.id || it.toCharacterId == character.id
                        }
                        val roleColor = character.displayAccentColor()

                        EditorialCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(roleColor)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = character.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (!character.alias.isNullOrBlank()) {
                                                Text(
                                                    text = character.alias,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ext.mutedText
                                                )
                                            }
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = roleColor.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = character.displayRoleLabel(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = roleColor,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { editingCharacter = character },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Editar", tint = ext.mutedText, modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(
                                            onClick = { deletingCharacter = character },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Excluir", tint = ext.mutedText, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }

                                if (character.description.isNotBlank()) {
                                    Text(
                                        text = character.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                if (charRelations.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        charRelations.forEach { rel ->
                                            val isFrom = rel.fromCharacterId == character.id
                                            val other = charactersById[if (isFrom) rel.toCharacterId else rel.fromCharacterId]
                                                ?: return@forEach
                                            val arrow = when {
                                                !rel.isDirected -> "—"
                                                isFrom -> "→"
                                                else -> "←"
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = rel.relationType.lineColor().copy(alpha = 0.16f),
                                                modifier = Modifier.clickable { editingRelation = rel }
                                            ) {
                                                Text(
                                                    text = "$arrow ${rel.label} · ${other.name}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Add Character Dialog
    if (showAddCharacterDialog) {
        CharacterEditorDialog(
            title = "Novo personagem",
            initialName = "",
            initialAlias = "",
            initialDescription = "",
            initialRole = CharacterRole.SUPPORTING,
            initialCustomGroup = null,
            initialCustomColorHex = null,
            bookCustomGroups = bookCustomGroups,
            onDismiss = { showAddCharacterDialog = false },
            onSave = { name, alias, desc, role, customGroup, customColorHex ->
                showAddCharacterDialog = false
                scope.launch {
                    val newId = repository.addCharacter(
                        bookId = bookId,
                        name = name,
                        alias = alias,
                        description = desc,
                        role = role,
                        customGroup = customGroup,
                        customColorHex = customColorHex
                    )
                    selectedCharacterId = newId
                }
            }
        )
    }

    // Edit Character Dialog
    val charToEdit = editingCharacter
    if (charToEdit != null) {
        CharacterEditorDialog(
            title = "Editar personagem",
            initialName = charToEdit.name,
            initialAlias = charToEdit.alias.orEmpty(),
            initialDescription = charToEdit.description,
            initialRole = charToEdit.role,
            initialCustomGroup = charToEdit.customGroup,
            initialCustomColorHex = charToEdit.customColorHex,
            bookCustomGroups = bookCustomGroups,
            onDismiss = { editingCharacter = null },
            onSave = { name, alias, desc, role, customGroup, customColorHex ->
                editingCharacter = null
                scope.launch {
                    val fresh = latestCharacters.find { it.id == charToEdit.id } ?: charToEdit
                    repository.updateCharacter(
                        fresh.copy(
                            name = name,
                            alias = alias,
                            description = desc,
                            role = role,
                            customGroup = customGroup,
                            customColorHex = customColorHex
                        )
                    )
                }
            }
        )
    }

    // Delete Character Confirm
    val charToDelete = deletingCharacter
    if (charToDelete != null) {
        AlertDialog(
            onDismissRequest = { deletingCharacter = null },
            title = { Text("Excluir personagem?") },
            text = { Text("Isso removerá \"${charToDelete.name}\" e todas as relações ligadas a ele.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        deletingCharacter = null
                        if (selectedCharacterId == charToDelete.id) selectedCharacterId = null
                        liveDragPositions.remove(charToDelete.id)
                        scope.launch {
                            repository.deleteCharacter(bookId, charToDelete.id)
                            snackbarHostState.showSnackbar("Personagem excluído")
                        }
                    }
                ) {
                    Text("Excluir", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingCharacter = null }) { Text("Cancelar") }
            }
        )
    }

    // Add Relation Dialog
    if (showAddRelationDialog && characters.size >= 2) {
        val initialFrom = preselectedFromId ?: characters.first().id
        val initialTo = characters.firstOrNull { it.id != initialFrom }?.id ?: characters.last().id
        RelationEditorDialog(
            title = "Conectar personagens",
            characters = characters,
            initialFromId = initialFrom,
            initialToId = initialTo,
            initialLabel = "",
            initialType = RelationType.NEUTRAL,
            initialDirected = false,
            onDelete = null,
            onDismiss = { showAddRelationDialog = false },
            onSave = { fromId, toId, label, type, directed ->
                showAddRelationDialog = false
                scope.launch {
                    repository.addRelation(bookId, fromId, toId, label, type, directed)
                }
            }
        )
    }

    // Edit Relation Dialog
    val relToEdit = editingRelation
    if (relToEdit != null && characters.size >= 2) {
        RelationEditorDialog(
            title = "Editar relação",
            characters = characters,
            initialFromId = relToEdit.fromCharacterId,
            initialToId = relToEdit.toCharacterId,
            initialLabel = relToEdit.label,
            initialType = relToEdit.relationType,
            initialDirected = relToEdit.isDirected,
            onDelete = {
                editingRelation = null
                scope.launch {
                    repository.deleteRelation(bookId, relToEdit.id)
                    snackbarHostState.showSnackbar("Relação removida")
                }
            },
            onDismiss = { editingRelation = null },
            onSave = { fromId, toId, label, type, directed ->
                editingRelation = null
                scope.launch {
                    repository.updateRelation(
                        relToEdit.copy(
                            fromCharacterId = fromId,
                            toCharacterId = toId,
                            label = label,
                            relationType = type,
                            isDirected = directed
                        )
                    )
                }
            }
        )
    }

    // Import Characters Dialog (JSON file or Another Book)
    if (showImportDialog) {
        ImportCharactersDialog(
            books = importableBooks,
            charCountsByBook = charCountsByBook,
            onDismiss = { showImportDialog = false },
            onImportJsonFile = {
                showImportDialog = false
                importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onSelectSourceBook = { sourceBook ->
                showImportDialog = false
                scope.launch {
                    val (addedChars, addedRels) = repository.importCharactersFromBook(
                        sourceBookId = sourceBook.id,
                        targetBookId = bookId
                    )
                    liveDragPositions.clear()
                    didAutoFit = false
                    snackbarHostState.showSnackbar(
                        "Importado de \"${sourceBook.title}\": $addedChars personagens e $addedRels relações."
                    )
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CharacterEditorDialog(
    title: String,
    initialName: String,
    initialAlias: String,
    initialDescription: String,
    initialRole: CharacterRole,
    initialCustomGroup: String?,
    initialCustomColorHex: String?,
    bookCustomGroups: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        alias: String?,
        description: String,
        role: CharacterRole,
        customGroup: String?,
        customColorHex: String?
    ) -> Unit
) {
    val ext = EstanteThemeColors.extended
    var name by remember { mutableStateOf(initialName) }
    var alias by remember { mutableStateOf(initialAlias) }
    var description by remember { mutableStateOf(initialDescription) }
    var role by remember { mutableStateOf(initialRole) }
    var selectedCustomGroup by remember { mutableStateOf(initialCustomGroup?.takeIf { it.isNotBlank() }) }
    var selectedCustomColorHex by remember { mutableStateOf(initialCustomColorHex) }

    var showNewGroupCreator by remember { mutableStateOf(false) }
    var newGroupName by remember { mutableStateOf("") }
    var newGroupColorHex by remember { mutableStateOf(CUSTOM_GROUP_PALETTE.first().first) }

    // Combine existing book custom groups with any newly created group in this dialog session
    val availableCustomGroups = remember(bookCustomGroups, selectedCustomGroup, selectedCustomColorHex) {
        val list = bookCustomGroups.toMutableList()
        val cur = selectedCustomGroup?.trim()
        if (!cur.isNullOrEmpty() && list.none { it.first.equals(cur, ignoreCase = true) }) {
            list.add(cur to (selectedCustomColorHex ?: CUSTOM_GROUP_PALETTE.first().first))
        }
        list
    }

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
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Drag handle (Stitch modal sheet pattern)
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(ext.cardBorder)
                        .align(Alignment.CenterHorizontally)
                )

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
                            text = "Mapa de personagens",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = ext.softSurface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Fechar",
                                tint = ext.mutedText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Live 2-line Stitch node preview
                val previewColor = parseGroupHexColor(selectedCustomColorHex) ?: role.accentColor()
                val previewRole = selectedCustomGroup?.takeIf { it.isNotBlank() } ?: role.label
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ext.softSurface.copy(alpha = 0.55f),
                    border = BorderStroke(1.5.dp, previewColor.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(previewColor)
                            )
                            Text(
                                text = name.trim().ifBlank { "Nome do personagem" },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (name.isBlank()) ext.mutedText else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = previewRole,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = previewColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome do personagem *") },
                    placeholder = { Text("Ex.: Aragorn") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = alias,
                    onValueChange = { alias = it },
                    label = { Text("Apelido ou título (opcional)") },
                    placeholder = { Text("Ex.: Passolargo, Herdeiro de Isildur") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Grupo / papel padrão", style = MaterialTheme.typography.labelMedium, color = ext.mutedText)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CharacterRole.entries.forEach { option ->
                        val selected = selectedCustomGroup == null && role == option
                        val color = option.accentColor()
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) color.copy(alpha = 0.25f) else ext.softSurface,
                            border = BorderStroke(1.dp, if (selected) color else ext.cardBorder),
                            modifier = Modifier.clickable {
                                role = option
                                selectedCustomGroup = null
                                selectedCustomColorHex = null
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Text("Grupos personalizados deste livro", style = MaterialTheme.typography.labelMedium, color = ext.mutedText)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableCustomGroups.forEach { (groupName, hex) ->
                        val selected = selectedCustomGroup.equals(groupName, ignoreCase = true)
                        val color = parseGroupHexColor(hex) ?: CUSTOM_GROUP_PALETTE.first().second
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) color.copy(alpha = 0.25f) else ext.softSurface,
                            border = BorderStroke(1.dp, if (selected) color else ext.cardBorder),
                            modifier = Modifier.clickable {
                                selectedCustomGroup = groupName
                                selectedCustomColorHex = hex
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                                Text(
                                    text = groupName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (showNewGroupCreator) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else ext.softSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                        modifier = Modifier.clickable { showNewGroupCreator = !showNewGroupCreator }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Novo grupo",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (showNewGroupCreator) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ext.softSurface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = newGroupName,
                                onValueChange = { newGroupName = it },
                                label = { Text("Nome do grupo para este livro") },
                                placeholder = { Text("Ex.: Escola de Mileto, Casa Stark") },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CUSTOM_GROUP_PALETTE.forEach { (hex, swatchColor) ->
                                    val isChosen = newGroupColorHex == hex
                                    Box(
                                        modifier = Modifier
                                            .size(if (isChosen) 26.dp else 22.dp)
                                            .clip(CircleShape)
                                            .background(swatchColor)
                                            .border(
                                                width = if (isChosen) 2.5.dp else 1.dp,
                                                color = if (isChosen) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                                shape = CircleShape
                                            )
                                            .clickable { newGroupColorHex = hex }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = {
                                        showNewGroupCreator = false
                                        newGroupName = ""
                                    }
                                ) {
                                    Text("Cancelar")
                                }
                                Button(
                                    enabled = newGroupName.isNotBlank(),
                                    onClick = {
                                        selectedCustomGroup = newGroupName.trim()
                                        selectedCustomColorHex = newGroupColorHex
                                        newGroupName = ""
                                        showNewGroupCreator = false
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text("Aplicar grupo")
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descrição e anotações (opcional)") },
                    placeholder = { Text("Quem é, traços marcantes, onde apareceu...") },
                    minLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ext.softSurface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onDismiss)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                "Cancelar",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Button(
                        enabled = name.isNotBlank(),
                        onClick = {
                            onSave(
                                name.trim(),
                                alias.trim().takeIf { it.isNotEmpty() },
                                description.trim(),
                                role,
                                selectedCustomGroup,
                                selectedCustomColorHex
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Text("Salvar", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RelationEditorDialog(
    title: String,
    characters: List<BookCharacterEntity>,
    initialFromId: Long,
    initialToId: Long,
    initialLabel: String,
    initialType: RelationType,
    initialDirected: Boolean,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
    onSave: (fromId: Long, toId: Long, label: String, type: RelationType, directed: Boolean) -> Unit
) {
    val ext = EstanteThemeColors.extended
    var fromId by remember { mutableStateOf(initialFromId) }
    var toId by remember { mutableStateOf(initialToId) }
    var label by remember { mutableStateOf(initialLabel) }
    var relationType by remember { mutableStateOf(initialType) }
    var isDirected by remember { mutableStateOf(initialDirected) }
    var showFromMenu by remember { mutableStateOf(false) }
    var showToMenu by remember { mutableStateOf(false) }

    val fromChar = characters.firstOrNull { it.id == fromId } ?: characters.first()
    val toChar = characters.firstOrNull { it.id == toId } ?: characters.last()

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
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Drag handle (Stitch modal sheet pattern)
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(ext.cardBorder)
                        .align(Alignment.CenterHorizontally)
                )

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
                            text = "Mapa de personagens",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = ext.softSurface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Fechar",
                                tint = ext.mutedText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // From & To pickers styled like 2-line Stitch graph nodes + Swap button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        val fromColor = fromChar.displayAccentColor()
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ext.softSurface.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, fromColor.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showFromMenu = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(fromColor)
                                        )
                                        Text(
                                            text = fromChar.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = fromChar.displayRoleLabel(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = fromColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = ext.mutedText,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        DropdownMenu(expanded = showFromMenu, onDismissRequest = { showFromMenu = false }) {
                            characters.forEach { ch ->
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(ch.displayAccentColor())
                                            )
                                            Text(ch.name)
                                        }
                                    },
                                    onClick = {
                                        fromId = ch.id
                                        showFromMenu = false
                                    }
                                )
                            }
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = ext.softSurface,
                        border = BorderStroke(1.dp, relationType.lineColor().copy(alpha = 0.65f)),
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable {
                                val oldFrom = fromId
                                fromId = toId
                                toId = oldFrom
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = "Inverter direção",
                                tint = relationType.lineColor(),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        val toColor = toChar.displayAccentColor()
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ext.softSurface.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, toColor.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showToMenu = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(toColor)
                                        )
                                        Text(
                                            text = toChar.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = toChar.displayRoleLabel(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = toColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = ext.mutedText,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        DropdownMenu(expanded = showToMenu, onDismissRequest = { showToMenu = false }) {
                            characters.forEach { ch ->
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(ch.displayAccentColor())
                                            )
                                            Text(ch.name)
                                        }
                                    },
                                    onClick = {
                                        toId = ch.id
                                        showToMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Relação") },
                    placeholder = { Text("Ex.: irmão de, mentor, rival, casado com") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Tipo / cor da linha", style = MaterialTheme.typography.labelMedium, color = ext.mutedText)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RelationType.entries.forEach { type ->
                            val selected = relationType == type
                            val color = type.lineColor()
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selected) color.copy(alpha = 0.22f) else ext.softSurface,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) color else ext.cardBorder
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { relationType = type }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                    )
                                    Text(
                                        text = type.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.softSurface.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Relação direcionada (A → B)", style = MaterialTheme.typography.labelLarge)
                            Text("Ex.: mentor de, traiu, pai de", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                        }
                        Switch(checked = isDirected, onCheckedChange = { isDirected = it })
                    }
                }

                if (onDelete != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onDelete)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Remover esta relação",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ext.softSurface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onDismiss)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                "Cancelar",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    val safeFromId = fromChar?.id
                    val safeToId = toChar?.id
                    Button(
                        enabled = safeFromId != null && safeToId != null && safeFromId != safeToId,
                        onClick = {
                            if (safeFromId != null && safeToId != null && safeFromId != safeToId) {
                                onSave(safeFromId, safeToId, label.trim(), relationType, isDirected)
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Text("Salvar", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportCharactersDialog(
    books: List<BookEntity>,
    charCountsByBook: Map<Long, Int>,
    onDismiss: () -> Unit,
    onImportJsonFile: () -> Unit,
    onSelectSourceBook: (BookEntity) -> Unit
) {
    val ext = EstanteThemeColors.extended
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = ext.cardBackground,
            border = BorderStroke(1.dp, ext.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Importar mapa",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Importe de um arquivo JSON ou de outro livro sem duplicar personagens",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.mutedText
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = ext.mutedText, modifier = Modifier.size(18.dp))
                    }
                }

                Button(
                    onClick = onImportJsonFile,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Escolher arquivo JSON", fontWeight = FontWeight.Bold)
                }

                if (books.isNotEmpty()) {
                    HorizontalDivider(color = ext.cardBorder)
                    Text(
                        text = "Ou copiar de outro livro da estante",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.mutedText
                    )
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(books, key = { it.id }) { sourceBook ->
                            val count = charCountsByBook[sourceBook.id] ?: 0
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ext.softSurface,
                                border = BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectSourceBook(sourceBook) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = sourceBook.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = sourceBook.authors,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.mutedText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "$count ${if (count == 1) "personagem" else "personagens"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Fechar")
                }
            }
        }
    }
}
