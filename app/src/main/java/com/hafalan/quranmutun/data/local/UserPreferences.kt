package com.hafalan.quranmutun.data.local

import android.content.Context
import com.hafalan.quranmutun.data.model.AudioTargetType
import com.hafalan.quranmutun.data.model.BelajarMutunProgress
import com.hafalan.quranmutun.data.sync.MySqlSyncClient
import com.hafalan.quranmutun.data.sync.SimpleJson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class SyncPreferences(
    val endpointUrl: String = MySqlSyncClient.DEFAULT_SYNC_ENDPOINT,
    val apiToken: String = MySqlSyncClient.DEFAULT_SYNC_API_TOKEN,
    val autoSyncEnabled: Boolean = MySqlSyncClient.DEFAULT_SYNC_API_TOKEN.isNotBlank(),
    val lastCloudSyncAt: Long = 0L,
    val sessionToken: String = "",
    val loggedInUsername: String = ""
) {
    val isLoggedIn: Boolean
        get() = sessionToken.isNotBlank()
}

data class ListeningPreferences(
    val minHafalanSurah: Int = 1,
    val maxHafalanSurah: Int = 9, // Default sampai At-Taubah (Surah 9)
    val autoAdvancePlaylist: Boolean = true,
    val sequentialLockEnabled: Boolean = true,
    val keepScreenOnInDrivingMode: Boolean = false,
    val completedAudioIds: Set<Long> = emptySet(),
    val audioPlayCounts: Map<Long, Int> = emptyMap(),
    val quranCycleCount: Int = 0,
    val mutunCycleCount: Int = 0,
    val lastActiveAudioId: Long? = null,
    val audioPositionsMs: Map<Long, Long> = emptyMap(),
    val belajarMutunProgress: BelajarMutunProgress = BelajarMutunProgress()
)

class UserPreferences(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("hafalan_listening_prefs", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    val state: StateFlow<ListeningPreferences> = _state.asStateFlow()

    private val _syncState = MutableStateFlow(loadSync())
    val syncState: StateFlow<SyncPreferences> = _syncState.asStateFlow()

    private fun loadSync(): SyncPreferences {
        val token = prefs.getString(KEY_SYNC_API_TOKEN, "").orEmpty()
            .ifBlank { MySqlSyncClient.DEFAULT_SYNC_API_TOKEN }
        val autoSync = if (prefs.contains(KEY_SYNC_AUTO_ENABLED)) {
            prefs.getBoolean(KEY_SYNC_AUTO_ENABLED, token.isNotBlank())
        } else {
            token.isNotBlank()
        }
        return SyncPreferences(
            endpointUrl = prefs.getString(KEY_SYNC_ENDPOINT_URL, MySqlSyncClient.DEFAULT_SYNC_ENDPOINT)
                .orEmpty()
                .ifBlank { MySqlSyncClient.DEFAULT_SYNC_ENDPOINT },
            apiToken = token,
            autoSyncEnabled = autoSync,
            lastCloudSyncAt = prefs.getLong(KEY_SYNC_LAST_AT, 0L).coerceAtLeast(0L),
            sessionToken = prefs.getString(KEY_AUTH_SESSION_TOKEN, "").orEmpty(),
            loggedInUsername = prefs.getString(KEY_AUTH_USERNAME, "").orEmpty()
        )
    }

    fun setAuthSession(username: String, sessionToken: String) {
        val cleanUser = username.trim()
        val cleanToken = sessionToken.trim()
        prefs.edit()
            .putString(KEY_AUTH_USERNAME, cleanUser)
            .putString(KEY_AUTH_SESSION_TOKEN, cleanToken)
            .apply()
        _syncState.update {
            it.copy(
                loggedInUsername = cleanUser,
                sessionToken = cleanToken
            )
        }
    }

    fun clearAuthSession() {
        prefs.edit()
            .remove(KEY_AUTH_SESSION_TOKEN)
            .apply()
        _syncState.update { it.copy(sessionToken = "") }
    }

    fun setSyncConfig(endpointUrl: String, apiToken: String, autoSyncEnabled: Boolean) {
        val cleanUrl = endpointUrl.trim().ifBlank { MySqlSyncClient.DEFAULT_SYNC_ENDPOINT }
        val cleanToken = apiToken.trim()
        prefs.edit()
            .putString(KEY_SYNC_ENDPOINT_URL, cleanUrl)
            .putString(KEY_SYNC_API_TOKEN, cleanToken)
            .putBoolean(KEY_SYNC_AUTO_ENABLED, autoSyncEnabled)
            .apply()
        _syncState.update {
            it.copy(
                endpointUrl = cleanUrl,
                apiToken = cleanToken,
                autoSyncEnabled = autoSyncEnabled
            )
        }
    }

    fun setLastCloudSyncAt(timestampMs: Long) {
        val safe = timestampMs.coerceAtLeast(0L)
        prefs.edit().putLong(KEY_SYNC_LAST_AT, safe).apply()
        _syncState.update { it.copy(lastCloudSyncAt = safe) }
    }

    fun applySyncedListeningPrefs(synced: ListeningPreferences) {
        val safeMin = synced.minHafalanSurah.coerceIn(1, 114)
        val safeMax = synced.maxHafalanSurah.coerceIn(safeMin, 114)
        val editor = prefs.edit()
            .putInt(KEY_MIN_SURAH, safeMin)
            .putInt(KEY_MAX_SURAH, safeMax)
            .putBoolean(KEY_AUTO_ADVANCE, synced.autoAdvancePlaylist)
            .putBoolean(KEY_SEQUENTIAL_LOCK_ENABLED, synced.sequentialLockEnabled)
            .putBoolean(KEY_KEEP_SCREEN_ON, synced.keepScreenOnInDrivingMode)
            .putStringSet(KEY_COMPLETED_AUDIO_IDS, synced.completedAudioIds.map { it.toString() }.toSet())
            .putString(KEY_AUDIO_PLAY_COUNTS, encodeIntMap(synced.audioPlayCounts))
            .putInt(KEY_QURAN_CYCLE_COUNT, synced.quranCycleCount.coerceAtLeast(0))
            .putInt(KEY_MUTUN_CYCLE_COUNT, synced.mutunCycleCount.coerceAtLeast(0))
            .putString(KEY_AUDIO_POSITIONS_MS, encodeLongMap(synced.audioPositionsMs))
            .putString(KEY_BELAJAR_MUTUN_PROGRESS, encodeBelajarMutunProgress(synced.belajarMutunProgress))
        if (synced.lastActiveAudioId != null && synced.lastActiveAudioId > 0L) {
            editor.putLong(KEY_LAST_ACTIVE_AUDIO_ID, synced.lastActiveAudioId)
        } else if (synced.lastActiveAudioId != null && synced.lastActiveAudioId <= -10_001L) {
            editor.putLong(KEY_LAST_ACTIVE_AUDIO_ID, synced.lastActiveAudioId)
        } else {
            editor.remove(KEY_LAST_ACTIVE_AUDIO_ID)
        }
        editor.apply()
        _state.value = synced.copy(
            minHafalanSurah = safeMin,
            maxHafalanSurah = safeMax,
            quranCycleCount = synced.quranCycleCount.coerceAtLeast(0),
            mutunCycleCount = synced.mutunCycleCount.coerceAtLeast(0)
        )
    }

    private fun load(): ListeningPreferences {
        val minSurah = prefs.getInt(KEY_MIN_SURAH, 1).coerceIn(1, 114)
        val maxSurah = prefs.getInt(KEY_MAX_SURAH, 9).coerceIn(minSurah, 114)
        val completedRaw = prefs.getStringSet(KEY_COMPLETED_AUDIO_IDS, emptySet()).orEmpty()
        val completedIds = completedRaw.mapNotNull { it.toLongOrNull() }.toSet()
        val playCounts = decodeIntMap(prefs.getString(KEY_AUDIO_PLAY_COUNTS, "").orEmpty())
        val positions = decodeLongMap(prefs.getString(KEY_AUDIO_POSITIONS_MS, "").orEmpty())
        val lastAudioId = prefs.getLong(KEY_LAST_ACTIVE_AUDIO_ID, 0L)
            .takeIf { it > 0L || it <= -10_001L }
        val belajarMutun = decodeBelajarMutunProgress(
            prefs.getString(KEY_BELAJAR_MUTUN_PROGRESS, "").orEmpty()
        )
        return ListeningPreferences(
            minHafalanSurah = minSurah,
            maxHafalanSurah = maxSurah,
            autoAdvancePlaylist = prefs.getBoolean(KEY_AUTO_ADVANCE, true),
            sequentialLockEnabled = prefs.getBoolean(KEY_SEQUENTIAL_LOCK_ENABLED, true),
            keepScreenOnInDrivingMode = prefs.getBoolean(KEY_KEEP_SCREEN_ON, false),
            completedAudioIds = completedIds,
            audioPlayCounts = playCounts,
            quranCycleCount = prefs.getInt(KEY_QURAN_CYCLE_COUNT, 0).coerceAtLeast(0),
            mutunCycleCount = prefs.getInt(KEY_MUTUN_CYCLE_COUNT, 0).coerceAtLeast(0),
            lastActiveAudioId = lastAudioId,
            audioPositionsMs = positions,
            belajarMutunProgress = belajarMutun
        )
    }

    fun setHafalanRange(minSurah: Int, maxSurah: Int) {
        val safeMin = minSurah.coerceIn(1, 114)
        val safeMax = maxSurah.coerceIn(safeMin, 114)
        prefs.edit()
            .putInt(KEY_MIN_SURAH, safeMin)
            .putInt(KEY_MAX_SURAH, safeMax)
            .apply()
        _state.update { it.copy(minHafalanSurah = safeMin, maxHafalanSurah = safeMax) }
    }

    fun setAutoAdvancePlaylist(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_ADVANCE, enabled).apply()
        _state.update { it.copy(autoAdvancePlaylist = enabled) }
    }

    fun setSequentialLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SEQUENTIAL_LOCK_ENABLED, enabled).apply()
        _state.update { it.copy(sequentialLockEnabled = enabled) }
    }

    fun setKeepScreenOnInDrivingMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, enabled).apply()
        _state.update { it.copy(keepScreenOnInDrivingMode = enabled) }
    }

    fun saveAudioPosition(audioId: Long, positionMs: Long) {
        val safePos = positionMs.coerceAtLeast(0L)
        val currentMap = _state.value.audioPositionsMs.toMutableMap()
        if (safePos > 0L) {
            currentMap[audioId] = safePos
        } else {
            currentMap.remove(audioId)
        }
        prefs.edit()
            .putLong(KEY_LAST_ACTIVE_AUDIO_ID, audioId)
            .putString(KEY_AUDIO_POSITIONS_MS, encodeLongMap(currentMap))
            .apply()
        _state.update {
            it.copy(
                lastActiveAudioId = audioId,
                audioPositionsMs = currentMap
            )
        }
    }

    fun clearAudioPosition(audioId: Long) {
        val currentMap = _state.value.audioPositionsMs.toMutableMap()
        if (currentMap.remove(audioId) != null) {
            prefs.edit()
                .putString(KEY_AUDIO_POSITIONS_MS, encodeLongMap(currentMap))
                .apply()
            _state.update { it.copy(audioPositionsMs = currentMap) }
        }
    }

    fun clearLastActiveAudioIfMatches(audioId: Long) {
        clearAudioPosition(audioId)
        if (_state.value.lastActiveAudioId == audioId) {
            prefs.edit().remove(KEY_LAST_ACTIVE_AUDIO_ID).apply()
            _state.update { it.copy(lastActiveAudioId = null) }
        }
    }

    fun getSavedPositionMs(audioId: Long): Long =
        _state.value.audioPositionsMs[audioId] ?: 0L

    fun incrementAudioPlayCount(audioId: Long) {
        val currentMap = _state.value.audioPlayCounts.toMutableMap()
        currentMap[audioId] = (currentMap[audioId] ?: 0) + 1
        prefs.edit().putString(KEY_AUDIO_PLAY_COUNTS, encodeIntMap(currentMap)).apply()
        _state.update { it.copy(audioPlayCounts = currentMap) }
    }

    fun markAudioCompleted(audioId: Long) {
        val updated = _state.value.completedAudioIds + audioId
        saveCompletedIds(updated)
    }

    fun incrementCycleCount(targetType: AudioTargetType) {
        when (targetType) {
            AudioTargetType.QURAN -> {
                val next = _state.value.quranCycleCount + 1
                prefs.edit().putInt(KEY_QURAN_CYCLE_COUNT, next).apply()
                _state.update { it.copy(quranCycleCount = next) }
            }
            AudioTargetType.MUTUN -> {
                val next = _state.value.mutunCycleCount + 1
                prefs.edit().putInt(KEY_MUTUN_CYCLE_COUNT, next).apply()
                _state.update { it.copy(mutunCycleCount = next) }
            }
            AudioTargetType.GENERAL -> Unit
        }
    }

    fun resetCompletedAudios(audioIdsToReset: Collection<Long>) {
        if (audioIdsToReset.isEmpty()) return
        val updated = _state.value.completedAudioIds - audioIdsToReset.toSet()
        saveCompletedIds(updated)
    }

    fun resetAllRepetitionStats() {
        prefs.edit()
            .putString(KEY_AUDIO_PLAY_COUNTS, "")
            .putInt(KEY_QURAN_CYCLE_COUNT, 0)
            .putInt(KEY_MUTUN_CYCLE_COUNT, 0)
            .apply()
        _state.update {
            it.copy(
                audioPlayCounts = emptyMap(),
                quranCycleCount = 0,
                mutunCycleCount = 0
            )
        }
    }

    private fun saveCompletedIds(ids: Set<Long>) {
        prefs.edit()
            .putStringSet(KEY_COMPLETED_AUDIO_IDS, ids.map { it.toString() }.toSet())
            .apply()
        _state.update { it.copy(completedAudioIds = ids) }
    }

    fun toggleBelajarMutunBabMemorized(babId: String) {
        updateBelajarMutunProgress { current ->
            val updated = if (babId in current.memorizedBabIds) {
                current.memorizedBabIds - babId
            } else {
                current.memorizedBabIds + babId
            }
            current.copy(memorizedBabIds = updated)
        }
    }

    fun incrementBelajarMutunBabPlayCount(babId: String) {
        updateBelajarMutunProgress { current ->
            val updated = current.babPlayCounts.toMutableMap()
            updated[babId] = (updated[babId] ?: 0) + 1
            current.copy(babPlayCounts = updated)
        }
    }

    fun setBelajarMutunBabNote(babId: String, note: String) {
        updateBelajarMutunProgress { current ->
            val updated = current.babNotes.toMutableMap()
            val trimmed = note.trim()
            if (trimmed.isEmpty()) {
                updated.remove(babId)
            } else {
                updated[babId] = trimmed
            }
            current.copy(babNotes = updated)
        }
    }

    fun setBelajarMutunArabicFontScale(scale: Float) {
        val clamped = scale.coerceIn(
            BelajarMutunProgress.MIN_FONT_SCALE,
            BelajarMutunProgress.MAX_FONT_SCALE
        )
        updateBelajarMutunProgress { it.copy(arabicFontScale = clamped) }
    }

    fun setBelajarMutunAutoAdvanceBab(enabled: Boolean) {
        updateBelajarMutunProgress { it.copy(autoAdvanceBab = enabled) }
    }

    private fun updateBelajarMutunProgress(transform: (BelajarMutunProgress) -> BelajarMutunProgress) {
        val next = transform(_state.value.belajarMutunProgress)
        prefs.edit()
            .putString(KEY_BELAJAR_MUTUN_PROGRESS, encodeBelajarMutunProgress(next))
            .apply()
        _state.update { it.copy(belajarMutunProgress = next) }
    }

    private fun encodeBelajarMutunProgress(progress: BelajarMutunProgress): String =
        SimpleJson.stringify(
            linkedMapOf<String, Any?>(
                "memorizedBabIds" to progress.memorizedBabIds.sorted(),
                "babPlayCounts" to progress.babPlayCounts,
                "babNotes" to progress.babNotes,
                "arabicFontScale" to progress.arabicFontScale,
                "autoAdvanceBab" to progress.autoAdvanceBab
            )
        )

    private fun decodeBelajarMutunProgress(raw: String): BelajarMutunProgress {
        if (raw.isBlank()) return BelajarMutunProgress()
        return runCatching {
            val obj = SimpleJson.parseObject(raw)
            val memorized = (obj["memorizedBabIds"] as? List<*>)
                ?.mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } }
                ?.toSet()
                ?: emptySet()
            val playCounts = (obj["babPlayCounts"] as? Map<*, *>)
                ?.entries
                ?.mapNotNull { (k, v) ->
                    val key = k?.toString()?.takeIf { it.isNotBlank() }
                    val count = (v as? Number)?.toInt() ?: v?.toString()?.toIntOrNull()
                    if (key != null && count != null && count > 0) key to count else null
                }
                ?.toMap()
                ?: emptyMap()
            val notes = (obj["babNotes"] as? Map<*, *>)
                ?.entries
                ?.mapNotNull { (k, v) ->
                    val key = k?.toString()?.takeIf { it.isNotBlank() }
                    val value = v?.toString()?.takeIf { it.isNotBlank() }
                    if (key != null && value != null) key to value else null
                }
                ?.toMap()
                ?: emptyMap()
            val scale = ((obj["arabicFontScale"] as? Number)?.toFloat()
                ?: obj["arabicFontScale"]?.toString()?.toFloatOrNull()
                ?: 1.0f).coerceIn(
                BelajarMutunProgress.MIN_FONT_SCALE,
                BelajarMutunProgress.MAX_FONT_SCALE
            )
            val autoAdvance = (obj["autoAdvanceBab"] as? Boolean) ?: false
            BelajarMutunProgress(
                memorizedBabIds = memorized,
                babPlayCounts = playCounts,
                babNotes = notes,
                arabicFontScale = scale,
                autoAdvanceBab = autoAdvance
            )
        }.getOrDefault(BelajarMutunProgress())
    }

    private fun encodeIntMap(map: Map<Long, Int>): String =
        map.entries.joinToString(",") { "${it.key}:${it.value}" }

    private fun decodeIntMap(raw: String): Map<Long, Int> {
        if (raw.isBlank()) return emptyMap()
        return raw.split(",")
            .mapNotNull { entry ->
                val parts = entry.split(":")
                if (parts.size == 2) {
                    val id = parts[0].toLongOrNull()
                    val count = parts[1].toIntOrNull()
                    if (id != null && count != null && count > 0) id to count else null
                } else null
            }
            .toMap()
    }

    private fun encodeLongMap(map: Map<Long, Long>): String =
        map.entries.joinToString(",") { "${it.key}:${it.value}" }

    private fun decodeLongMap(raw: String): Map<Long, Long> {
        if (raw.isBlank()) return emptyMap()
        return raw.split(",")
            .mapNotNull { entry ->
                val parts = entry.split(":")
                if (parts.size == 2) {
                    val id = parts[0].toLongOrNull()
                    val value = parts[1].toLongOrNull()
                    if (id != null && value != null && value > 0L) id to value else null
                } else null
            }
            .toMap()
    }

    private companion object {
        const val KEY_MIN_SURAH = "min_hafalan_surah"
        const val KEY_MAX_SURAH = "max_hafalan_surah"
        const val KEY_AUTO_ADVANCE = "auto_advance_playlist"
        const val KEY_SEQUENTIAL_LOCK_ENABLED = "sequential_lock_enabled"
        const val KEY_KEEP_SCREEN_ON = "keep_screen_on_driving"
        const val KEY_COMPLETED_AUDIO_IDS = "completed_audio_ids"
        const val KEY_AUDIO_PLAY_COUNTS = "audio_play_counts"
        const val KEY_QURAN_CYCLE_COUNT = "quran_cycle_count"
        const val KEY_MUTUN_CYCLE_COUNT = "mutun_cycle_count"
        const val KEY_LAST_ACTIVE_AUDIO_ID = "last_active_audio_id"
        const val KEY_AUDIO_POSITIONS_MS = "audio_positions_ms"
        const val KEY_BELAJAR_MUTUN_PROGRESS = "belajar_mutun_progress"
        const val KEY_SYNC_ENDPOINT_URL = "sync_endpoint_url"
        const val KEY_SYNC_API_TOKEN = "sync_api_token"
        const val KEY_SYNC_AUTO_ENABLED = "sync_auto_enabled"
        const val KEY_SYNC_LAST_AT = "sync_last_at"
        const val KEY_AUTH_SESSION_TOKEN = "auth_session_token"
        const val KEY_AUTH_USERNAME = "auth_username"
    }
}
