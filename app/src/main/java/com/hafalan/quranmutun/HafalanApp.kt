package com.hafalan.quranmutun

import android.app.Application
import com.hafalan.quranmutun.data.local.AppDatabase
import com.hafalan.quranmutun.data.local.UserPreferences
import com.hafalan.quranmutun.data.model.BelajarMutunMatan
import com.hafalan.quranmutun.data.repository.HafalanRepository
import com.hafalan.quranmutun.data.seed.BelajarMutunCatalog
import com.hafalan.quranmutun.data.sync.CloudSyncManager
import com.hafalan.quranmutun.data.update.AppUpdateManager
import com.hafalan.quranmutun.player.AudioPlayerManager
import com.hafalan.quranmutun.player.SequentialLockPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class HafalanApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val userPreferences: UserPreferences by lazy { UserPreferences(this) }
    val repository: HafalanRepository by lazy { HafalanRepository(database) }
    val cloudSyncManager: CloudSyncManager by lazy {
        CloudSyncManager(
            repository = repository,
            userPreferences = userPreferences,
            scope = appScope
        )
    }
    val belajarMutunMatans: List<BelajarMutunMatan> by lazy {
        runCatching { BelajarMutunCatalog.loadFromAssets(this) }.getOrDefault(emptyList())
    }
    val appUpdateManager: AppUpdateManager by lazy { AppUpdateManager(this) }
    val audioPlayerManager: AudioPlayerManager by lazy {
        AudioPlayerManager(
            context = this,
            completedAudioIdsProvider = { userPreferences.state.value.completedAudioIds },
            sequentialLockEnabledProvider = { userPreferences.state.value.sequentialLockEnabled },
            savedPositionProvider = { audioId -> userPreferences.getSavedPositionMs(audioId) },
            onSavePosition = { audioId, posMs ->
                userPreferences.saveAudioPosition(audioId, posMs)
                cloudSyncManager.scheduleAutoSync(delayMs = 5_000L)
            },
            onClearPosition = { audioId ->
                userPreferences.clearAudioPosition(audioId)
                cloudSyncManager.scheduleAutoSync(delayMs = 2_500L)
            },
            onAudioPlayFinished = { audioId ->
                if (BelajarMutunCatalog.isBelajarMutunAudioId(audioId)) {
                    val found = BelajarMutunCatalog.findKitabAndBabByAudioId(belajarMutunMatans, audioId)
                    if (found != null) {
                        userPreferences.incrementBelajarMutunBabPlayCount(found.second.id)
                    }
                } else {
                    userPreferences.incrementAudioPlayCount(audioId)
                }
                cloudSyncManager.scheduleAutoSync()
            },
            onAudioSequenceCompleted = { audio ->
                if (BelajarMutunCatalog.isBelajarMutunAudioId(audio.id)) {
                    return@AudioPlayerManager
                }
                val prefsBefore = userPreferences.state.value
                val completedBefore = prefsBefore.completedAudioIds
                userPreferences.markAudioCompleted(audio.id)

                appScope.launch {
                    val allAudios = database.driveAudioDao().getAllOnce()
                    val ordered = SequentialLockPolicy.orderedPlaylistForCategory(
                        allAudios = allAudios,
                        targetType = audio.targetType,
                        minHafalanSurah = prefsBefore.minHafalanSurah,
                        maxHafalanSurah = prefsBefore.maxHafalanSurah
                    )
                    if (SequentialLockPolicy.shouldIncrementCycleOnCompletion(
                            orderedPlaylist = ordered,
                            completedBefore = completedBefore,
                            justCompletedAudioId = audio.id
                        )
                    ) {
                        userPreferences.incrementCycleCount(audio.targetType)
                    }
                    cloudSyncManager.scheduleAutoSync()
                }
            }
        )
    }

    override fun onTerminate() {
        super.onTerminate()
        audioPlayerManager.release()
    }
}
