package com.carlos.estante

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.carlos.estante.data.backup.AutoDriveBackupCoordinator
import com.carlos.estante.data.backup.GoogleDriveBackupClient
import com.carlos.estante.data.local.EstanteDatabase
import com.carlos.estante.data.local.UserPreferencesRepository
import com.carlos.estante.data.remote.BookLookupService
import com.carlos.estante.data.repository.BookRepository
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

class EstanteApplication : Application(), ImageLoaderFactory {
    val database: EstanteDatabase by lazy { EstanteDatabase.getInstance(this) }
    val preferencesRepository: UserPreferencesRepository by lazy { UserPreferencesRepository(this) }
    val bookRepository: BookRepository by lazy {
        BookRepository(
            bookDao = database.bookDao(),
            preferencesRepository = preferencesRepository
        )
    }
    val bookLookupService: BookLookupService by lazy { BookLookupService() }
    val driveBackupClient: GoogleDriveBackupClient by lazy { GoogleDriveBackupClient() }
    val autoDriveBackupCoordinator: AutoDriveBackupCoordinator by lazy {
        AutoDriveBackupCoordinator(
            context = this,
            repository = bookRepository,
            driveBackupClient = driveBackupClient
        )
    }

    override fun newImageLoader(): ImageLoader {
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "EstanteAndroid/1.0")
                    .build()
                chain.proceed(req)
            }
            .build()

        return ImageLoader.Builder(this)
            .okHttpClient(okHttp)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(filesDir, "cover_cache"))
                    .maxSizeBytes(60L * 1024L * 1024L)
                    .build()
            }
            // Keep cached covers permanently available offline / when Open Library is down
            .respectCacheHeaders(false)
            .crossfade(true)
            .build()
    }
}
