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
    DARK,
    LIGHT
}

enum class ReaderFontSize(val wordSizeSp: Float) {
    SMALL(34f),
    MEDIUM(44f),
    LARGE(56f)
}

enum class TrainingPace(val wpmStep: Int, val intervalWords: Int) {
    GENTLE(wpmStep = 10, intervalWords = 500),
    STEADY(wpmStep = 15, intervalWords = 350),
    INTENSE(wpmStep = 25, intervalWords = 250)
}

data class ReaderPreferences(
    val wpm: Int = 250,
    val warmupEnabled: Boolean = true,
    val themeStyle: ReaderThemeStyle = ReaderThemeStyle.DARK,
    val pureAmoled: Boolean = false,
    val fontSize: ReaderFontSize = ReaderFontSize.MEDIUM,
    val trainingEnabled: Boolean = false,
    val trainingTargetWpm: Int = 450,
    val trainingPace: TrainingPace = TrainingPace.STEADY
)

interface ReaderPreferencesRepository {
    val preferences: Flow<ReaderPreferences>
    suspend fun setWpm(wpm: Int)
    suspend fun setWarmupEnabled(enabled: Boolean)
    suspend fun setThemeStyle(style: ReaderThemeStyle)
    suspend fun setPureAmoled(enabled: Boolean)
    suspend fun setFontSize(fontSize: ReaderFontSize)
    suspend fun setTrainingEnabled(enabled: Boolean)
    suspend fun setTrainingTargetWpm(targetWpm: Int)
    suspend fun setTrainingPace(pace: TrainingPace)
}

private val Context.readerPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "rsvp_reader_prefs"
)

class DataStoreReaderPreferencesRepository internal constructor(
    private val dataStore: DataStore<Preferences>
) : ReaderPreferencesRepository {

    constructor(context: Context) : this(context.applicationContext.readerPreferencesDataStore)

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
                    ?: ReaderThemeStyle.DARK,
                pureAmoled = prefs[KEY_PURE_AMOLED] ?: false,
                fontSize = prefs[KEY_FONT_SIZE]
                    ?.let { name -> runCatching { ReaderFontSize.valueOf(name) }.getOrNull() }
                    ?: ReaderFontSize.MEDIUM,
                trainingEnabled = prefs[KEY_TRAINING_ENABLED] ?: false,
                trainingTargetWpm = (prefs[KEY_TRAINING_TARGET_WPM] ?: DEFAULT_TRAINING_TARGET_WPM)
                    .coerceIn(MIN_TRAINING_TARGET_WPM, MAX_TRAINING_TARGET_WPM),
                trainingPace = prefs[KEY_TRAINING_PACE]
                    ?.let { name -> runCatching { TrainingPace.valueOf(name) }.getOrNull() }
                    ?: TrainingPace.STEADY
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

    override suspend fun setTrainingEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_TRAINING_ENABLED] = enabled
        }
    }

    override suspend fun setTrainingTargetWpm(targetWpm: Int) {
        dataStore.edit { prefs ->
            prefs[KEY_TRAINING_TARGET_WPM] = targetWpm.coerceIn(
                MIN_TRAINING_TARGET_WPM,
                MAX_TRAINING_TARGET_WPM
            )
        }
    }

    override suspend fun setTrainingPace(pace: TrainingPace) {
        dataStore.edit { prefs ->
            prefs[KEY_TRAINING_PACE] = pace.name
        }
    }

    private companion object {
        const val DEFAULT_WPM = 250
        const val MIN_WPM = 100
        const val MAX_WPM = 800
        const val DEFAULT_TRAINING_TARGET_WPM = 450
        const val MIN_TRAINING_TARGET_WPM = 200
        const val MAX_TRAINING_TARGET_WPM = 800

        val KEY_WPM = intPreferencesKey("wpm")
        val KEY_WARMUP_ENABLED = booleanPreferencesKey("warmup_enabled")
        val KEY_THEME_STYLE = stringPreferencesKey("theme_style")
        val KEY_PURE_AMOLED = booleanPreferencesKey("pure_amoled")
        val KEY_FONT_SIZE = stringPreferencesKey("font_size")
        val KEY_TRAINING_ENABLED = booleanPreferencesKey("training_enabled")
        val KEY_TRAINING_TARGET_WPM = intPreferencesKey("training_target_wpm")
        val KEY_TRAINING_PACE = stringPreferencesKey("training_pace")
    }
}
