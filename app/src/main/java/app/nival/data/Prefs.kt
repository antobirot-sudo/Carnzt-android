package app.nival.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable

private val Context.store by preferencesDataStore("nival")

enum class Quality(val label: String) { AUTO("Automatique"), HIGH("Élevée"), LIGHT("Économie d'énergie") }

@Serializable
data class UserPreferences(
    val onboarded: Boolean = false,
    val haptics: Boolean = true,
    val reduceMotion: Boolean = false,
    val quality: Quality = Quality.AUTO,
    val sportId: String = "course",
    val autoLapM: Int = 1000,
    val keepScreenOn: Boolean = true,
    /** Adresse d'un relais personnel vers une IA. Jamais de clé ici : elle reste sur le relais. */
    val relayUrl: String = "",
    val aiSport: Boolean = false,
    val aiSleep: Boolean = false,
    val aiWater: Boolean = false,
    val intervals: String = "",
    /** Remplace le geste « glisser » par un appui simple. */
    val tapToStart: Boolean = false,
)

class Prefs(private val context: Context) {
    private object K {
        val onboarded = booleanPreferencesKey("onboarded")
        val haptics = booleanPreferencesKey("haptics")
        val reduce = booleanPreferencesKey("reduce")
        val quality = stringPreferencesKey("quality")
        val sport = stringPreferencesKey("sport")
        val autoLap = intPreferencesKey("autoLap")
        val screen = booleanPreferencesKey("screen")
        val relay = stringPreferencesKey("relay")
        val aiSport = booleanPreferencesKey("aiSport")
        val aiSleep = booleanPreferencesKey("aiSleep")
        val aiWater = booleanPreferencesKey("aiWater")
        val intervals = stringPreferencesKey("intervals")
        val tap = booleanPreferencesKey("tap")
    }

    val flow: Flow<UserPreferences> = context.store.data.map { p ->
        val d = UserPreferences()
        UserPreferences(
            onboarded = p[K.onboarded] ?: d.onboarded,
            haptics = p[K.haptics] ?: d.haptics,
            reduceMotion = p[K.reduce] ?: d.reduceMotion,
            quality = p[K.quality]?.let { runCatching { Quality.valueOf(it) }.getOrNull() } ?: d.quality,
            sportId = p[K.sport] ?: d.sportId,
            autoLapM = p[K.autoLap] ?: d.autoLapM,
            keepScreenOn = p[K.screen] ?: d.keepScreenOn,
            relayUrl = p[K.relay] ?: d.relayUrl,
            aiSport = p[K.aiSport] ?: d.aiSport,
            aiSleep = p[K.aiSleep] ?: d.aiSleep,
            aiWater = p[K.aiWater] ?: d.aiWater,
            intervals = p[K.intervals] ?: d.intervals,
            tapToStart = p[K.tap] ?: d.tapToStart,
        )
    }

    suspend fun now() = flow.first()

    private val turn = Mutex()

    suspend fun update(change: (UserPreferences) -> UserPreferences) = turn.withLock {
        val v = change(now())
        context.store.edit { p ->
            p[K.onboarded] = v.onboarded; p[K.haptics] = v.haptics; p[K.reduce] = v.reduceMotion
            p[K.quality] = v.quality.name; p[K.sport] = v.sportId; p[K.autoLap] = v.autoLapM; p[K.screen] = v.keepScreenOn
            p[K.relay] = v.relayUrl; p[K.aiSport] = v.aiSport; p[K.aiSleep] = v.aiSleep; p[K.aiWater] = v.aiWater
            p[K.intervals] = v.intervals; p[K.tap] = v.tapToStart
        }
    }
}
