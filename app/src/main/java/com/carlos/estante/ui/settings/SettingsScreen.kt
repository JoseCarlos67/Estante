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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
    iconStyle: com.carlos.estante.data.local.AppIconStyle,
    onSelectTheme: (AppThemeMode) -> Unit,
    onSelectPalette: (AppColorPalette) -> Unit,
    onSelectIconStyle: (com.carlos.estante.data.local.AppIconStyle) -> Unit,
    onNavigateBack: () -> Unit
) {
    val lastDriveBackupAt by repository.lastDriveBackupAt.collectAsStateWithLifecycle(initialValue = null)
    val autoDriveBackupEnabled by repository.autoDriveBackupEnabled.collectAsStateWithLifecycle(initialValue = false)
    val driveAccountEmail by repository.driveAccountEmail.collectAsStateWithLifecycle(initialValue = null)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appScope = remember(context) {
        (context.applicationContext as? com.carlos.estante.EstanteApplication)?.applicationScope ?: scope
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val ext = EstanteThemeColors.extended

    var showRestoreDriveConfirm by remember { mutableStateOf(false) }
    var isDriveBusy by remember { mutableStateOf(false) }
    var pendingDriveAction by rememberSaveable { mutableStateOf<PendingDriveAction?>(null) }
    var csvImportProgress by remember { mutableStateOf<String?>(null) }

    fun readUriTextSafely(uri: android.net.Uri, maxBytes: Long = 20L * 1024L * 1024L): String {
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
            if (afd.length > maxBytes) {
                error("Arquivo muito grande (máximo de 20 MB).")
            }
        }
        val stream = context.contentResolver.openInputStream(uri)
            ?: error("Não foi possível ler o arquivo")
        return stream.use { input ->
            val buffer = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            var total = 0L
            while (true) {
                val read = input.read(chunk)
                if (read <= 0) break
                total += read
                if (total > maxBytes) {
                    error("Arquivo muito grande (máximo de 20 MB).")
                }
                buffer.write(chunk, 0, read)
            }
            buffer.toString(Charsets.UTF_8.name())
        }
    }

    fun executeDriveAction(action: PendingDriveAction, accessToken: String, knownEmail: String? = null) {
        appScope.launch {
            withContext(kotlinx.coroutines.Dispatchers.Main) { isDriveBusy = true }
            val resultMessage: String = try {
                val resolvedEmail = knownEmail?.takeIf { it.isNotBlank() }
                    ?: driveAccountEmail?.takeIf { it.isNotBlank() }
                    ?: driveBackupClient.fetchAccountEmail(accessToken)
                if (!resolvedEmail.isNullOrBlank() && resolvedEmail != driveAccountEmail) {
                    repository.setDriveAccountEmail(resolvedEmail)
                }
                when (action) {
                    PendingDriveAction.UPLOAD -> {
                        val remoteCheck = driveBackupClient.downloadBackupIfExists(accessToken)
                        remoteCheck.fold(
                            onFailure = { err -> "Erro ao consultar o Google Drive: ${err.message}" },
                            onSuccess = { remote ->
                                repository.mergeWithRemoteAndPrepareUpload(remote.content).fold(
                                    onFailure = { err -> "Erro ao preparar backup: ${err.message}" },
                                    onSuccess = { (mergedJson, totalBooks) ->
                                        driveBackupClient.uploadBackup(accessToken, mergedJson, knownFileId = remote.fileId).fold(
                                            onFailure = { err -> "Erro no Google Drive: ${err.message}" },
                                            onSuccess = {
                                                repository.setLastDriveBackupAt(System.currentTimeMillis())
                                                if (remote.content != null) {
                                                    "Mesclado com o Drive e salvo ($totalBooks livros)!"
                                                } else {
                                                    "Backup salvo no Google Drive ($totalBooks livros)!"
                                                }
                                            }
                                        )
                                    }
                                )
                            }
                        )
                    }
                    PendingDriveAction.ENABLE_AUTO -> {
                        repository.setAutoDriveBackupEnabled(true)
                        val remoteCheck = driveBackupClient.downloadBackupIfExists(accessToken)
                        remoteCheck.fold(
                            onFailure = { err -> "Automático ativado, mas o envio inicial falhou: ${err.message}" },
                            onSuccess = { remote ->
                                repository.mergeWithRemoteAndPrepareUpload(remote.content).fold(
                                    onFailure = { err -> "Automático ativado, mas erro ao mesclar: ${err.message}" },
                                    onSuccess = { (mergedJson, totalBooks) ->
                                        driveBackupClient.uploadBackup(accessToken, mergedJson, knownFileId = remote.fileId).fold(
                                            onFailure = { err -> "Automático ativado, mas o envio inicial falhou: ${err.message}" },
                                            onSuccess = {
                                                repository.setLastDriveBackupAt(System.currentTimeMillis())
                                                "Backup automático ativado e mesclado ($totalBooks livros)!"
                                            }
                                        )
                                    }
                                )
                            }
                        )
                    }
                    PendingDriveAction.RESTORE -> {
                        driveBackupClient.downloadBackup(accessToken).fold(
                            onFailure = { err -> "Erro ao restaurar: ${err.message}" },
                            onSuccess = { rawJson ->
                                repository.importBackupJson(rawJson).fold(
                                    onFailure = { err -> "Arquivo inválido: ${err.message}" },
                                    onSuccess = { count -> "Restaurado do Google Drive: $count livros." }
                                )
                            }
                        )
                    }
                }
            } finally {
                withContext(kotlinx.coroutines.Dispatchers.Main) {
                    isDriveBusy = false
                    pendingDriveAction = null
                }
            }
            scope.launch {
                snackbarHostState.showSnackbar(resultMessage)
            }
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
                    isDriveBusy = false
                    pendingDriveAction = null
                    scope.launch {
                        snackbarHostState.showSnackbar("Google não retornou o token de acesso (tente novamente).")
                    }
                }
            }.onFailure { err ->
                Log.e("EstanteDrive", "getAuthorizationResultFromIntent failed", err)
                isDriveBusy = false
                pendingDriveAction = null
                scope.launch {
                    snackbarHostState.showSnackbar("Falha na autorização Google: ${err.message}")
                }
            }
        } else {
            isDriveBusy = false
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
        if (isDriveBusy || csvImportProgress != null) return
        isDriveBusy = true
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
                        val launched = runCatching {
                            driveAuthLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
                        }.isSuccess
                        if (!launched) {
                            isDriveBusy = false
                            pendingDriveAction = null
                        }
                    } else {
                        isDriveBusy = false
                        pendingDriveAction = null
                    }
                } else {
                    val token = result.accessToken
                    val email = result.toGoogleSignInAccount()?.email
                    if (!token.isNullOrBlank()) {
                        executeDriveAction(action, token, email)
                    } else {
                        isDriveBusy = false
                        pendingDriveAction = null
                    }
                }
            }
            .addOnFailureListener { err ->
                isDriveBusy = false
                pendingDriveAction = null
                scope.launch {
                    snackbarHostState.showSnackbar(
                        "Erro ao conectar ao Google Drive. Verifique a credencial OAuth Android no Google Cloud (${err.message})."
                    )
                }
            }
            .addOnCanceledListener {
                isDriveBusy = false
                pendingDriveAction = null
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
            appScope.launch {
                val msg = runCatching {
                    val rawJson = withContext(Dispatchers.IO) { readUriTextSafely(uri) }
                    repository.importBackupJson(rawJson).getOrThrow()
                }.fold(
                    onSuccess = { count -> "Backup restaurado: $count livros importados." },
                    onFailure = { err -> "Erro ao importar backup: ${err.message}" }
                )
                scope.launch { snackbarHostState.showSnackbar(msg) }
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
            appScope.launch {
                withContext(kotlinx.coroutines.Dispatchers.Main) {
                    csvImportProgress = "Lendo arquivo CSV..."
                }
                val importResult = runCatching {
                    val rawCsv = withContext(Dispatchers.IO) { readUriTextSafely(uri) }
                    repository.importFromCsv(rawCsv).getOrThrow()
                }

                val msg = importResult.fold(
                    onSuccess = { summary ->
                        val parts = buildList {
                            if (summary.addedCount > 0) add("${summary.addedCount} novos")
                            if (summary.updatedCount > 0) add("${summary.updatedCount} atualizados")
                            if (summary.skippedCount > 0) add("${summary.skippedCount} já existentes")
                        }.joinToString(", ")

                        if (summary.importedBookIds.isNotEmpty()) {
                            withContext(kotlinx.coroutines.Dispatchers.Main) {
                                csvImportProgress = "Buscando capas e páginas (0/${summary.importedBookIds.size})..."
                            }
                            runCatching {
                                repository.enrichImportedBooks(
                                    bookIds = summary.importedBookIds,
                                    lookupService = lookupService
                                ) { done, total ->
                                    appScope.launch(kotlinx.coroutines.Dispatchers.Main) {
                                        csvImportProgress = "Buscando capas e páginas ($done/$total)..."
                                    }
                                }
                            }
                        }
                        "Skoob/CSV importado: ${parts.ifBlank { "nenhuma alteração" }}."
                    },
                    onFailure = { err ->
                        "Erro ao importar CSV: ${err.message}"
                    }
                )
                withContext(kotlinx.coroutines.Dispatchers.Main) {
                    csvImportProgress = null
                }
                scope.launch { snackbarHostState.showSnackbar(msg) }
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
            // Header (Stitch style: circular 36dp Back button + 1dp bottom divider)
            item {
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
                            text = "Configurações",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = ext.cardBorder, thickness = 1.dp)
                }
            }

            // Aparência e Temas Card (Stitch style: 3-way segmented + 4-column swatch tiles)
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Aparência e Temas",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // 3-column segmented control: Claro | Escuro | Sistema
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

                        // Paleta de destaque + 4-column swatch tiles
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Paleta de destaque",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.mutedText
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Papel & Kindle",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val paletteTiles = listOf(
                                    Triple(AppColorPalette.INDIGO_INK, "Terracota", Icons.Rounded.Palette),
                                    Triple(AppColorPalette.EMERALD_OBSIDIAN, "Esmeralda", Icons.Rounded.Eco),
                                    Triple(AppColorPalette.AMETHYST_SLATE, "Ametista", Icons.Rounded.Diamond),
                                    Triple(AppColorPalette.CARBON_AMBER, "E-Ink", Icons.Rounded.Contrast)
                                )
                                paletteTiles.forEach { (palette, shortName, icon) ->
                                    val selected = colorPalette == palette
                                    val swatch = palette.previewColors(isCurrentlyDark).primary
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else ext.softSurface.copy(alpha = 0.5f),
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else ext.cardBorder
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onSelectPalette(palette) }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .background(swatch),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = if (selected) Icons.Rounded.Check else icon,
                                                    contentDescription = shortName,
                                                    tint = if (palette == AppColorPalette.CARBON_AMBER && isCurrentlyDark) Color(0xFF111111) else Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Text(
                                                text = shortName,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else ext.mutedText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(
                                color = ext.cardBorder,
                                thickness = 1.dp,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Ícone do aplicativo",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.mutedText
                                )
                                Text(
                                    text = "Acompanha o tema",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                com.carlos.estante.data.local.AppIconStyle.entries.forEach { style ->
                                    val selected = iconStyle == style
                                    val iconRes = com.carlos.estante.ui.theme.AppIconManager.previewDrawableRes(
                                        style = style,
                                        palette = colorPalette
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else ext.softSurface.copy(alpha = 0.5f),
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else ext.cardBorder
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onSelectIconStyle(style) }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            androidx.compose.foundation.Image(
                                                painter = androidx.compose.ui.res.painterResource(id = iconRes),
                                                contentDescription = style.label,
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .border(
                                                        width = 1.dp,
                                                        color = ext.cardBorder,
                                                        shape = RoundedCornerShape(12.dp)
                                                    )
                                            )
                                            Text(
                                                text = style.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else ext.mutedText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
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

            // Google Drive Cloud Backup Card (Stitch layout: inner account box + 2-column 50/50 buttons)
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Backup no Google Drive",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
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

                        // Inner account & status box
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ext.softSurface.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, ext.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = driveAccountEmail?.takeIf { it.isNotBlank() } ?: "Conta não conectada",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val statusSubtitle = buildString {
                                        append(if (autoDriveBackupEnabled) "Automático" else "Manual")
                                        if (lastDriveBackupAt != null) {
                                            append(" · Último backup: ${formatEpochMillis(lastDriveBackupAt!!)}")
                                        }
                                    }
                                    Text(
                                        text = statusSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.mutedText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (!driveAccountEmail.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Trocar conta",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isDriveBusy) ext.mutedText else MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.clickable(enabled = !isDriveBusy && csvImportProgress == null) {
                                            scope.launch {
                                                repository.setDriveAccountEmail(null)
                                                startDriveAction(PendingDriveAction.UPLOAD, forceAccountPicker = true)
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SettingsActionPill(
                                label = "Salvar agora",
                                icon = Icons.Rounded.Backup,
                                isPrimary = true,
                                enabled = !isDriveBusy,
                                modifier = Modifier.weight(1f),
                                onClick = { startDriveAction(PendingDriveAction.UPLOAD) }
                            )
                            SettingsActionPill(
                                label = "Restaurar",
                                icon = Icons.Rounded.Restore,
                                enabled = !isDriveBusy,
                                modifier = Modifier.weight(1f),
                                onClick = { showRestoreDriveConfirm = true }
                            )
                        }
                    }
                }
            }

            // Importar / Exportar CSV (Stitch layout: title + description on top, 2-column 50/50 buttons below)
            item {
                EditorialCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "Importar / Exportar CSV",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Compatível com planilhas do Skoob e Goodreads.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.mutedText
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SettingsActionPill(
                                label = "Importar",
                                icon = Icons.Rounded.UploadFile,
                                enabled = csvImportProgress == null,
                                modifier = Modifier.weight(1f),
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
                                icon = Icons.Rounded.Download,
                                enabled = csvImportProgress == null,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    exportCsvLauncher.launch("estante-${LocalDate.now()}.csv")
                                }
                            )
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

            // Backup JSON (Stitch layout: title + description on top, 2-column 50/50 buttons below)
            item {
                EditorialCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "Backup JSON",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Arquivo completo do acervo, notas e mapa de personagens.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.mutedText
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SettingsActionPill(
                                label = "Importar",
                                icon = Icons.Rounded.FileOpen,
                                enabled = !isDriveBusy && csvImportProgress == null,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    importLauncher.launch(
                                        arrayOf("application/json", "application/octet-stream", "text/plain")
                                    )
                                }
                            )
                            SettingsActionPill(
                                label = "Exportar",
                                icon = Icons.Rounded.SaveAlt,
                                enabled = !isDriveBusy && csvImportProgress == null,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    exportLauncher.launch("estante-backup-${LocalDate.now()}.json")
                                }
                            )
                        }
                    }
                }
            }

            // Sobre & Atualizações (Stitch layout)
            item {
                var isCheckingUpdate by remember { mutableStateOf(false) }
                var updateStatusText by remember { mutableStateOf<String?>(null) }
                var latestReleaseUrl by remember { mutableStateOf<String?>(null) }

                EditorialCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Sobre o Estante",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = updateStatusText ?: "Estante v${com.carlos.estante.BuildConfig.VERSION_NAME} · Open source (MIT)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.mutedText
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            if (latestReleaseUrl != null) {
                                SettingsActionPill(
                                    label = "Baixar",
                                    isPrimary = true,
                                    onClick = {
                                        runCatching {
                                            val intent = android.content.Intent(
                                                android.content.Intent.ACTION_VIEW,
                                                android.net.Uri.parse(latestReleaseUrl)
                                            )
                                            context.startActivity(intent)
                                        }
                                    }
                                )
                            } else {
                                SettingsActionPill(
                                    label = if (isCheckingUpdate) "Verificando..." else "Atualizações",
                                    isOutlinedPrimary = true,
                                    enabled = !isCheckingUpdate,
                                    onClick = {
                                        isCheckingUpdate = true
                                        scope.launch {
                                            val result = withContext(Dispatchers.IO) {
                                                runCatching {
                                                    val conn = java.net.URL(
                                                        "https://api.github.com/repos/JoseCarlos67/Estante/releases/latest"
                                                    ).openConnection() as java.net.HttpURLConnection
                                                    conn.requestMethod = "GET"
                                                    conn.connectTimeout = 8000
                                                    conn.readTimeout = 8000
                                                    conn.setRequestProperty("Accept", "application/vnd.github+json")
                                                    conn.setRequestProperty("User-Agent", "EstanteAndroid")
                                                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                                                    conn.disconnect()
                                                    val tagRegex = Regex(""""tag_name"\s*:\s*"([^"]+)"""")
                                                    val urlRegex = Regex(""""html_url"\s*:\s*"(https://github\.com/[^"]+/releases/tag/[^"]+)"""")
                                                    val latestTag = tagRegex.find(body)?.groupValues?.get(1)
                                                        ?: error("Tag não encontrada")
                                                    val releaseUrl = urlRegex.find(body)?.groupValues?.get(1)
                                                        ?: "https://github.com/JoseCarlos67/Estante/releases/latest"
                                                    latestTag to releaseUrl
                                                }
                                            }
                                            isCheckingUpdate = false
                                            result.onSuccess { (latestTag, releaseUrl) ->
                                                val cleanLatest = latestTag.removePrefix("v")
                                                val current = com.carlos.estante.BuildConfig.VERSION_NAME
                                                if (cleanLatest != current) {
                                                    updateStatusText = "Nova versão disponível: $latestTag"
                                                    latestReleaseUrl = releaseUrl
                                                } else {
                                                    updateStatusText = "Você já está na versão mais recente ($latestTag)."
                                                }
                                            }.onFailure {
                                                updateStatusText = "Não foi possível verificar agora (sem conexão?)."
                                            }
                                        }
                                    }
                                )
                            }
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
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    isPrimary: Boolean = false,
    isOutlinedPrimary: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val ext = EstanteThemeColors.extended
    val containerColor = when {
        isPrimary && enabled -> MaterialTheme.colorScheme.primary
        isPrimary -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
        isOutlinedPrimary -> Color.Transparent
        else -> ext.softSurface
    }
    val contentColor = when {
        isPrimary -> MaterialTheme.colorScheme.onPrimary
        isOutlinedPrimary && enabled -> MaterialTheme.colorScheme.primary
        enabled -> MaterialTheme.colorScheme.onSurface
        else -> ext.mutedText
    }
    val border = when {
        isPrimary -> null
        isOutlinedPrimary -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
        else -> BorderStroke(1.dp, ext.cardBorder)
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        border = border,
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}
