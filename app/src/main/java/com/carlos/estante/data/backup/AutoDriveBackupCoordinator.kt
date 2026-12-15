package com.carlos.estante.data.backup

import android.accounts.Account
import android.content.Context
import com.carlos.estante.data.repository.BookRepository
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Watches library, history, and goal changes when automatic Drive backup is enabled.
 * Coalesces rapid changes with a 5-second debounce and uploads silently if already authorized.
 */
class AutoDriveBackupCoordinator(
    private val context: Context,
    private val repository: BookRepository,
    private val driveBackupClient: GoogleDriveBackupClient
) {
    @Volatile
    private var isApplyingRemotePull = false

    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun observeAndSync() {
        repository.autoDriveBackupEnabled
            .distinctUntilChanged()
            .flatMapLatest { enabled ->
                if (!enabled) {
                    emptyFlow()
                } else {
                    // Pull & merge latest remote changes (e.g., from Desktop app) on startup
                    pullLatestFromDriveSilently()

                    combine(
                        repository.observeAllBooks(),
                        repository.observeRecentHistory(),
                        repository.annualReadingGoal
                    ) { books, history, goal ->
                        Triple(
                            books.map { it.id to it.updatedAt },
                            history.map { it.id to it.recordedAt },
                            goal
                        )
                    }
                        .distinctUntilChanged()
                        .drop(1) // Skip initial snapshot when enabled/started
                }
            }
            .collectLatest {
                if (isApplyingRemotePull) return@collectLatest
                delay(DEBOUNCE_MILLIS)
                if (isApplyingRemotePull) return@collectLatest
                val token = fetchSilentAccessToken() ?: return@collectLatest
                // Abort safely if Drive check/download fails (never risk overwriting remote backup)
                val remoteResult = driveBackupClient.downloadBackupIfExists(token).getOrNull()
                    ?: return@collectLatest
                val mergedPair = repository.mergeWithRemoteAndPrepareUpload(remoteResult.content).getOrNull()
                    ?: return@collectLatest
                driveBackupClient.uploadBackup(
                    accessToken = token,
                    backupJson = mergedPair.first,
                    knownFileId = remoteResult.fileId
                ).onSuccess {
                    repository.setLastDriveBackupAt(System.currentTimeMillis())
                }
            }
    }

    private suspend fun pullLatestFromDriveSilently() {
        val token = fetchSilentAccessToken() ?: return
        if (repository.getDriveAccountEmail().isNullOrBlank()) {
            driveBackupClient.fetchAccountEmail(token)?.takeIf { it.isNotBlank() }?.let { email ->
                repository.setDriveAccountEmail(email)
            }
        }
        val remoteResult = driveBackupClient.downloadBackupIfExists(token).getOrNull() ?: return
        val remoteContent = remoteResult.content ?: return
        isApplyingRemotePull = true
        try {
            repository.mergeWithRemoteAndPrepareUpload(remoteContent)
        } finally {
            delay(1_200L) // Let Room flows settle before re-enabling local change uploads
            isApplyingRemotePull = false
        }
    }

    private suspend fun fetchSilentAccessToken(): String? {
        val savedEmail = repository.getDriveAccountEmail()
        return suspendCancellableCoroutine { cont ->
            val builder = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(GoogleDriveBackupClient.DRIVE_APPDATA_SCOPE)))
            if (!savedEmail.isNullOrBlank()) {
                builder.setAccount(Account(savedEmail, "com.google"))
            }

            Identity.getAuthorizationClient(context)
                .authorize(builder.build())
                .addOnSuccessListener { result ->
                    if (cont.isActive) {
                        if (!result.hasResolution() && !result.accessToken.isNullOrBlank()) {
                            cont.resume(result.accessToken)
                        } else {
                            cont.resume(null)
                        }
                    }
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(null)
                }
        }
    }

    companion object {
        private const val DEBOUNCE_MILLIS = 5_000L
    }
}
