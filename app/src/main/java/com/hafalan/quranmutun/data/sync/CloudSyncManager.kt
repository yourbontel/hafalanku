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
        if (!syncPrefs.autoSyncEnabled || syncPrefs.apiToken.isBlank() || !syncPrefs.isLoggedIn) return
        autoSyncJob?.cancel()
        autoSyncJob = scope.launch {
            delay(delayMs)
            pushInternal(reportToStatus = true)
        }
    }

    suspend fun checkAuthStatus(): AuthStatusResult {
        val syncPrefs = userPreferences.syncState.value
        return MySqlSyncClient.checkAuthStatus(syncPrefs.endpointUrl, syncPrefs.apiToken)
    }

    suspend fun setupOwnerAccount(username: String, password: String): AuthLoginResult = mutex.withLock {
        val syncPrefs = userPreferences.syncState.value
        val result = MySqlSyncClient.setupOwnerAccount(
            endpointUrl = syncPrefs.endpointUrl,
            apiToken = syncPrefs.apiToken,
            username = username,
            password = password,
            deviceLabel = resolveDeviceLabel()
        )
        if (result is AuthLoginResult.Success) {
            userPreferences.setAuthSession(result.username, result.sessionToken)
        }
        result
    }

    suspend fun login(username: String, password: String): AuthLoginResult = mutex.withLock {
        val syncPrefs = userPreferences.syncState.value
        val result = MySqlSyncClient.login(
            endpointUrl = syncPrefs.endpointUrl,
            apiToken = syncPrefs.apiToken,
            username = username,
            password = password,
            deviceLabel = resolveDeviceLabel()
        )
        if (result is AuthLoginResult.Success) {
            userPreferences.setAuthSession(result.username, result.sessionToken)
        }
        result
    }

    suspend fun logout() {
        autoSyncJob?.cancel()
        mutex.withLock {
            val syncPrefs = userPreferences.syncState.value
            if (syncPrefs.sessionToken.isNotBlank()) {
                if (syncPrefs.autoSyncEnabled && syncPrefs.apiToken.isNotBlank()) {
                    val snapshot = repository.buildSyncSnapshot(
                        listeningPrefs = userPreferences.state.value,
                        deviceLabel = resolveDeviceLabel()
                    )
                    val pushRes = MySqlSyncClient.pushSnapshot(
                        endpointUrl = syncPrefs.endpointUrl,
                        apiToken = syncPrefs.apiToken,
                        sessionToken = syncPrefs.sessionToken,
                        snapshot = snapshot
                    )
                    if (pushRes is SyncPushResult.Success) {
                        userPreferences.setLastCloudSyncAt(pushRes.lastSyncedAt)
                    }
                }
                MySqlSyncClient.logout(syncPrefs.endpointUrl, syncPrefs.apiToken, syncPrefs.sessionToken)
            }
            userPreferences.clearAuthSession()
            _lastStatusMessage.value = null
        }
    }

    suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
        newUsername: String = ""
    ): AuthChangePasswordResult = mutex.withLock {
        val syncPrefs = userPreferences.syncState.value
        val res = MySqlSyncClient.changePassword(
            endpointUrl = syncPrefs.endpointUrl,
            apiToken = syncPrefs.apiToken,
            sessionToken = syncPrefs.sessionToken,
            currentPassword = currentPassword,
            newPassword = newPassword,
            newUsername = newUsername
        )
        if (res is AuthChangePasswordResult.Success && res.username.isNotBlank()) {
            userPreferences.setAuthSession(res.username, syncPrefs.sessionToken)
        }
        res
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

    suspend fun syncFromCloudIfNewer(): String? = mutex.withLock {
        val syncPrefs = userPreferences.syncState.value
        if (!syncPrefs.autoSyncEnabled ||
            syncPrefs.apiToken.isBlank() ||
            !syncPrefs.isLoggedIn
        ) {
            return@withLock null
        }

        val pingRes = MySqlSyncClient.ping(syncPrefs.endpointUrl, syncPrefs.apiToken)
        if (pingRes !is SyncPingResult.Success || pingRes.lastSyncedAt <= syncPrefs.lastCloudSyncAt) {
            return@withLock null
        }

        _isSyncing.value = true
        try {
            when (val pullRes = MySqlSyncClient.pullSnapshot(syncPrefs.endpointUrl, syncPrefs.apiToken, syncPrefs.sessionToken)) {
                is SyncPullResult.Success -> {
                    val snapshot = pullRes.snapshot
                    if (pullRes.hasData && snapshot != null) {
                        repository.applySyncSnapshot(snapshot)
                        userPreferences.applySyncedListeningPrefs(snapshot.listeningPrefs)
                        val syncTime = pullRes.lastSyncedAt.takeIf { it > 0L } ?: System.currentTimeMillis()
                        userPreferences.setLastCloudSyncAt(syncTime)
                        val msg = "Posisi & progres terbaru ditarik dari Web/Cloud"
                        _lastStatusMessage.value = msg
                        msg
                    } else {
                        null
                    }
                }
                is SyncPullResult.Error -> {
                    if (pullRes.isUnauthorized) {
                        userPreferences.clearAuthSession()
                    }
                    null
                }
            }
        } finally {
            _isSyncing.value = false
        }
    }

    suspend fun bootstrapInitialSync(): String? = mutex.withLock {
        val syncPrefs = userPreferences.syncState.value
        if (!syncPrefs.autoSyncEnabled ||
            syncPrefs.apiToken.isBlank() ||
            !syncPrefs.isLoggedIn ||
            syncPrefs.lastCloudSyncAt > 0L
        ) {
            return@withLock null
        }

        _isSyncing.value = true
        try {
            when (val pullRes = MySqlSyncClient.pullSnapshot(syncPrefs.endpointUrl, syncPrefs.apiToken, syncPrefs.sessionToken)) {
                is SyncPullResult.Success -> {
                    val snapshot = pullRes.snapshot
                    if (pullRes.hasData && snapshot != null) {
                        val hasLocal = repository.hasLocalUserProgress(userPreferences.state.value)
                        if (!hasLocal) {
                            repository.applySyncSnapshot(snapshot)
                            userPreferences.applySyncedListeningPrefs(snapshot.listeningPrefs)
                            val syncTime = pullRes.lastSyncedAt.takeIf { it > 0L } ?: System.currentTimeMillis()
                            userPreferences.setLastCloudSyncAt(syncTime)
                            val msg = "Progres otomatis dipulihkan dari MySQL"
                            _lastStatusMessage.value = msg
                            msg
                        } else {
                            _lastStatusMessage.value = "Data lokal & MySQL sama-sama ada. Ketuk Simpan ke MySQL atau Pulihkan."
                            null
                        }
                    } else {
                        val initialSnapshot = repository.buildSyncSnapshot(
                            listeningPrefs = userPreferences.state.value,
                            deviceLabel = resolveDeviceLabel()
                        )
                        when (val pushRes = MySqlSyncClient.pushSnapshot(syncPrefs.endpointUrl, syncPrefs.apiToken, syncPrefs.sessionToken, initialSnapshot)) {
                            is SyncPushResult.Success -> {
                                userPreferences.setLastCloudSyncAt(pushRes.lastSyncedAt)
                                val msg = "Terhubung otomatis ke MySQL elmumtaz.web-id.id"
                                _lastStatusMessage.value = msg
                                msg
                            }
                            is SyncPushResult.Error -> {
                                if (pushRes.isUnauthorized) {
                                    userPreferences.clearAuthSession()
                                }
                                _lastStatusMessage.value = pushRes.message
                                null
                            }
                        }
                    }
                }
                is SyncPullResult.Error -> {
                    if (pullRes.isUnauthorized) {
                        userPreferences.clearAuthSession()
                    }
                    _lastStatusMessage.value = pullRes.message
                    null
                }
            }
        } finally {
            _isSyncing.value = false
        }
    }

    suspend fun pullNow(): SyncPullResult = mutex.withLock {
        _isSyncing.value = true
        try {
            val syncPrefs = userPreferences.syncState.value
            val result = MySqlSyncClient.pullSnapshot(syncPrefs.endpointUrl, syncPrefs.apiToken, syncPrefs.sessionToken)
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
                    if (result.isUnauthorized) {
                        userPreferences.clearAuthSession()
                    }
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
                sessionToken = syncPrefs.sessionToken,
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
                    if (result.isUnauthorized) {
                        userPreferences.clearAuthSession()
                    }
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
