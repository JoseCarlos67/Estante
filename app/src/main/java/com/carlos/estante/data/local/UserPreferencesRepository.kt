package com.carlos.estante.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

enum class AppThemeMode(val label: String) {
    SYSTEM("Sistema"),
    LIGHT("Claro"),
    DARK("Escuro")
}

enum class AppColorPalette(val label: String) {
    INDIGO_INK("Terracota & Papel"),
    EMERALD_OBSIDIAN("Esmeralda"),
    AMETHYST_SLATE("Ametista"),
    CARBON_AMBER("E-Ink")
}

enum class AppIconStyle(val label: String) {
    MONOGRAM("Monograma e."),
    SHELF("Estante"),
    OPEN_BOOK("Livro aberto")
}

enum class ShelfViewMode {
    LIST,
    GRID,
    SHELF_3D
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "estante_prefs")

class UserPreferencesRepository(private val context: Context) {
    private val quickCache = context.getSharedPreferences("estante_quick_cache", Context.MODE_PRIVATE)

    private object Keys {
        val ANNUAL_READING_GOAL = intPreferencesKey("annual_reading_goal")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COLOR_PALETTE = stringPreferencesKey("color_palette")
        val APP_ICON_STYLE = stringPreferencesKey("app_icon_style")
        val SHELF_VIEW_MODE = stringPreferencesKey("shelf_view_mode")
        val LAST_DRIVE_BACKUP_AT = longPreferencesKey("last_drive_backup_at")
        val AUTO_DRIVE_BACKUP = booleanPreferencesKey("auto_drive_backup")
        val DRIVE_ACCOUNT_EMAIL = stringPreferencesKey("drive_account_email")
        val DELETED_BOOK_TOMBSTONES = stringPreferencesKey("deleted_book_tombstones")
        val CHARACTER_MAP_UPDATED_AT = stringPreferencesKey("character_map_updated_at")
    }

    val initialThemeMode: AppThemeMode
        get() = runCatching {
            AppThemeMode.valueOf(quickCache.getString("theme_mode", "") ?: "")
        }.getOrDefault(AppThemeMode.SYSTEM)

    val initialColorPalette: AppColorPalette
        get() = runCatching {
            AppColorPalette.valueOf(quickCache.getString("color_palette", "") ?: "")
        }.getOrDefault(AppColorPalette.INDIGO_INK)

    val initialAppIconStyle: AppIconStyle
        get() = runCatching {
            AppIconStyle.valueOf(quickCache.getString("app_icon_style", "") ?: "")
        }.getOrDefault(AppIconStyle.MONOGRAM)

    val initialShelfViewMode: ShelfViewMode
        get() = runCatching {
            ShelfViewMode.valueOf(quickCache.getString("shelf_view_mode", "") ?: "")
        }.getOrDefault(ShelfViewMode.LIST)

    val annualReadingGoal: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[Keys.ANNUAL_READING_GOAL] ?: DEFAULT_ANNUAL_GOAL
    }

    val themeMode: Flow<AppThemeMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE]
        runCatching { AppThemeMode.valueOf(raw ?: "") }.getOrDefault(AppThemeMode.SYSTEM)
    }

    val colorPalette: Flow<AppColorPalette> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.COLOR_PALETTE]
        runCatching { AppColorPalette.valueOf(raw ?: "") }.getOrDefault(AppColorPalette.INDIGO_INK)
    }

    val appIconStyle: Flow<AppIconStyle> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.APP_ICON_STYLE]
        runCatching { AppIconStyle.valueOf(raw ?: "") }.getOrDefault(AppIconStyle.MONOGRAM)
    }

    val shelfViewMode: Flow<ShelfViewMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.SHELF_VIEW_MODE]
        runCatching { ShelfViewMode.valueOf(raw ?: "") }.getOrDefault(ShelfViewMode.LIST)
    }

    val lastDriveBackupAt: Flow<Long?> = context.dataStore.data.map { prefs ->
        prefs[Keys.LAST_DRIVE_BACKUP_AT]
    }

    val autoDriveBackupEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.AUTO_DRIVE_BACKUP] ?: false
    }

    val driveAccountEmail: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[Keys.DRIVE_ACCOUNT_EMAIL]
    }

    suspend fun getDriveAccountEmail(): String? = driveAccountEmail.first()

    suspend fun getAnnualReadingGoal(): Int = annualReadingGoal.first()

    suspend fun setAnnualReadingGoal(goal: Int) {
        val sanitized = goal.coerceIn(1, 500)
        context.dataStore.edit { prefs ->
            prefs[Keys.ANNUAL_READING_GOAL] = sanitized
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        quickCache.edit().putString("theme_mode", mode.name).apply()
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setColorPalette(palette: AppColorPalette) {
        quickCache.edit().putString("color_palette", palette.name).apply()
        context.dataStore.edit { prefs ->
            prefs[Keys.COLOR_PALETTE] = palette.name
        }
    }

    suspend fun setAppIconStyle(style: AppIconStyle) {
        quickCache.edit().putString("app_icon_style", style.name).apply()
        context.dataStore.edit { prefs ->
            prefs[Keys.APP_ICON_STYLE] = style.name
        }
    }

    suspend fun setShelfViewMode(mode: ShelfViewMode) {
        quickCache.edit().putString("shelf_view_mode", mode.name).apply()
        context.dataStore.edit { prefs ->
            prefs[Keys.SHELF_VIEW_MODE] = mode.name
        }
    }

    suspend fun setLastDriveBackupAt(timestampMillis: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_DRIVE_BACKUP_AT] = timestampMillis
        }
    }

    suspend fun setAutoDriveBackupEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_DRIVE_BACKUP] = enabled
        }
    }

    suspend fun setDriveAccountEmail(email: String?) {
        context.dataStore.edit { prefs ->
            if (email.isNullOrBlank()) {
                prefs.remove(Keys.DRIVE_ACCOUNT_EMAIL)
            } else {
                prefs[Keys.DRIVE_ACCOUNT_EMAIL] = email
            }
        }
    }

    suspend fun getDeletedBookTombstones(): Map<String, Long> {
        val raw = context.dataStore.data.first()[Keys.DELETED_BOOK_TOMBSTONES] ?: return emptyMap()
        return runCatching {
            tombstoneJson.decodeFromString(tombstoneSerializer, raw)
        }.getOrDefault(emptyMap())
    }

    suspend fun setDeletedBookTombstones(tombstones: Map<String, Long>) {
        val encoded = tombstoneJson.encodeToString(tombstoneSerializer, tombstones)
        context.dataStore.edit { prefs ->
            prefs[Keys.DELETED_BOOK_TOMBSTONES] = encoded
        }
    }

    suspend fun recordDeletedBookTombstone(bookKey: String, deletedAt: Long = System.currentTimeMillis()) {
        context.dataStore.edit { prefs ->
            val current = decodeTombstones(prefs[Keys.DELETED_BOOK_TOMBSTONES]).toMutableMap()
            val existing = current[bookKey] ?: 0L
            if (deletedAt > existing) {
                current[bookKey] = deletedAt
                prefs[Keys.DELETED_BOOK_TOMBSTONES] = tombstoneJson.encodeToString(tombstoneSerializer, current)
            }
        }
    }

    suspend fun recordDeletedBookTombstones(entries: Map<String, Long>) {
        if (entries.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = decodeTombstones(prefs[Keys.DELETED_BOOK_TOMBSTONES]).toMutableMap()
            var changed = false
            entries.forEach { (key, deletedAt) ->
                val existing = current[key] ?: 0L
                if (deletedAt > existing) {
                    current[key] = deletedAt
                    changed = true
                }
            }
            if (changed) {
                prefs[Keys.DELETED_BOOK_TOMBSTONES] = tombstoneJson.encodeToString(tombstoneSerializer, current)
            }
        }
    }

    suspend fun clearDeletedBookTombstone(bookKey: String) {
        context.dataStore.edit { prefs ->
            val current = decodeTombstones(prefs[Keys.DELETED_BOOK_TOMBSTONES])
            if (bookKey in current) {
                prefs[Keys.DELETED_BOOK_TOMBSTONES] = tombstoneJson.encodeToString(tombstoneSerializer, current - bookKey)
            }
        }
    }

    private fun decodeTombstones(raw: String?): Map<String, Long> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            tombstoneJson.decodeFromString(tombstoneSerializer, raw)
        }.getOrDefault(emptyMap())
    }

    suspend fun getCharacterMapUpdatedAtMap(): Map<String, Long> {
        val raw = context.dataStore.data.first()[Keys.CHARACTER_MAP_UPDATED_AT]
        return decodeTombstones(raw)
    }

    suspend fun recordCharacterMapUpdatedAt(bookKey: String, updatedAt: Long = System.currentTimeMillis()) {
        context.dataStore.edit { prefs ->
            val current = decodeTombstones(prefs[Keys.CHARACTER_MAP_UPDATED_AT]).toMutableMap()
            val existing = current[bookKey] ?: 0L
            if (updatedAt > existing) {
                current[bookKey] = updatedAt
                prefs[Keys.CHARACTER_MAP_UPDATED_AT] = tombstoneJson.encodeToString(tombstoneSerializer, current)
            }
        }
    }

    companion object {
        const val DEFAULT_ANNUAL_GOAL = 12
        private val tombstoneJson = Json { ignoreUnknownKeys = true }
        private val tombstoneSerializer = MapSerializer(String.serializer(), Long.serializer())
    }
}
