package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

val Context.dinoDataStore: DataStore<Preferences> by preferencesDataStore(name = "dino_buddy_prefs")

class DinoPreferencesRepository(private val dataStore: DataStore<Preferences>) {

    private val mutex = Mutex()

    private object Keys {
        val NAME = stringPreferencesKey("dino_name")
        val LEVEL = intPreferencesKey("level")
        val EXPERIENCE = intPreferencesKey("experience")
        val HUNGER = floatPreferencesKey("hunger")
        val HAPPINESS = floatPreferencesKey("happiness")
        val ENERGY = floatPreferencesKey("energy")
        val HEALTH = floatPreferencesKey("health")
        val LAST_CARE_TS = longPreferencesKey("last_care_timestamp_ms")
        val CREATED_AT_TS = longPreferencesKey("created_at_epoch_ms")
        val IS_SLEEPING = booleanPreferencesKey("is_sleeping")
        val OVERLAY_X = intPreferencesKey("overlay_x")
        val OVERLAY_Y = intPreferencesKey("overlay_y")
        val OVERLAY_HIDDEN = booleanPreferencesKey("is_overlay_hidden")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
    }

    val dinoDataFlow: Flow<DinoData> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            val now = System.currentTimeMillis()
            val stored = mapPrefs(prefs, now)
            CareEngine.applyElapsedTime(stored, now)
        }

    suspend fun getCurrentSynced(nowMs: Long = System.currentTimeMillis()): DinoData = mutex.withLock {
        val prefs = dataStore.data.first()
        val mapped = mapPrefs(prefs, nowMs)
        val synced = CareEngine.applyElapsedTime(mapped, nowMs)
        if (prefs[Keys.CREATED_AT_TS] == null || nowMs - mapped.lastCareTimestampMs >= 15_000L) {
            saveSyncedLocked(synced)
        }
        synced
    }

    suspend fun syncElapsedTime(nowMs: Long = System.currentTimeMillis()): DinoData = mutex.withLock {
        val prefs = dataStore.data.first()
        val mapped = mapPrefs(prefs, nowMs)
        val synced = CareEngine.applyElapsedTime(mapped, nowMs)
        saveSyncedLocked(synced)
        synced
    }

    suspend fun feed(nowMs: Long = System.currentTimeMillis()): CareActionResult = mutex.withLock {
        val current = mapPrefs(dataStore.data.first(), nowMs)
        val result = CareEngine.feed(current, nowMs)
        saveSyncedLocked(result.updatedData)
        result
    }

    suspend fun play(nowMs: Long = System.currentTimeMillis()): CareActionResult = mutex.withLock {
        val current = mapPrefs(dataStore.data.first(), nowMs)
        val result = CareEngine.play(current, nowMs)
        saveSyncedLocked(result.updatedData)
        result
    }

    suspend fun toggleSleep(nowMs: Long = System.currentTimeMillis()): CareActionResult = mutex.withLock {
        val current = mapPrefs(dataStore.data.first(), nowMs)
        val result = CareEngine.toggleSleep(current, nowMs)
        saveSyncedLocked(result.updatedData)
        result
    }

    suspend fun pet(nowMs: Long = System.currentTimeMillis()): CareActionResult = mutex.withLock {
        val current = mapPrefs(dataStore.data.first(), nowMs)
        val result = CareEngine.pet(current, nowMs)
        saveSyncedLocked(result.updatedData)
        result
    }

    suspend fun renameDino(newName: String) = mutex.withLock {
        val sanitized = newName.trim().take(18).ifBlank { "Dino" }
        dataStore.edit { it[Keys.NAME] = sanitized }
    }

    suspend fun saveOverlayPosition(x: Int, y: Int) = mutex.withLock {
        dataStore.edit {
            it[Keys.OVERLAY_X] = x
            it[Keys.OVERLAY_Y] = y
        }
    }

    suspend fun setOverlayHidden(hidden: Boolean) = mutex.withLock {
        dataStore.edit { it[Keys.OVERLAY_HIDDEN] = hidden }
    }

    suspend fun setSoundEnabled(enabled: Boolean) = mutex.withLock {
        dataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    private suspend fun saveSyncedLocked(data: DinoData) {
        dataStore.edit { prefs ->
            prefs[Keys.NAME] = data.name
            prefs[Keys.LEVEL] = data.level
            prefs[Keys.EXPERIENCE] = data.experience
            prefs[Keys.HUNGER] = data.hunger
            prefs[Keys.HAPPINESS] = data.happiness
            prefs[Keys.ENERGY] = data.energy
            prefs[Keys.HEALTH] = data.health
            prefs[Keys.LAST_CARE_TS] = data.lastCareTimestampMs
            prefs[Keys.CREATED_AT_TS] = data.createdAtEpochMs
            prefs[Keys.IS_SLEEPING] = data.isSleeping
            prefs[Keys.OVERLAY_X] = data.overlayX
            prefs[Keys.OVERLAY_Y] = data.overlayY
            prefs[Keys.OVERLAY_HIDDEN] = data.isOverlayHidden
            prefs[Keys.SOUND_ENABLED] = data.soundEnabled
        }
    }

    private fun mapPrefs(prefs: Preferences, fallbackNowMs: Long): DinoData {
        return DinoData(
            name = prefs[Keys.NAME] ?: "Dino",
            level = prefs[Keys.LEVEL] ?: 1,
            experience = prefs[Keys.EXPERIENCE] ?: 0,
            hunger = prefs[Keys.HUNGER] ?: 25f,
            happiness = prefs[Keys.HAPPINESS] ?: 82f,
            energy = prefs[Keys.ENERGY] ?: 85f,
            health = prefs[Keys.HEALTH] ?: 94f,
            lastCareTimestampMs = prefs[Keys.LAST_CARE_TS] ?: fallbackNowMs,
            createdAtEpochMs = prefs[Keys.CREATED_AT_TS] ?: fallbackNowMs,
            isSleeping = prefs[Keys.IS_SLEEPING] ?: false,
            overlayX = prefs[Keys.OVERLAY_X] ?: 120,
            overlayY = prefs[Keys.OVERLAY_Y] ?: 320,
            isOverlayHidden = prefs[Keys.OVERLAY_HIDDEN] ?: false,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true
        )
    }
}
