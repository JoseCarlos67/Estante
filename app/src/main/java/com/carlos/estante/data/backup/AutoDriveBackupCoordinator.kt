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
    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun observeAndSync() {
        repository.autoDriveBackupEnabled
            .distinctUntilChanged()
            .flatMapLatest { enabled ->
                if (!enabled) {
                    emptyFlow()
                } else {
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
                delay(DEBOUNCE_MILLIS)
                val token = fetchSilentAccessToken() ?: return@collectLatest
                val existingRemoteJson = driveBackupClient.downloadBackup(token).getOrNull()
                val mergedPair = repository.mergeWithRemoteAndPrepareUpload(existingRemoteJson).getOrNull()
                    ?: return@collectLatest
                driveBackupClient.uploadBackup(token, mergedPair.first).onSuccess {
                    repository.setLastDriveBackupAt(System.currentTimeMillis())
                }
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
