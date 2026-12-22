package com.rsvpread.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

enum class ReaderThemeStyle {
    TOKYO_NIGHT,
    ROSE_PINE
}

enum class ReaderFontSize(val wordSizeSp: Float) {
    SMALL(34f),
    MEDIUM(44f),
    LARGE(56f)
}

data class ReaderPreferences(
    val wpm: Int = 250,
    val warmupEnabled: Boolean = true,
    val themeStyle: ReaderThemeStyle = ReaderThemeStyle.TOKYO_NIGHT,
    val pureAmoled: Boolean = false,
    val fontSize: ReaderFontSize = ReaderFontSize.MEDIUM
)

interface ReaderPreferencesRepository {
    val preferences: Flow<ReaderPreferences>
    suspend fun setWpm(wpm: Int)
    suspend fun setWarmupEnabled(enabled: Boolean)
    suspend fun setThemeStyle(style: ReaderThemeStyle)
    suspend fun setPureAmoled(enabled: Boolean)
    suspend fun setFontSize(fontSize: ReaderFontSize)
}

private val Context.readerPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "rsvp_reader_prefs"
)

class DataStoreReaderPreferencesRepository(
    private val context: Context
) : ReaderPreferencesRepository {

    private val dataStore: DataStore<Preferences>
        get() = context.applicationContext.readerPreferencesDataStore

    override val preferences: Flow<ReaderPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            ReaderPreferences(
                wpm = (prefs[KEY_WPM] ?: DEFAULT_WPM).coerceIn(MIN_WPM, MAX_WPM),
                warmupEnabled = prefs[KEY_WARMUP_ENABLED] ?: true,
                themeStyle = prefs[KEY_THEME_STYLE]
                    ?.let { name -> runCatching { ReaderThemeStyle.valueOf(name) }.getOrNull() }
                    ?: ReaderThemeStyle.TOKYO_NIGHT,
                pureAmoled = prefs[KEY_PURE_AMOLED] ?: false,
                fontSize = prefs[KEY_FONT_SIZE]
                    ?.let { name -> runCatching { ReaderFontSize.valueOf(name) }.getOrNull() }
                    ?: ReaderFontSize.MEDIUM
            )
        }

    override suspend fun setWpm(wpm: Int) {
        dataStore.edit { prefs ->
            prefs[KEY_WPM] = wpm.coerceIn(MIN_WPM, MAX_WPM)
        }
    }

    override suspend fun setWarmupEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_WARMUP_ENABLED] = enabled
        }
    }

    override suspend fun setThemeStyle(style: ReaderThemeStyle) {
        dataStore.edit { prefs ->
            prefs[KEY_THEME_STYLE] = style.name
        }
    }

    override suspend fun setPureAmoled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_PURE_AMOLED] = enabled
        }
    }

    override suspend fun setFontSize(fontSize: ReaderFontSize) {
        dataStore.edit { prefs ->
            prefs[KEY_FONT_SIZE] = fontSize.name
        }
    }

    private companion object {
        const val DEFAULT_WPM = 250
        const val MIN_WPM = 100
        const val MAX_WPM = 800

        val KEY_WPM = intPreferencesKey("wpm")
        val KEY_WARMUP_ENABLED = booleanPreferencesKey("warmup_enabled")
        val KEY_THEME_STYLE = stringPreferencesKey("theme_style")
        val KEY_PURE_AMOLED = booleanPreferencesKey("pure_amoled")
        val KEY_FONT_SIZE = stringPreferencesKey("font_size")
    }
}
