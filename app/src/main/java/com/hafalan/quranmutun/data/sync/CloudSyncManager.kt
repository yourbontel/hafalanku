package com.hafalan.quranmutun.data.sync

import android.os.Build
import com.hafalan.quranmutun.data.local.UserPreferences
import com.hafalan.quranmutun.data.repository.HafalanRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class CloudSyncManager(
    private val repository: HafalanRepository,
    private val userPreferences: UserPreferences,
    private val scope: CoroutineScope
) {
    private val mutex = Mutex()
    private var autoSyncJob: Job? = null

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _lastStatusMessage = MutableStateFlow<String?>(null)
    val lastStatusMessage: StateFlow<String?> = _lastStatusMessage.asStateFlow()

    fun saveConfig(endpointUrl: String, apiToken: String, autoSyncEnabled: Boolean) {
        userPreferences.setSyncConfig(endpointUrl, apiToken, autoSyncEnabled)
    }

    fun scheduleAutoSync(delayMs: Long = 2_500L) {
        val syncPrefs = userPreferences.syncState.value
        if (!syncPrefs.autoSyncEnabled || syncPrefs.apiToken.isBlank()) return
        autoSyncJob?.cancel()
        autoSyncJob = scope.launch {
            delay(delayMs)
            pushInternal(reportToStatus = true)
        }
    }

    suspend fun testConnection(): SyncPingResult = mutex.withLock {
        _isSyncing.value = true
        try {
            val syncPrefs = userPreferences.syncState.value
            val result = MySqlSyncClient.ping(syncPrefs.endpointUrl, syncPrefs.apiToken)
            _lastStatusMessage.value = when (result) {
                is SyncPingResult.Success ->
                    "Terhubung ke MySQL (${result.surahCount} surah, ${result.mutunCount} mutun, ${result.audioCount} link audio)"
                is SyncPingResult.Error -> result.message
            }
            result
        } finally {
            _isSyncing.value = false
        }
    }

    suspend fun pushNow(): SyncPushResult = pushInternal(reportToStatus = true)

    suspend fun pullNow(): SyncPullResult = mutex.withLock {
        _isSyncing.value = true
        try {
            val syncPrefs = userPreferences.syncState.value
            val result = MySqlSyncClient.pullSnapshot(syncPrefs.endpointUrl, syncPrefs.apiToken)
            when (result) {
                is SyncPullResult.Success -> {
                    val snapshot = result.snapshot
                    if (!result.hasData || snapshot == null) {
                        _lastStatusMessage.value = "Database MySQL masih kosong (belum ada backup)."
                    } else {
                        repository.applySyncSnapshot(snapshot)
                        userPreferences.applySyncedListeningPrefs(snapshot.listeningPrefs)
                        val syncTime = result.lastSyncedAt.takeIf { it > 0L } ?: System.currentTimeMillis()
                        userPreferences.setLastCloudSyncAt(syncTime)
                        _lastStatusMessage.value = "Data progres berhasil dipulihkan dari MySQL"
                    }
                }
                is SyncPullResult.Error -> {
                    _lastStatusMessage.value = result.message
                }
            }
            result
        } finally {
            _isSyncing.value = false
        }
    }

    private suspend fun pushInternal(reportToStatus: Boolean): SyncPushResult = mutex.withLock {
        _isSyncing.value = true
        try {
            val syncPrefs = userPreferences.syncState.value
            val snapshot = repository.buildSyncSnapshot(
                listeningPrefs = userPreferences.state.value,
                deviceLabel = resolveDeviceLabel()
            )
            val result = MySqlSyncClient.pushSnapshot(
                endpointUrl = syncPrefs.endpointUrl,
                apiToken = syncPrefs.apiToken,
                snapshot = snapshot
            )
            when (result) {
                is SyncPushResult.Success -> {
                    userPreferences.setLastCloudSyncAt(result.lastSyncedAt)
                    if (reportToStatus) {
                        _lastStatusMessage.value = "Progres tersimpan ke MySQL"
                    }
                }
                is SyncPushResult.Error -> {
                    if (reportToStatus) {
                        _lastStatusMessage.value = result.message
                    }
                }
            }
            result
        } finally {
            _isSyncing.value = false
        }
    }

    private fun resolveDeviceLabel(): String {
        val model = Build.MODEL.orEmpty().trim()
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        return listOf(manufacturer, model)
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(" ")
            .ifBlank { "Android" }
            .take(120)
    }
}
