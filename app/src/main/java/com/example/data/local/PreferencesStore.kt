package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.weChaDataStore by preferencesDataStore(name = "we_cha_prefs")

class PreferencesStore(private val context: Context) {
    private val keyQuotaDate = stringPreferencesKey("image_quota_date")
    private val keyQuotaUsed = intPreferencesKey("image_quota_used")
    private val keyNotificationsEnabled = booleanPreferencesKey("notifications_enabled")
    private val keyImagePathsMap = stringPreferencesKey("local_image_paths")

    companion object {
        const val DAILY_IMAGE_LIMIT = 5
    }

    private fun todayKey(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    val imagesUsedToday: Flow<Int> = context.weChaDataStore.data.map { prefs ->
        val storedDate = prefs[keyQuotaDate]
        if (storedDate == todayKey()) {
            prefs[keyQuotaUsed] ?: 0
        } else {
            0
        }
    }

    val notificationsEnabled: Flow<Boolean> = context.weChaDataStore.data.map { prefs ->
        prefs[keyNotificationsEnabled] ?: true
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.weChaDataStore.edit { prefs ->
            prefs[keyNotificationsEnabled] = enabled
        }
    }

    suspend fun getRemainingImagesToday(): Int {
        val prefs = context.weChaDataStore.data.first()
        val storedDate = prefs[keyQuotaDate]
        val used = if (storedDate == todayKey()) prefs[keyQuotaUsed] ?: 0 else 0
        return (DAILY_IMAGE_LIMIT - used).coerceAtLeast(0)
    }

    suspend fun consumeImageQuota(): Int {
        val today = todayKey()
        var newUsed = 0
        context.weChaDataStore.edit { prefs ->
            val storedDate = prefs[keyQuotaDate]
            val currentUsed = if (storedDate == today) prefs[keyQuotaUsed] ?: 0 else 0
            newUsed = (currentUsed + 1).coerceAtMost(DAILY_IMAGE_LIMIT)
            prefs[keyQuotaDate] = today
            prefs[keyQuotaUsed] = newUsed
        }
        return (DAILY_IMAGE_LIMIT - newUsed).coerceAtLeast(0)
    }

    /**
     * Persists a lightweight mapping from messageId -> local image file path so images
     * stay visible across restarts even for Firestore-synced messages (avoiding 1MB doc limit).
     */
    suspend fun saveLocalImagePath(messageId: String, path: String) {
        context.weChaDataStore.edit { prefs ->
            val current = prefs[keyImagePathsMap].orEmpty()
            val entries = parsePathMap(current).toMutableMap()
            entries[messageId] = path
            // Keep bounded to most recent 200 images
            val trimmed = if (entries.size > 200) {
                entries.entries.toList().takeLast(200).associate { it.key to it.value }
            } else {
                entries
            }
            prefs[keyImagePathsMap] = serializePathMap(trimmed)
        }
    }

    suspend fun getLocalImagePathMap(): Map<String, String> {
        val raw = context.weChaDataStore.data.first()[keyImagePathsMap].orEmpty()
        return parsePathMap(raw)
    }

    private fun parsePathMap(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        return raw.lineSequence()
            .mapNotNull { line ->
                val idx = line.indexOf('|')
                if (idx > 0 && idx < line.lastIndex) {
                    line.substring(0, idx) to line.substring(idx + 1)
                } else null
            }
            .toMap()
    }

    private fun serializePathMap(map: Map<String, String>): String {
        return map.entries.joinToString("\n") { "${it.key}|${it.value}" }
    }
}
