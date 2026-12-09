package com.carlos.estante.ui.stats

import android.accounts.Account
import android.app.Activity
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carlos.estante.data.backup.GoogleDriveBackupClient
import com.carlos.estante.data.local.AppColorPalette
import com.carlos.estante.data.local.AppThemeMode
import com.carlos.estante.data.local.UserPreferencesRepository
import com.carlos.estante.data.local.model.BookFormat
import com.carlos.estante.data.local.model.ReadingStatus
import com.carlos.estante.data.remote.BookLookupService
import com.carlos.estante.data.repository.BookRepository
import com.carlos.estante.domain.StatsCalculator
import com.carlos.estante.ui.components.EditorialCard
import com.carlos.estante.ui.components.formatDurationMinutes
import com.carlos.estante.ui.components.formatEpochMillis
import com.carlos.estante.ui.components.formatEpochMillisDateOnly
import com.carlos.estante.ui.components.icon
import com.carlos.estante.ui.share.WrappedImageRenderer
import com.carlos.estante.ui.theme.EstanteThemeColors
import com.carlos.estante.ui.theme.previewColors
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private val MONTH_LABELS = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")

private enum class PendingDriveAction { UPLOAD, RESTORE, ENABLE_AUTO }

@Composable
fun StatsScreen(
    repository: BookRepository,
    lookupService: BookLookupService,
    driveBackupClient: GoogleDriveBackupClient,
    themeMode: AppThemeMode,
    colorPalette: AppColorPalette,
    onSelectTheme: (AppThemeMode) -> Unit,
    onSelectPalette: (AppColorPalette) -> Unit,
    onBookClick: (Long) -> Unit
) {
    val books by repository.observeAllBooks().collectAsStateWithLifecycle(initialValue = emptyList())
    val recentHistory by repository.observeRecentHistory().collectAsStateWithLifecycle(initialValue = emptyList())
    val annualGoal by repository.annualReadingGoal.collectAsStateWithLifecycle(
        initialValue = UserPreferencesRepository.DEFAULT_ANNUAL_GOAL
    )
    val lastDriveBackupAt by repository.lastDriveBackupAt.collectAsStateWithLifecycle(initialValue = null)
    val autoDriveBackupEnabled by repository.autoDriveBackupEnabled.collectAsStateWithLifecycle(initialValue = false)
    val driveAccountEmail by repository.driveAccountEmail.collectAsStateWithLifecycle(initialValue = null)
    val currentYear = remember { LocalDate.now().year }
    val stats = remember(books, recentHistory, currentYear) {
        StatsCalculator.calculate(books, currentYear, recentHistory)
    }
    val booksById = remember(books) { books.associateBy { it.id } }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showGoalDialog by remember { mutableStateOf(false) }
    var showRestoreDriveConfirm by remember { mutableStateOf(false) }
    var isDriveBusy by remember { mutableStateOf(false) }
    var isSharingWrapped by remember { mutableStateOf(false) }
    var pendingDriveAction by rememberSaveable { mutableStateOf<PendingDriveAction?>(null) }
    var csvImportProgress by remember { mutableStateOf<String?>(null) }
    val ext = EstanteThemeColors.extended

    fun executeDriveAction(action: PendingDriveAction, accessToken: String, knownEmail: String? = null) {
        scope.launch {
            isDriveBusy = true
            val resolvedEmail = knownEmail?.takeIf { it.isNotBlank() }
                ?: driveAccountEmail?.takeIf { it.isNotBlank() }
                ?: driveBackupClient.fetchAccountEmail(accessToken)
            if (!resolvedEmail.isNullOrBlank() && resolvedEmail != driveAccountEmail) {
                repository.setDriveAccountEmail(resolvedEmail)
            }
            when (action) {
                PendingDriveAction.UPLOAD -> {
                    val remoteCheck = driveBackupClient.downloadBackupIfExists(accessToken)
                    remoteCheck.onFailure { err ->
                        snackbarHostState.showSnackbar("Erro ao consultar o Google Drive: ${err.message}")
                    }.onSuccess { remote ->
                        val prepared = repository.mergeWithRemoteAndPrepareUpload(remote.content)
                        prepared.onSuccess { (mergedJson, totalBooks) ->
                            driveBackupClient.uploadBackup(accessToken, mergedJson, knownFileId = remote.fileId)
                                .onSuccess {
                                    repository.setLastDriveBackupAt(System.currentTimeMillis())
                                    val msg = if (remote.content != null) {
                                        "Mesclado com o Drive e salvo ($totalBooks livros)!"
                                    } else {
                                        "Backup salvo no Google Drive ($totalBooks livros)!"
                                    }
                                    snackbarHostState.showSnackbar(msg)
                                }
                                .onFailure { err ->
                                    snackbarHostState.showSnackbar("Erro no Google Drive: ${err.message}")
                                }
                        }.onFailure { err ->
                            snackbarHostState.showSnackbar("Erro ao preparar backup: ${err.message}")
                        }
                    }
                }
                PendingDriveAction.ENABLE_AUTO -> {
                    repository.setAutoDriveBackupEnabled(true)
                    val remoteCheck = driveBackupClient.downloadBackupIfExists(accessToken)
                    remoteCheck.onFailure { err ->
                        snackbarHostState.showSnackbar("Automático ativado, mas o envio inicial falhou: ${err.message}")
                    }.onSuccess { remote ->
                        val prepared = repository.mergeWithRemoteAndPrepareUpload(remote.content)
                        prepared.onSuccess { (mergedJson, totalBooks) ->
                            driveBackupClient.uploadBackup(accessToken, mergedJson, knownFileId = remote.fileId)
                                .onSuccess {
                                    repository.setLastDriveBackupAt(System.currentTimeMillis())
                                    snackbarHostState.showSnackbar("Backup automático ativado e mesclado ($totalBooks livros)!")
                                }
                                .onFailure { err ->
                                    snackbarHostState.showSnackbar("Automático ativado, mas o envio inicial falhou: ${err.message}")
                                }
                        }.onFailure { err ->
                            snackbarHostState.showSnackbar("Automático ativado, mas erro ao mesclar: ${err.message}")
                        }
                    }
                }
                PendingDriveAction.RESTORE -> {
                    driveBackupClient.downloadBackup(accessToken)
                        .onSuccess { rawJson ->
                            repository.importBackupJson(rawJson)
                                .onSuccess { count ->
                                    snackbarHostState.showSnackbar("Restaurado do Google Drive: $count livros.")
                                }
                                .onFailure { err ->
                                    snackbarHostState.showSnackbar("Arquivo inválido: ${err.message}")
                                }
                        }
                        .onFailure { err ->
                            snackbarHostState.showSnackbar("Erro ao restaurar: ${err.message}")
                        }
                }
            }
            isDriveBusy = false
            pendingDriveAction = null
        }
    }

    val driveAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        val action = pendingDriveAction ?: PendingDriveAction.UPLOAD
        Log.d(
            "EstanteDrive",
            "Auth result: resultCode=${activityResult.resultCode}, hasData=${activityResult.data != null}, action=$action"
        )
        if (activityResult.data != null) {
            runCatching {
                Identity.getAuthorizationClient(context)
                    .getAuthorizationResultFromIntent(activityResult.data)
            }.onSuccess { authResult ->
                val token = authResult.accessToken
                val email = authResult.toGoogleSignInAccount()?.email
                Log.d("EstanteDrive", "Auth success: hasToken=${!token.isNullOrBlank()}, email=$email")
                if (!token.isNullOrBlank()) {
                    executeDriveAction(action, token, email)
                } else {
                    pendingDriveAction = null
                    scope.launch {
                        snackbarHostState.showSnackbar("Google não retornou o token de acesso (tente novamente).")
                    }
                }
            }.onFailure { err ->
                Log.e("EstanteDrive", "getAuthorizationResultFromIntent failed", err)
                pendingDriveAction = null
                scope.launch {
                    snackbarHostState.showSnackbar("Falha na autorização Google: ${err.message}")
                }
            }
        } else {
            pendingDriveAction = null
            scope.launch {
                val msg = if (activityResult.resultCode == Activity.RESULT_CANCELED) {
                    "Autorização cancelada ou bloqueada pelo Google (verifique SHA-1 / OAuth no Google Cloud)."
                } else {
                    "Retorno inesperado do Google (código ${activityResult.resultCode})."
                }
                snackbarHostState.showSnackbar(msg)
            }
        }
    }

    fun startDriveAction(action: PendingDriveAction, forceAccountPicker: Boolean = false) {
        if (isDriveBusy) return
        pendingDriveAction = action
        val builder = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(GoogleDriveBackupClient.DRIVE_APPDATA_SCOPE)))
        val emailToUse = if (forceAccountPicker) null else driveAccountEmail
        if (!emailToUse.isNullOrBlank()) {
            builder.setAccount(Account(emailToUse, "com.google"))
        }

        Identity.getAuthorizationClient(context)
            .authorize(builder.build())
            .addOnSuccessListener { result ->
                if (result.hasResolution()) {
                    val intentSender = result.pendingIntent?.intentSender
                    if (intentSender != null) {
                        driveAuthLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
                    } else {
                        pendingDriveAction = null
                    }
                } else {
                    val token = result.accessToken
                    val email = result.toGoogleSignInAccount()?.email
                    if (!token.isNullOrBlank()) {
                        executeDriveAction(action, token, email)
                    } else {
                        pendingDriveAction = null
                    }
                }
            }
            .addOnFailureListener { err ->
                pendingDriveAction = null
                scope.launch {
                    snackbarHostState.showSnackbar(
                        "Erro ao conectar ao Google Drive. Verifique a credencial OAuth Android no Google Cloud (${err.message})."
                    )
                }
            }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = repository.exportBackupJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("Não foi possível abrir o arquivo para gravação")
                    }
                }.onSuccess {
                    snackbarHostState.showSnackbar("Backup exportado com sucesso!")
                }.onFailure { err ->
                    snackbarHostState.showSnackbar("Erro ao exportar: ${err.message}")
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val rawJson = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: error("Não foi possível ler o arquivo")
                    }
                    repository.importBackupJson(rawJson).getOrThrow()
                }.onSuccess { count ->
                    snackbarHostState.showSnackbar("Backup restaurado: $count livros importados.")
                }.onFailure { err ->
                    snackbarHostState.showSnackbar("Erro ao importar backup: ${err.message}")
                }
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val csv = repository.exportCsv()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(csv.toByteArray(Charsets.UTF_8))
                        } ?: error("Não foi possível gravar o arquivo CSV")
                    }
                }.onSuccess {
                    snackbarHostState.showSnackbar("Estante exportada em CSV com sucesso!")
                }.onFailure { err ->
                    snackbarHostState.showSnackbar("Erro ao exportar CSV: ${err.message}")
                }
            }
        }
    }

    val importCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                csvImportProgress = "Lendo arquivo CSV..."
                val importResult = runCatching {
                    val rawCsv = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                            ?: error("Não foi possível ler o arquivo CSV")
                    }
                    repository.importFromCsv(rawCsv).getOrThrow()
                }

                importResult.onSuccess { summary ->
                    val parts = buildList {
                        if (summary.addedCount > 0) add("${summary.addedCount} novos")
                        if (summary.updatedCount > 0) add("${summary.updatedCount} atualizados")
                        if (summary.skippedCount > 0) add("${summary.skippedCount} já existentes")
                    }.joinToString(", ")

                    if (summary.importedBookIds.isNotEmpty()) {
                        csvImportProgress = "Buscando capas e páginas (0/${summary.importedBookIds.size})..."
                        runCatching {
                            repository.enrichImportedBooks(
                                bookIds = summary.importedBookIds,
                                lookupService = lookupService
                            ) { done, total ->
                                csvImportProgress = "Buscando capas e páginas ($done/$total)..."
                            }
                        }
                    }
                    csvImportProgress = null
                    snackbarHostState.showSnackbar("Skoob/CSV importado: ${parts.ifBlank { "nenhuma alteração" }}.")
                }.onFailure { err ->
                    csvImportProgress = null
                    snackbarHostState.showSnackbar("Erro ao importar CSV: ${err.message}")
                }
            }
        }
    }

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
                            text = "Sua jornada literária e configurações",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = ext.cardBackground,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .size(40.dp)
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
                                imageVector = if (isCurrentlyDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                contentDescription = "Alternar tema",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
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
                                        imageVector = Icons.Filled.Edit,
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
                                        WrappedImageRenderer.renderAndShare(context, stats, primaryArgb)
                                            .onFailure { err ->
                                                snackbarHostState.showSnackbar("Erro ao gerar retrospectiva: ${err.message}")
                                            }
                                        isSharingWrapped = false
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
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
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

            // Aparência e Temas — Stitch compact 4-dot card
            item {
                val isCurrentlyDark = when (themeMode) {
                    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                    AppThemeMode.LIGHT -> false
                    AppThemeMode.DARK -> true
                }
                EditorialCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Aparência e Temas",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Índigo, Esmeralda, Ametista, Âmbar",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppColorPalette.entries.forEach { palette ->
                                val selected = colorPalette == palette
                                val swatch = palette.previewColors(isCurrentlyDark).primary
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .then(
                                            if (selected) {
                                                Modifier.border(2.5.dp, Color.White, CircleShape)
                                            } else {
                                                Modifier.border(1.dp, ext.cardBorder, CircleShape)
                                            }
                                        )
                                        .clickable { onSelectPalette(palette) }
                                )
                            }
                        }
                    }
                }
            }

            // Google Drive Cloud Backup Card — Stitch compact card
            item {
                EditorialCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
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
                                    imageVector = Icons.Filled.Cloud,
                                    contentDescription = null,
                                    tint = ext.tealAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Backup no Google Drive",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    val statusSubtitle = buildString {
                                        append(if (autoDriveBackupEnabled) "Automático" else "Manual")
                                        if (lastDriveBackupAt != null) {
                                            append(" · ${formatEpochMillis(lastDriveBackupAt!!)}")
                                        }
                                    }
                                    Text(
                                        text = statusSubtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.mutedText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            if (isDriveBusy) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            } else {
                                Switch(
                                    checked = autoDriveBackupEnabled,
                                    onCheckedChange = { enable ->
                                        if (enable) {
                                            startDriveAction(PendingDriveAction.ENABLE_AUTO)
                                        } else {
                                            scope.launch {
                                                repository.setAutoDriveBackupEnabled(false)
                                                snackbarHostState.showSnackbar("Backup automático desativado")
                                            }
                                        }
                                    }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CompactActionPill(
                                label = "Salvar agora",
                                enabled = !isDriveBusy,
                                onClick = { startDriveAction(PendingDriveAction.UPLOAD) }
                            )
                            CompactActionPill(
                                label = "Restaurar",
                                enabled = !isDriveBusy,
                                onClick = { showRestoreDriveConfirm = true }
                            )
                            if (!driveAccountEmail.isNullOrBlank()) {
                                Spacer(modifier = Modifier.weight(1f))
                                Text(
                                    text = "Trocar conta",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clickable {
                                        scope.launch {
                                            repository.setDriveAccountEmail(null)
                                            startDriveAction(PendingDriveAction.UPLOAD, forceAccountPicker = true)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Importar / Exportar CSV — Stitch compact row card
            item {
                EditorialCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Importar / Exportar CSV",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Skoob e Goodreads",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.mutedText
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CompactActionPill(
                                    label = "Importar",
                                    enabled = csvImportProgress == null,
                                    onClick = {
                                        importCsvLauncher.launch(
                                            arrayOf(
                                                "text/csv",
                                                "text/comma-separated-values",
                                                "application/csv",
                                                "text/plain",
                                                "*/*"
                                            )
                                        )
                                    }
                                )
                                CompactActionPill(
                                    label = "Exportar",
                                    enabled = csvImportProgress == null,
                                    onClick = {
                                        exportCsvLauncher.launch("estante-${LocalDate.now()}.csv")
                                    }
                                )
                            }
                        }
                        if (csvImportProgress != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = csvImportProgress.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            // Backup JSON — Stitch compact row card
            item {
                EditorialCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Backup JSON",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Cópia completa do acervo e notas",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.mutedText
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CompactActionPill(
                                label = "Importar",
                                onClick = {
                                    importLauncher.launch(arrayOf("application/json", "text/plain"))
                                }
                            )
                            CompactActionPill(
                                label = "Exportar",
                                onClick = {
                                    exportLauncher.launch("estante-backup-${LocalDate.now()}.json")
                                }
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showRestoreDriveConfirm) {
        AlertDialog(
            onDismissRequest = { showRestoreDriveConfirm = false },
            title = { Text("Restaurar do Google Drive?") },
            text = {
                Text("Isso substituirá os livros e notas atuais pelos dados do último backup salvo na sua conta do Google Drive.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRestoreDriveConfirm = false
                        startDriveAction(PendingDriveAction.RESTORE)
                    }
                ) {
                    Text("Restaurar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreDriveConfirm = false }) {
                    Text("Cancelar")
                }
            }
        )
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

@Composable
private fun CompactActionPill(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val ext = EstanteThemeColors.extended
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ext.softSurface,
        border = BorderStroke(1.dp, ext.cardBorder),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else ext.mutedText,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}
