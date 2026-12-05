package com.carlos.estante.data.backup

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class DriveBackupMetadata(
    val fileId: String,
    val name: String,
    val modifiedTime: String?
)

/**
 * Lightweight Google Drive REST API v3 client storing the JSON backup inside
 * the user's private `appDataFolder` (`drive.appdata` OAuth scope).
 */
class GoogleDriveBackupClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchAccountEmail(accessToken: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/about?fields=user(emailAddress)")
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                val body = response.body?.string().orEmpty()
                json.decodeFromString<DriveAboutResponse>(body).user?.emailAddress
            }
        }.getOrNull()
    }

    suspend fun findBackupFile(accessToken: String): Result<DriveBackupMetadata?> = withContext(Dispatchers.IO) {
        runCatching {
            val query = URLEncoder.encode("name='$BACKUP_FILE_NAME' and trashed=false", "UTF-8")
            val url = "https://www.googleapis.com/drive/v3/files" +
                "?spaces=appDataFolder&q=$query&fields=files(id,name,modifiedTime)&pageSize=1"

            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error("Google Drive erro ${response.code}: ${extractErrorMessage(body)}")
                }
                val parsed = json.decodeFromString<DriveFileListResponse>(body)
                parsed.files.firstOrNull()?.let { file ->
                    DriveBackupMetadata(
                        fileId = file.id,
                        name = file.name,
                        modifiedTime = file.modifiedTime
                    )
                }
            }
        }
    }

    suspend fun uploadBackup(accessToken: String, backupJson: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val existing = findBackupFile(accessToken).getOrThrow()
            if (existing != null) {
                updateExistingFile(accessToken, existing.fileId, backupJson)
            } else {
                createNewFile(accessToken, backupJson)
            }
        }
    }

    suspend fun downloadBackup(accessToken: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val existing = findBackupFile(accessToken).getOrThrow()
                ?: error("Nenhum backup encontrado nesta conta do Google Drive.")

            val url = "https://www.googleapis.com/drive/v3/files/${existing.fileId}?alt=media"
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error("Falha ao baixar backup (${response.code}): ${extractErrorMessage(body)}")
                }
                body
            }
        }
    }

    private fun updateExistingFile(accessToken: String, fileId: String, content: String) {
        val url = "https://www.googleapis.com/upload/drive/v3/files/$fileId?uploadType=media"
        val requestBody = content.toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .patch(requestBody)
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val body = response.body?.string().orEmpty()
                error("Falha ao atualizar backup (${response.code}): ${extractErrorMessage(body)}")
            }
        }
    }

    private fun createNewFile(accessToken: String, content: String) {
        val boundary = "estante_drive_boundary_${System.currentTimeMillis()}"
        val metadataJson = """{"name":"$BACKUP_FILE_NAME","parents":["appDataFolder"]}"""
        val multipartPayload = buildString {
            append("--$boundary\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(metadataJson)
            append("\r\n--$boundary\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(content)
            append("\r\n--$boundary--")
        }

        val requestBody = multipartPayload.toRequestBody(
            "multipart/related; boundary=$boundary".toMediaType()
        )
        val request = Request.Builder()
            .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart")
            .header("Authorization", "Bearer $accessToken")
            .post(requestBody)
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val body = response.body?.string().orEmpty()
                error("Falha ao criar backup (${response.code}): ${extractErrorMessage(body)}")
            }
        }
    }

    private fun extractErrorMessage(rawBody: String): String {
        return runCatching {
            json.decodeFromString<DriveErrorEnvelope>(rawBody).error?.message
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: rawBody.take(140)
    }

    companion object {
        const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
        const val BACKUP_FILE_NAME = "estante-backup.json"
    }
}

@Serializable
private data class DriveFileListResponse(
    val files: List<DriveFileItem> = emptyList()
)

@Serializable
private data class DriveFileItem(
    val id: String,
    val name: String,
    val modifiedTime: String? = null
)

@Serializable
private data class DriveErrorEnvelope(
    val error: DriveErrorDetail? = null
)

@Serializable
private data class DriveErrorDetail(
    val message: String? = null
)

@Serializable
private data class DriveAboutResponse(
    val user: DriveAboutUser? = null
)

@Serializable
private data class DriveAboutUser(
    val emailAddress: String? = null
)
