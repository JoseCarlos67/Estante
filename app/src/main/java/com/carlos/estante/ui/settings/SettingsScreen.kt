package com.carlos.estante.ui.settings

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carlos.estante.data.backup.GoogleDriveBackupClient
import com.carlos.estante.data.local.AppColorPalette
import com.carlos.estante.data.local.AppThemeMode
import com.carlos.estante.data.remote.BookLookupService
import com.carlos.estante.data.repository.BookRepository
import com.carlos.estante.ui.components.EditorialCard
import com.carlos.estante.ui.components.formatEpochMillis
import com.carlos.estante.ui.theme.EstanteThemeColors
import com.carlos.estante.ui.theme.previewColors
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private enum class PendingDriveAction { UPLOAD, RESTORE, ENABLE_AUTO }

@Composable
fun SettingsScreen(
    repository: BookRepository,
    lookupService: BookLookupService,
    driveBackupClient: GoogleDriveBackupClient,
    themeMode: AppThemeMode,
    colorPalette: AppColorPalette,
    onSelectTheme: (AppThemeMode) -> Unit,
    onSelectPalette: (AppColorPalette) -> Unit,
    onNavigateBack: () -> Unit
) {
    val lastDriveBackupAt by repository.lastDriveBackupAt.collectAsStateWithLifecycle(initialValue = null)
    val autoDriveBackupEnabled by repository.autoDriveBackupEnabled.collectAsStateWithLifecycle(initialValue = false)
    val driveAccountEmail by repository.driveAccountEmail.collectAsStateWithLifecycle(initialValue = null)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val ext = EstanteThemeColors.extended

    var showRestoreDriveConfirm by remember { mutableStateOf(false) }
    var isDriveBusy by remember { mutableStateOf(false) }
    var pendingDriveAction by rememberSaveable { mutableStateOf<PendingDriveAction?>(null) }
    var csvImportProgress by remember { mutableStateOf<String?>(null) }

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
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Voltar",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Configurações",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Aparência, backups e importação de dados",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText
                        )
                    }
                }
            }

            // Section: Aparência
            item {
                Text(
                    text = "Aparência",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Theme Mode selector (Claro / Escuro / Sistema) + Color Palette
            item {
                val isCurrentlyDark = when (themeMode) {
                    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                    AppThemeMode.LIGHT -> false
                    AppThemeMode.DARK -> true
                }
                EditorialCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Modo de tema",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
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
                                    listOf(
                                        AppThemeMode.LIGHT to "Claro",
                                        AppThemeMode.DARK to "Escuro",
                                        AppThemeMode.SYSTEM to "Sistema"
                                    ).forEach { (mode, label) ->
                                        val selected = themeMode == mode
                                        Surface(
                                            shape = RoundedCornerShape(9.dp),
                                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(34.dp)
                                                .clip(RoundedCornerShape(9.dp))
                                                .clickable { onSelectTheme(mode) }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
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
                        }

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
                                    imageVector = Icons.Rounded.Palette,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Paleta de cores",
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
            }

            // Section: Backup e Dados
            item {
                Text(
                    text = "Backup e dados",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Google Drive Cloud Backup Card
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
                                    imageVector = Icons.Rounded.Cloud,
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
                                    if (!driveAccountEmail.isNullOrBlank()) {
                                        Text(
                                            text = driveAccountEmail!!,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.tealAccent,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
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
                            SettingsActionPill(
                                label = "Salvar agora",
                                enabled = !isDriveBusy,
                                onClick = { startDriveAction(PendingDriveAction.UPLOAD) }
                            )
                            SettingsActionPill(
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

            // Importar / Exportar CSV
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TableChart,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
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
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SettingsActionPill(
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
                                SettingsActionPill(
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

            // Backup JSON
            item {
                EditorialCard(modifier = Modifier.fillMaxWidth()) {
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
                            Icon(
                                imageVector = Icons.Rounded.DataObject,
                                contentDescription = null,
                                tint = ext.tealAccent,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Backup JSON",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Cópia completa do acervo, notas e mapas",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.mutedText
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SettingsActionPill(
                                label = "Importar",
                                onClick = {
                                    importLauncher.launch(arrayOf("application/json", "text/plain"))
                                }
                            )
                            SettingsActionPill(
                                label = "Exportar",
                                onClick = {
                                    exportLauncher.launch("estante-backup-${LocalDate.now()}.json")
                                }
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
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
}

@Composable
private fun SettingsActionPill(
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
