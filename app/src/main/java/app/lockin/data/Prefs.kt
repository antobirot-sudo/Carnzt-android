package app.lockin.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class HapticLevel(val label: String) { OFF("Désactivées"), SOFT("Douces"), CRISP("Nettes") }

@Serializable
data class Settings(
    val firstName: String = "",
    val activeArcId: Long = 0,
    val wakeWeek: Int = 7 * 60,
    val wakeWeekend: Int = 7 * 60 + 30,
    val bedtime: Int = 23 * 60,
    val courseStart: Int = 8 * 60 + 30,
    val courseEnd: Int = 17 * 60,
    /** MATIN, MIDI, APREM, SOIR */
    val focusMoments: Set<String> = setOf("APREM", "SOIR"),
    val sessionMin: Int = 10,
    val reminders: Boolean = false,
    val haptics: HapticLevel = HapticLevel.SOFT,
    val reduceMotion: Boolean = false,
    val abWeeks: Boolean = false,
    /** Un lundi de semaine A. */
    val weekARef: Long = 0,
    /** Tous les combien de jours l'app demande où on en est. 0 : jamais. */
    val checkEvery: Int = 3,
    val lastCheck: Long = 0,
)

private val Context.store by preferencesDataStore("lockin")

val AppJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

class Prefs(private val context: Context) {
    private val settingsKey = stringPreferencesKey("settings")
    private val onboardedKey = booleanPreferencesKey("onboarded")
    private val timerKey = stringPreferencesKey("timer")
    private val widgetKey = intPreferencesKey("widget_minutes")

    private fun read(p: Preferences): Settings =
        p[settingsKey]?.let { runCatching { AppJson.decodeFromString<Settings>(it) }.getOrNull() } ?: Settings()

    val settings: Flow<Settings> = context.store.data.map(::read).distinctUntilChanged()
    val onboarded: Flow<Boolean> = context.store.data.map { it[onboardedKey] ?: false }.distinctUntilChanged()
    val timer: Flow<String?> = context.store.data.map { it[timerKey] }.distinctUntilChanged()

    /** Durée réglée sur le widget, tant qu'elle a été touchée. */
    val widgetMinutes: Flow<Int?> = context.store.data.map { it[widgetKey] }.distinctUntilChanged()
    suspend fun setWidgetMinutes(value: Int) { context.store.edit { it[widgetKey] = value } }

    suspend fun current(): Settings = settings.first()

    suspend fun update(block: (Settings) -> Settings) {
        context.store.edit { it[settingsKey] = AppJson.encodeToString(block(read(it))) }
    }

    suspend fun setOnboarded(value: Boolean) {
        context.store.edit { it[onboardedKey] = value }
    }

    suspend fun setTimer(json: String?) {
        context.store.edit { if (json == null) it.remove(timerKey) else it[timerKey] = json }
    }
}
