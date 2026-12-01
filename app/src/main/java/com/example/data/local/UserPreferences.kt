package com.example.data.local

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
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "hsc_mission_prefs")

class UserPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val REVISION_SCHEDULE_MODE = stringPreferencesKey("revision_schedule_mode")
        val REVISION_REMINDER_ENABLED = booleanPreferencesKey("revision_reminder_enabled")
        val REVISION_REMINDER_HOUR = intPreferencesKey("revision_reminder_hour")
        val REVISION_REMINDER_MINUTE = intPreferencesKey("revision_reminder_minute")
        val SOUND_BOOST_PERCENT = intPreferencesKey("sound_boost_percent")
        val ACTIVE_MENTOR_CONVERSATION_ID = longPreferencesKey("active_mentor_conversation_id")
        val LAST_CLOUD_SYNC_AT = longPreferencesKey("last_cloud_sync_at")
    }

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.SYSTEM)
    }

    val geminiApiKey: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.GEMINI_API_KEY]?.trim().orEmpty()
    }

    val revisionScheduleMode: Flow<RevisionScheduleMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.REVISION_SCHEDULE_MODE] ?: RevisionScheduleMode.AUTO_WEEKLY_7D.name
        runCatching { RevisionScheduleMode.valueOf(raw) }.getOrDefault(RevisionScheduleMode.AUTO_WEEKLY_7D)
    }

    val revisionReminderEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.REVISION_REMINDER_ENABLED] ?: false
    }

    val revisionReminderTime: Flow<Pair<Int, Int>> = context.dataStore.data.map { prefs ->
        val hour = (prefs[Keys.REVISION_REMINDER_HOUR] ?: 20).coerceIn(0, 23)
        val minute = (prefs[Keys.REVISION_REMINDER_MINUTE] ?: 0).coerceIn(0, 59)
        hour to minute
    }

    val soundBoostPercent: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[Keys.SOUND_BOOST_PERCENT] ?: 100).coerceIn(100, 200)
    }

    val activeMentorConversationId: Flow<Long> = context.dataStore.data.map { prefs ->
        (prefs[Keys.ACTIVE_MENTOR_CONVERSATION_ID] ?: 0L).coerceAtLeast(0L)
    }

    val lastCloudSyncAt: Flow<Long> = context.dataStore.data.map { prefs ->
        (prefs[Keys.LAST_CLOUD_SYNC_AT] ?: 0L).coerceAtLeast(0L)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setActiveMentorConversationId(id: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ACTIVE_MENTOR_CONVERSATION_ID] = id.coerceAtLeast(0L)
        }
    }

    suspend fun setLastCloudSyncAt(timestampMs: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_CLOUD_SYNC_AT] = timestampMs.coerceAtLeast(0L)
        }
    }

    suspend fun setGeminiApiKey(apiKey: String) {
        context.dataStore.edit { prefs ->
            val cleaned = apiKey.trim()
            if (cleaned.isEmpty()) {
                prefs.remove(Keys.GEMINI_API_KEY)
            } else {
                prefs[Keys.GEMINI_API_KEY] = cleaned
            }
        }
    }

    suspend fun setRevisionScheduleMode(mode: RevisionScheduleMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.REVISION_SCHEDULE_MODE] = mode.name
        }
    }

    suspend fun setRevisionReminderEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.REVISION_REMINDER_ENABLED] = enabled
        }
    }

    suspend fun setRevisionReminderTime(hour: Int, minute: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.REVISION_REMINDER_HOUR] = hour.coerceIn(0, 23)
            prefs[Keys.REVISION_REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setSoundBoostPercent(percent: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SOUND_BOOST_PERCENT] = percent.coerceIn(100, 200)
        }
    }
}
