package com.hafalan.quranmutun.ui.viewmodel

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.hafalan.quranmutun.BuildConfig
import com.hafalan.quranmutun.data.drive.DriveFolderFetcher
import com.hafalan.quranmutun.data.drive.DriveUrlParseResult
import com.hafalan.quranmutun.data.drive.FolderFetchResult
import com.hafalan.quranmutun.data.drive.GoogleDriveLinkParser
import com.hafalan.quranmutun.data.drive.ParsedDriveFile
import com.hafalan.quranmutun.data.drive.SurahFilenameMatcher
import com.hafalan.quranmutun.data.local.DriveAudioEntity
import com.hafalan.quranmutun.data.local.ListeningPreferences
import com.hafalan.quranmutun.data.local.MutunItemEntity
import com.hafalan.quranmutun.data.local.MutunSectionEntity
import com.hafalan.quranmutun.data.local.SurahProgressEntity
import com.hafalan.quranmutun.data.local.SyncPreferences
import com.hafalan.quranmutun.data.local.UserPreferences
import com.hafalan.quranmutun.data.model.AudioTargetType
import com.hafalan.quranmutun.data.model.BelajarMutunBab
import com.hafalan.quranmutun.data.model.BelajarMutunKitab
import com.hafalan.quranmutun.data.model.BelajarMutunMatan
import com.hafalan.quranmutun.data.model.LoopMode
import com.hafalan.quranmutun.data.model.MemorizationStatus
import com.hafalan.quranmutun.data.repository.HafalanRepository
import com.hafalan.quranmutun.data.seed.BelajarMutunCatalog
import com.hafalan.quranmutun.data.sync.AuthChangePasswordResult
import com.hafalan.quranmutun.data.sync.AuthLoginResult
import com.hafalan.quranmutun.data.sync.AuthStatusResult
import com.hafalan.quranmutun.data.sync.CloudSyncManager
import com.hafalan.quranmutun.data.sync.SyncPingResult
import com.hafalan.quranmutun.data.sync.SyncPullResult
import com.hafalan.quranmutun.data.sync.SyncPushResult
import com.hafalan.quranmutun.data.update.AppUpdateInfo
import com.hafalan.quranmutun.data.update.AppUpdateManager
import com.hafalan.quranmutun.data.update.UpdateCheckResult
import com.hafalan.quranmutun.player.AudioPlayerManager
import com.hafalan.quranmutun.player.AudioPlayerState
import com.hafalan.quranmutun.player.PlaybackProgressState
import com.hafalan.quranmutun.player.SequentialLockPolicy
import com.hafalan.quranmutun.ui.state.DashboardSummary
import com.hafalan.quranmutun.ui.state.ProgressSummaryCalculator
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class MainUiState(
    val isLoading: Boolean = true,
    val surahs: List<SurahProgressEntity> = emptyList(),
    val mutunItems: List<MutunItemEntity> = emptyList(),
    val sectionsByMutunId: Map<Long, List<MutunSectionEntity>> = emptyMap(),
    val audios: List<DriveAudioEntity> = emptyList(),
    val belajarMutunMatans: List<BelajarMutunMatan> = emptyList(),
    val summary: DashboardSummary = ProgressSummaryCalculator.calculate(emptyList(), emptyList()),
    val listeningPrefs: ListeningPreferences = ListeningPreferences(),
    val isFetchingFolder: Boolean = false
)

data class SyncUiState(
    val prefs: SyncPreferences = SyncPreferences(),
    val isSyncing: Boolean = false,
    val statusMessage: String? = null
)

data class AuthUiState(
    val isLoggedIn: Boolean = false,
    val username: String = "",
    val isCheckingServer: Boolean = false,
    val isSubmitting: Boolean = false,
    val hasExistingAccount: Boolean? = null,
    val errorMessage: String? = null
)

data class AppUpdateUiState(
    val currentVersionName: String = BuildConfig.VERSION_NAME,
    val currentVersionCode: Int = BuildConfig.VERSION_CODE,
    val isChecking: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadProgressPct: Int = 0,
    val availableUpdate: AppUpdateInfo? = null,
    val showDialog: Boolean = false,
    val downloadedApkFile: File? = null,
    val needsInstallPermission: Boolean = false,
    val statusText: String? = null
)

class MainViewModel(
    private val repository: HafalanRepository,
    private val playerManager: AudioPlayerManager,
    private val userPreferences: UserPreferences,
    private val cloudSyncManager: CloudSyncManager,
    private val appUpdateManager: AppUpdateManager,
    private val belajarMutunMatans: List<BelajarMutunMatan>
) : ViewModel() {

    private val _isInitialized = MutableStateFlow(false)
    private val _isFetchingFolder = MutableStateFlow(false)
    private val _authFormState = MutableStateFlow(AuthUiState())
    private val _updateUiState = MutableStateFlow(AppUpdateUiState())
    val updateUiState: StateFlow<AppUpdateUiState> = _updateUiState

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage = _toastMessage.asSharedFlow()

    private val _installIntentEvents = MutableSharedFlow<Intent>(extraBufferCapacity = 2)
    val installIntentEvents = _installIntentEvents.asSharedFlow()

    val audioState: StateFlow<AudioPlayerState> = playerManager.state
    val audioProgressState: StateFlow<PlaybackProgressState> = playerManager.progressState

    val authUiState: StateFlow<AuthUiState> = combine(
        userPreferences.syncState,
        _authFormState
    ) { syncPrefs, form ->
        form.copy(
            isLoggedIn = syncPrefs.isLoggedIn,
            username = syncPrefs.loggedInUsername
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AuthUiState(
            isLoggedIn = userPreferences.syncState.value.isLoggedIn,
            username = userPreferences.syncState.value.loggedInUsername
        )
    )

    val syncUiState: StateFlow<SyncUiState> = combine(
        userPreferences.syncState,
        cloudSyncManager.isSyncing,
        cloudSyncManager.lastStatusMessage
    ) { prefs, isSyncing, statusMsg ->
        SyncUiState(
            prefs = prefs,
            isSyncing = isSyncing,
            statusMessage = statusMsg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SyncUiState()
    )

    val uiState: StateFlow<MainUiState> = combine(
        repository.observeSurahs(),
        repository.observeMutunItems(),
        repository.observeAllMutunSections(),
        repository.observeAudios(),
        userPreferences.state,
        _isInitialized,
        _isFetchingFolder
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val surahs = values[0] as List<SurahProgressEntity>
        @Suppress("UNCHECKED_CAST")
        val mutun = values[1] as List<MutunItemEntity>
        @Suppress("UNCHECKED_CAST")
        val sections = values[2] as List<MutunSectionEntity>
        @Suppress("UNCHECKED_CAST")
        val audios = values[3] as List<DriveAudioEntity>
        val prefs = values[4] as ListeningPreferences
        val initialized = values[5] as Boolean
        val fetchingFolder = values[6] as Boolean

        MainUiState(
            isLoading = !initialized,
            surahs = surahs,
            mutunItems = mutun,
            sectionsByMutunId = sections.groupBy { it.mutunId },
            audios = audios,
            belajarMutunMatans = belajarMutunMatans,
            summary = ProgressSummaryCalculator.calculate(surahs, mutun),
            listeningPrefs = prefs,
            isFetchingFolder = fetchingFolder
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(belajarMutunMatans = belajarMutunMatans)
    )

    init {
        playerManager.setAutoAdvancePlaylist(userPreferences.state.value.autoAdvancePlaylist)
        viewModelScope.launch {
            repository.initialize()
            val prefs = userPreferences.state.value
            val lastId = prefs.lastActiveAudioId
            if (lastId != null) {
                if (BelajarMutunCatalog.isBelajarMutunAudioId(lastId)) {
                    val found = BelajarMutunCatalog.findKitabAndBabByAudioId(belajarMutunMatans, lastId)
                    if (found != null) {
                        val (kitab, bab) = found
                        val playlist = kitab.babs.map { it.toDriveAudioEntity(kitab.arabicTitle) }
                        val lastAudio = playlist.find { it.id == bab.stableAudioId }
                        if (lastAudio != null) {
                            val savedPos = userPreferences.getSavedPositionMs(lastId)
                            playerManager.restorePausedSessionIfIdle(
                                audio = lastAudio,
                                playlist = playlist,
                                savedPositionMs = savedPos,
                                isFreeStudySession = true,
                                autoAdvanceOverride = prefs.belajarMutunProgress.autoAdvanceBab
                            )
                        }
                    }
                } else {
                    val allAudios = repository.observeAudios().first()
                    val lastAudio = allAudios.find { it.id == lastId }
                    if (lastAudio != null) {
                        val playlist = SequentialLockPolicy.orderedPlaylistForCategory(
                            allAudios = allAudios,
                            targetType = lastAudio.targetType,
                            minHafalanSurah = prefs.minHafalanSurah,
                            maxHafalanSurah = prefs.maxHafalanSurah
                        ).ifEmpty { listOf(lastAudio) }
                        val savedPos = userPreferences.getSavedPositionMs(lastId)
                        playerManager.restorePausedSessionIfIdle(lastAudio, playlist, savedPos)
                    }
                }
            }
            _isInitialized.value = true
            val bootstrapToast = cloudSyncManager.bootstrapInitialSync()
            if (bootstrapToast != null) {
                _toastMessage.tryEmit(bootstrapToast)
            } else {
                val remoteToast = cloudSyncManager.syncFromCloudIfNewer()
                if (remoteToast != null) {
                    val syncedPrefs = userPreferences.state.value
                    val syncedLastId = syncedPrefs.lastActiveAudioId
                    if (syncedLastId != null && !playerManager.state.value.isPlaying) {
                        val allAudios = repository.observeAudios().first()
                        val lastAudio = allAudios.find { it.id == syncedLastId }
                        if (lastAudio != null) {
                            val playlist = SequentialLockPolicy.orderedPlaylistForCategory(
                                allAudios = allAudios,
                                targetType = lastAudio.targetType,
                                minHafalanSurah = syncedPrefs.minHafalanSurah,
                                maxHafalanSurah = syncedPrefs.maxHafalanSurah
                            ).ifEmpty { listOf(lastAudio) }
                            val savedPos = userPreferences.getSavedPositionMs(syncedLastId)
                            playerManager.restorePausedSessionIfIdle(lastAudio, playlist, savedPos)
                        }
                    }
                    _toastMessage.tryEmit(remoteToast)
                }
            }
            checkForAppUpdate(silent = true)
        }
    }

    fun setHafalanRange(minSurah: Int, maxSurah: Int) {
        userPreferences.setHafalanRange(minSurah, maxSurah)
        cloudSyncManager.scheduleAutoSync()
        _toastMessage.tryEmit("Target hafalan diperbarui (Surah $minSurah–$maxSurah)")
    }

    fun setAutoAdvancePlaylist(enabled: Boolean) {
        userPreferences.setAutoAdvancePlaylist(enabled)
        playerManager.setAutoAdvancePlaylist(enabled)
        cloudSyncManager.scheduleAutoSync()
    }

    fun setSequentialLockEnabled(enabled: Boolean) {
        userPreferences.setSequentialLockEnabled(enabled)
        cloudSyncManager.scheduleAutoSync()
        _toastMessage.tryEmit(
            if (enabled) {
                "Muraja'ah berurutan diaktifkan"
            } else {
                "Mode bebas aktif: bisa langsung loncat ke surah/mutun mana saja"
            }
        )
    }

    fun setKeepScreenOnInDrivingMode(enabled: Boolean) {
        userPreferences.setKeepScreenOnInDrivingMode(enabled)
        cloudSyncManager.scheduleAutoSync()
    }

    fun updateSurahProgress(
        surah: SurahProgressEntity,
        memorizedVerses: Int,
        status: MemorizationStatus,
        notes: String
    ) {
        viewModelScope.launch {
            val clamped = memorizedVerses.coerceIn(0, surah.totalVerses)
            val normalizedStatus = when {
                clamped == surah.totalVerses && status == MemorizationStatus.NOT_STARTED -> MemorizationStatus.MUTQIN
                clamped > 0 && status == MemorizationStatus.NOT_STARTED -> MemorizationStatus.MEMORIZING
                else -> status
            }
            repository.updateSurah(
                surah.copy(
                    memorizedVerses = clamped,
                    status = normalizedStatus,
                    notes = notes.trim(),
                    lastReviewedAt = if (clamped > 0 && surah.lastReviewedAt == null) {
                        System.currentTimeMillis()
                    } else {
                        surah.lastReviewedAt
                    }
                )
            )
            cloudSyncManager.scheduleAutoSync()
            _toastMessage.tryEmit("Progres ${surah.nameLatin} disimpan")
        }
    }

    fun markSurahReviewedToday(surah: SurahProgressEntity) {
        viewModelScope.launch {
            repository.markSurahReviewedToday(surah)
            cloudSyncManager.scheduleAutoSync()
            _toastMessage.tryEmit("Muraja'ah ${surah.nameLatin} tercatat")
        }
    }

    fun addMutun(
        title: String,
        author: String,
        category: String,
        unitLabel: String,
        totalUnits: Int,
        sectionNamesRaw: String
    ) {
        if (title.isBlank()) {
            _toastMessage.tryEmit("Nama kitab mutun wajib diisi")
            return
        }
        viewModelScope.launch {
            val sections = sectionNamesRaw
                .lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toList()
            val safeUnits = totalUnits.coerceAtLeast(1)
            repository.addMutun(
                item = MutunItemEntity(
                    title = title.trim(),
                    author = author.trim(),
                    category = category.trim().ifEmpty { "Umum" },
                    unitLabel = unitLabel.trim().ifEmpty { "Bait" },
                    totalUnits = safeUnits
                ),
                sectionTitles = sections
            )
            cloudSyncManager.scheduleAutoSync()
            _toastMessage.tryEmit("Kitab \"$title\" ditambahkan")
        }
    }

    fun updateMutunProgress(
        item: MutunItemEntity,
        memorizedUnits: Int,
        status: MemorizationStatus,
        notes: String
    ) {
        viewModelScope.launch {
            val clamped = memorizedUnits.coerceIn(0, item.totalUnits)
            val normalizedStatus = when {
                clamped == item.totalUnits && status == MemorizationStatus.NOT_STARTED -> MemorizationStatus.MUTQIN
                clamped > 0 && status == MemorizationStatus.NOT_STARTED -> MemorizationStatus.MEMORIZING
                else -> status
            }
            repository.updateMutun(
                item.copy(
                    memorizedUnits = clamped,
                    status = normalizedStatus,
                    notes = notes.trim(),
                    lastReviewedAt = if (clamped > 0 && item.lastReviewedAt == null) {
                        System.currentTimeMillis()
                    } else {
                        item.lastReviewedAt
                    }
                )
            )
            cloudSyncManager.scheduleAutoSync()
            _toastMessage.tryEmit("Progres ${item.title} disimpan")
        }
    }

    fun markMutunReviewedToday(item: MutunItemEntity) {
        viewModelScope.launch {
            repository.markMutunReviewedToday(item)
            cloudSyncManager.scheduleAutoSync()
            _toastMessage.tryEmit("Muraja'ah ${item.title} tercatat")
        }
    }

    fun updateMutunDetails(
        item: MutunItemEntity,
        title: String,
        category: String,
        author: String
    ) {
        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty()) {
            _toastMessage.tryEmit("Judul mutun tidak boleh kosong")
            return
        }
        viewModelScope.launch {
            repository.updateMutun(
                item.copy(
                    title = trimmedTitle,
                    category = category.trim().ifEmpty { "Umum" },
                    author = author.trim()
                )
            )
            cloudSyncManager.scheduleAutoSync()
            _toastMessage.tryEmit("Judul mutun diubah menjadi \"$trimmedTitle\"")
        }
    }

    fun deleteMutun(item: MutunItemEntity) {
        viewModelScope.launch {
            repository.deleteMutun(item)
            cloudSyncManager.scheduleAutoSync()
            _toastMessage.tryEmit("${item.title} dihapus")
        }
    }

    fun addMutunSection(mutunId: Long, nextOrderIndex: Int, title: String, unitRangeLabel: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.addMutunSection(mutunId, nextOrderIndex, title, unitRangeLabel)
            cloudSyncManager.scheduleAutoSync()
        }
    }

    fun toggleMutunSection(section: MutunSectionEntity) {
        viewModelScope.launch {
            repository.toggleMutunSection(section)
            cloudSyncManager.scheduleAutoSync()
        }
    }

    fun deleteMutunSection(section: MutunSectionEntity) {
        viewModelScope.launch {
            repository.deleteMutunSection(section)
            cloudSyncManager.scheduleAutoSync()
        }
    }

    fun addSingleOrBatchDriveLinks(
        rawInput: String,
        defaultTitle: String,
        reciterOrSource: String,
        targetType: AudioTargetType,
        surahNumber: Int?,
        mutunId: Long?,
        onDone: (Boolean) -> Unit
    ) {
        val parsedResults = GoogleDriveLinkParser.parseBatchLines(rawInput)
        if (parsedResults.isEmpty()) {
            _toastMessage.tryEmit("Tempelkan minimal satu link Google Drive")
            onDone(false)
            return
        }

        val folderResult = parsedResults.filterIsInstance<DriveUrlParseResult.Folder>().firstOrNull()
        if (folderResult != null && parsedResults.size == 1) {
            fetchAndSaveDriveFolder(
                folderId = folderResult.folderId,
                reciterOrSource = reciterOrSource,
                targetType = targetType,
                surahNumber = surahNumber,
                mutunId = mutunId,
                onDone = onDone
            )
            return
        }

        val validFiles = parsedResults.filterIsInstance<DriveUrlParseResult.File>().map { it.parsed }
        if (validFiles.isEmpty()) {
            val firstError = parsedResults.filterIsInstance<DriveUrlParseResult.Invalid>().firstOrNull()?.reason
            _toastMessage.tryEmit(firstError ?: "Link Google Drive tidak valid")
            onDone(false)
            return
        }

        viewModelScope.launch {
            saveParsedDriveFiles(
                files = validFiles,
                defaultTitle = defaultTitle,
                reciterOrSource = reciterOrSource,
                targetType = targetType,
                surahNumber = surahNumber,
                mutunId = mutunId
            )
            onDone(true)
        }
    }

    fun importDriveFolder(
        folderInput: String,
        reciterOrSource: String,
        targetType: AudioTargetType,
        surahNumber: Int?,
        mutunId: Long?,
        onDone: (Boolean) -> Unit
    ) {
        when (val parsed = GoogleDriveLinkParser.parseSingle(folderInput)) {
            is DriveUrlParseResult.Folder -> {
                fetchAndSaveDriveFolder(
                    folderId = parsed.folderId,
                    reciterOrSource = reciterOrSource,
                    targetType = targetType,
                    surahNumber = surahNumber,
                    mutunId = mutunId,
                    onDone = onDone
                )
            }
            is DriveUrlParseResult.File -> {
                viewModelScope.launch {
                    saveParsedDriveFiles(
                        files = listOf(parsed.parsed),
                        defaultTitle = "",
                        reciterOrSource = reciterOrSource,
                        targetType = targetType,
                        surahNumber = surahNumber,
                        mutunId = mutunId
                    )
                    onDone(true)
                }
            }
            is DriveUrlParseResult.Invalid -> {
                _toastMessage.tryEmit(parsed.reason)
                onDone(false)
            }
        }
    }

    private fun fetchAndSaveDriveFolder(
        folderId: String,
        reciterOrSource: String,
        targetType: AudioTargetType,
        surahNumber: Int?,
        mutunId: Long?,
        onDone: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            _isFetchingFolder.value = true
            val result = DriveFolderFetcher.fetchPublicFolder(folderId)
            _isFetchingFolder.value = false
            when (result) {
                is FolderFetchResult.Success -> {
                    saveParsedDriveFiles(
                        files = result.files,
                        defaultTitle = "",
                        reciterOrSource = reciterOrSource,
                        targetType = targetType,
                        surahNumber = surahNumber,
                        mutunId = mutunId
                    )
                    onDone(true)
                }
                is FolderFetchResult.Error -> {
                    _toastMessage.tryEmit(result.message)
                    onDone(false)
                }
            }
        }
    }

    private suspend fun saveParsedDriveFiles(
        files: List<ParsedDriveFile>,
        defaultTitle: String,
        reciterOrSource: String,
        targetType: AudioTargetType,
        surahNumber: Int?,
        mutunId: Long?
    ) {
        val now = System.currentTimeMillis()
        val entities = files.mapIndexed { idx, file ->
            val resolvedTitle = file.suggestedTitle?.takeIf { it.isNotBlank() }
                ?: defaultTitle.trim().takeIf { it.isNotBlank() }
                    ?.let { if (files.size > 1) "$it (${idx + 1})" else it }
                ?: "Audio Drive #${idx + 1}"
            val autoSurah = if (targetType == AudioTargetType.QURAN && surahNumber == null) {
                SurahFilenameMatcher.detectSurahNumber(resolvedTitle)
            } else {
                surahNumber
            }
            DriveAudioEntity(
                title = resolvedTitle,
                reciterOrSource = reciterOrSource.trim(),
                originalUrl = file.originalUrl,
                driveFileId = file.fileId,
                streamUrl = file.streamUrl,
                targetType = targetType,
                surahNumber = if (targetType == AudioTargetType.QURAN) autoSurah else null,
                mutunId = if (targetType == AudioTargetType.MUTUN) mutunId else null,
                createdAt = now + idx
            )
        }
        repository.addAudios(entities)
        cloudSyncManager.scheduleAutoSync()
        _toastMessage.tryEmit("${entities.size} audio Google Drive ditambahkan")
    }

    fun updateAudioLink(audio: DriveAudioEntity) {
        viewModelScope.launch {
            repository.updateAudio(audio)
            cloudSyncManager.scheduleAutoSync()
            _toastMessage.tryEmit("Audio diperbarui")
        }
    }

    fun deleteAudio(audio: DriveAudioEntity) {
        viewModelScope.launch {
            if (playerManager.state.value.currentAudio?.id == audio.id) {
                playerManager.stopAndDismiss()
            }
            userPreferences.clearLastActiveAudioIfMatches(audio.id)
            repository.deleteAudio(audio)
            cloudSyncManager.scheduleAutoSync()
            _toastMessage.tryEmit("Audio dihapus")
        }
    }

    fun persistPlaybackPosition() {
        playerManager.persistCurrentPositionNow()
        cloudSyncManager.scheduleAutoSync()
    }

    fun playAudio(audio: DriveAudioEntity, playlistHint: List<DriveAudioEntity> = uiState.value.audios) {
        val state = uiState.value
        val prefs = state.listeningPrefs
        val canonicalPlaylist = SequentialLockPolicy.orderedPlaylistForCategory(
            allAudios = state.audios,
            targetType = audio.targetType,
            minHafalanSurah = prefs.minHafalanSurah,
            maxHafalanSurah = prefs.maxHafalanSurah
        ).ifEmpty { playlistHint }

        val targetIndex = canonicalPlaylist.indexOfFirst { it.id == audio.id }
        if (targetIndex < 0) {
            if (!prefs.sequentialLockEnabled) {
                val unrestrictedPlaylist = SequentialLockPolicy.orderedPlaylistForCategory(
                    allAudios = state.audios,
                    targetType = audio.targetType,
                    minHafalanSurah = 1,
                    maxHafalanSurah = 114
                ).ifEmpty { playlistHint.ifEmpty { listOf(audio) } }
                playerManager.playAudio(audio, unrestrictedPlaylist)
                return
            }
            _toastMessage.tryEmit("Audio berada di luar rentang target hafalan Anda")
            return
        }

        if (!SequentialLockPolicy.isUnlocked(
                canonicalPlaylist,
                targetIndex,
                prefs.completedAudioIds,
                prefs.sequentialLockEnabled
            )
        ) {
            val blockingTitle = canonicalPlaylist[targetIndex - 1].title
            _toastMessage.tryEmit("Terkunci: selesaikan \"$blockingTitle\" sampai tuntas dulu")
            return
        }

        playerManager.playAudio(audio, canonicalPlaylist)
    }

    fun playOrderedCategory(targetType: AudioTargetType) {
        val state = uiState.value
        val prefs = state.listeningPrefs
        val canonicalPlaylist = SequentialLockPolicy.orderedPlaylistForCategory(
            allAudios = state.audios,
            targetType = targetType,
            minHafalanSurah = prefs.minHafalanSurah,
            maxHafalanSurah = prefs.maxHafalanSurah
        )
        if (canonicalPlaylist.isEmpty()) {
            _toastMessage.tryEmit("Belum ada audio di daftar putar ${targetType.labelId}")
            return
        }
        val nextIdx = SequentialLockPolicy.firstPendingIndex(canonicalPlaylist, prefs.completedAudioIds)
        playerManager.playAudio(canonicalPlaylist[nextIdx], canonicalPlaylist)
    }

    fun resetSequenceProgress(targetType: AudioTargetType) {
        val state = uiState.value
        val prefs = state.listeningPrefs
        val canonicalPlaylist = SequentialLockPolicy.orderedPlaylistForCategory(
            allAudios = state.audios,
            targetType = targetType,
            minHafalanSurah = prefs.minHafalanSurah,
            maxHafalanSurah = prefs.maxHafalanSurah
        )
        userPreferences.resetCompletedAudios(canonicalPlaylist.map { it.id })
        cloudSyncManager.scheduleAutoSync()
        _toastMessage.tryEmit("Urutan ${targetType.labelId} dikunci ulang dari awal")
    }

    fun resetRepetitionStats() {
        userPreferences.resetAllRepetitionStats()
        cloudSyncManager.scheduleAutoSync()
        _toastMessage.tryEmit("Catatan jumlah pengulangan direset")
    }

    fun saveSyncConfig(endpointUrl: String, apiToken: String, autoSyncEnabled: Boolean) {
        cloudSyncManager.saveConfig(endpointUrl, apiToken, autoSyncEnabled)
        _toastMessage.tryEmit("Pengaturan sinkronisasi MySQL disimpan")
    }

    fun testSyncConnection() {
        viewModelScope.launch {
            when (val res = cloudSyncManager.testConnection()) {
                is SyncPingResult.Success ->
                    _toastMessage.tryEmit("Koneksi MySQL berhasil (${res.surahCount} surah, ${res.mutunCount} mutun)")
                is SyncPingResult.Error ->
                    _toastMessage.tryEmit(res.message)
            }
        }
    }

    fun pushProgressToMySql() {
        viewModelScope.launch {
            when (val res = cloudSyncManager.pushNow()) {
                is SyncPushResult.Success ->
                    _toastMessage.tryEmit("Semua progres berhasil disimpan ke MySQL")
                is SyncPushResult.Error ->
                    _toastMessage.tryEmit(res.message)
            }
        }
    }

    fun pullProgressFromMySql() {
        viewModelScope.launch {
            when (val res = cloudSyncManager.pullNow()) {
                is SyncPullResult.Success -> {
                    if (res.hasData) {
                        _toastMessage.tryEmit("Progres berhasil dipulihkan dari MySQL")
                    } else {
                        _toastMessage.tryEmit("Database MySQL masih kosong (belum ada backup)")
                    }
                }
                is SyncPullResult.Error ->
                    _toastMessage.tryEmit(res.message)
            }
        }
    }

    fun checkAuthServerStatus() {
        viewModelScope.launch {
            _authFormState.update { it.copy(isCheckingServer = true, errorMessage = null) }
            when (val res = cloudSyncManager.checkAuthStatus()) {
                is AuthStatusResult.Success -> {
                    _authFormState.update {
                        it.copy(
                            isCheckingServer = false,
                            hasExistingAccount = res.hasAccount,
                            errorMessage = null
                        )
                    }
                }
                is AuthStatusResult.Error -> {
                    _authFormState.update {
                        it.copy(
                            isCheckingServer = false,
                            hasExistingAccount = it.hasExistingAccount ?: true,
                            errorMessage = res.message
                        )
                    }
                }
            }
        }
    }

    fun submitLogin(username: String, password: String) {
        val cleanUser = username.trim()
        if (cleanUser.isEmpty() || password.isEmpty()) {
            _authFormState.update { it.copy(errorMessage = "Username dan password wajib diisi.") }
            return
        }
        viewModelScope.launch {
            _authFormState.update { it.copy(isSubmitting = true, errorMessage = null) }
            when (val res = cloudSyncManager.login(cleanUser, password)) {
                is AuthLoginResult.Success -> {
                    _authFormState.update {
                        it.copy(isSubmitting = false, hasExistingAccount = true, errorMessage = null)
                    }
                    _toastMessage.tryEmit("Selamat datang, ${res.username}")
                    val syncMsg = cloudSyncManager.bootstrapInitialSync()
                    if (syncMsg != null) {
                        _toastMessage.tryEmit(syncMsg)
                    }
                }
                is AuthLoginResult.Error -> {
                    _authFormState.update { it.copy(isSubmitting = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun submitSetupOwner(username: String, password: String, confirmPassword: String) {
        val cleanUser = username.trim()
        if (cleanUser.length < 3) {
            _authFormState.update { it.copy(errorMessage = "Username minimal 3 karakter.") }
            return
        }
        if (password.length < 4) {
            _authFormState.update { it.copy(errorMessage = "Password minimal 4 karakter.") }
            return
        }
        if (password != confirmPassword) {
            _authFormState.update { it.copy(errorMessage = "Konfirmasi password tidak cocok.") }
            return
        }
        viewModelScope.launch {
            _authFormState.update { it.copy(isSubmitting = true, errorMessage = null) }
            when (val res = cloudSyncManager.setupOwnerAccount(cleanUser, password)) {
                is AuthLoginResult.Success -> {
                    _authFormState.update {
                        it.copy(isSubmitting = false, hasExistingAccount = true, errorMessage = null)
                    }
                    _toastMessage.tryEmit("Akun ${res.username} berhasil dibuat")
                    val syncMsg = cloudSyncManager.bootstrapInitialSync()
                    if (syncMsg != null) {
                        _toastMessage.tryEmit(syncMsg)
                    }
                }
                is AuthLoginResult.Error -> {
                    _authFormState.update { it.copy(isSubmitting = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun changePassword(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String,
        onDone: (Boolean) -> Unit
    ) {
        if (currentPassword.isEmpty() || newPassword.length < 4) {
            _toastMessage.tryEmit("Password baru minimal 4 karakter")
            onDone(false)
            return
        }
        if (newPassword != confirmPassword) {
            _toastMessage.tryEmit("Konfirmasi password baru tidak cocok")
            onDone(false)
            return
        }
        viewModelScope.launch {
            when (val res = cloudSyncManager.changePassword(currentPassword, newPassword)) {
                is AuthChangePasswordResult.Success -> {
                    _toastMessage.tryEmit("Password berhasil diperbarui")
                    onDone(true)
                }
                is AuthChangePasswordResult.Error -> {
                    _toastMessage.tryEmit(res.message)
                    onDone(false)
                }
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            cloudSyncManager.logout()
            _authFormState.update {
                it.copy(hasExistingAccount = true, errorMessage = null)
            }
            _toastMessage.tryEmit("Anda telah keluar dari akun")
        }
    }

    fun playBelajarMutunBab(kitab: BelajarMutunKitab, bab: BelajarMutunBab) {
        val playlist = kitab.babs.map { it.toDriveAudioEntity(kitab.arabicTitle) }
        val target = playlist.find { it.id == bab.stableAudioId } ?: return
        val autoAdvanceBab = uiState.value.listeningPrefs.belajarMutunProgress.autoAdvanceBab
        playerManager.playAudio(
            audio = target,
            playlist = playlist,
            isFreeStudySession = true,
            autoAdvanceOverride = autoAdvanceBab
        )
    }

    fun toggleBelajarMutunBabMemorized(babId: String) {
        userPreferences.toggleBelajarMutunBabMemorized(babId)
        cloudSyncManager.scheduleAutoSync()
    }

    fun saveBelajarMutunBabNote(babId: String, note: String) {
        userPreferences.setBelajarMutunBabNote(babId, note)
        cloudSyncManager.scheduleAutoSync()
        _toastMessage.tryEmit("Catatan bab disimpan")
    }

    fun setBelajarMutunArabicFontScale(scale: Float) {
        userPreferences.setBelajarMutunArabicFontScale(scale)
        cloudSyncManager.scheduleAutoSync()
    }

    fun setBelajarMutunAutoAdvanceBab(enabled: Boolean) {
        userPreferences.setBelajarMutunAutoAdvanceBab(enabled)
        playerManager.setAutoAdvanceOverrideIfFreeStudy(enabled)
        cloudSyncManager.scheduleAutoSync()
    }

    fun seekBelajarMutunToBait(kitab: BelajarMutunKitab, bab: BelajarMutunBab, startMs: Long) {
        val currentId = playerManager.state.value.currentAudio?.id
        if (currentId == bab.stableAudioId) {
            playerManager.seekToIfFreeStudy(startMs)
            if (!playerManager.state.value.isPlaying) {
                playerManager.togglePlayPause()
            }
        } else {
            val playlist = kitab.babs.map { it.toDriveAudioEntity(kitab.arabicTitle) }
            val target = playlist.find { it.id == bab.stableAudioId } ?: return
            userPreferences.saveAudioPosition(bab.stableAudioId, startMs.coerceAtLeast(0L))
            val autoAdvanceBab = uiState.value.listeningPrefs.belajarMutunProgress.autoAdvanceBab
            playerManager.playAudio(
                audio = target,
                playlist = playlist,
                isFreeStudySession = true,
                autoAdvanceOverride = autoAdvanceBab
            )
        }
    }

    fun togglePlayPause() = playerManager.togglePlayPause()
    fun setPlaybackSpeed(speed: Float) = playerManager.setPlaybackSpeed(speed)
    fun setLoopMode(loopMode: LoopMode) = playerManager.setLoopMode(loopMode)
    fun cycleLoopMode() = playerManager.cycleLoopMode()
    fun playNextInPlaylist() {
        if (!playerManager.playNextInPlaylist() && !playerManager.state.value.isFreeStudySession) {
            _toastMessage.tryEmit("Selesaikan audio ini dulu untuk membuka urutan berikutnya")
        }
    }

    fun playPreviousInPlaylist() {
        playerManager.playPreviousInPlaylist()
    }

    fun stopPlayer() = playerManager.stopAndDismiss()
    fun clearPlayerError() = playerManager.clearError()

    fun checkForAppUpdate(silent: Boolean = false) {
        if (_updateUiState.value.isChecking || _updateUiState.value.isDownloading) return
        viewModelScope.launch {
            _updateUiState.update {
                it.copy(
                    isChecking = true,
                    statusText = if (silent) it.statusText else "Memeriksa update..."
                )
            }
            when (val res = appUpdateManager.checkForUpdate(BuildConfig.VERSION_CODE)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    _updateUiState.update {
                        it.copy(
                            isChecking = false,
                            availableUpdate = res.info,
                            showDialog = true,
                            statusText = "Update tersedia: v${res.info.versionName}"
                        )
                    }
                }
                is UpdateCheckResult.UpToDate -> {
                    _updateUiState.update {
                        it.copy(
                            isChecking = false,
                            availableUpdate = null,
                            showDialog = false,
                            statusText = "Aplikasi sudah versi terbaru (v${BuildConfig.VERSION_NAME})"
                        )
                    }
                    if (!silent) {
                        _toastMessage.tryEmit("Aplikasi sudah versi terbaru (v${BuildConfig.VERSION_NAME})")
                    }
                }
                is UpdateCheckResult.Error -> {
                    _updateUiState.update {
                        it.copy(
                            isChecking = false,
                            statusText = if (silent) it.statusText else res.message
                        )
                    }
                    if (!silent) {
                        _toastMessage.tryEmit(res.message)
                    }
                }
            }
        }
    }

    fun dismissUpdateDialog() {
        _updateUiState.update { it.copy(showDialog = false) }
    }

    fun openUpdateDialogIfAvailable() {
        if (_updateUiState.value.availableUpdate != null) {
            _updateUiState.update { it.copy(showDialog = true) }
        } else {
            checkForAppUpdate(silent = false)
        }
    }

    fun startUpdateDownloadAndInstall() {
        val current = _updateUiState.value
        val existingFile = current.downloadedApkFile
        if (existingFile != null && existingFile.exists()) {
            triggerInstallOrRequestPermission(existingFile)
            return
        }
        val info = current.availableUpdate ?: return
        if (current.isDownloading) return

        viewModelScope.launch {
            _updateUiState.update {
                it.copy(
                    isDownloading = true,
                    downloadProgressPct = 0,
                    statusText = "Mengunduh v${info.versionName}..."
                )
            }
            val result = appUpdateManager.downloadUpdateApk(info.apkUrl) { pct ->
                _updateUiState.update { it.copy(downloadProgressPct = pct) }
            }
            result.onSuccess { file ->
                _updateUiState.update {
                    it.copy(
                        isDownloading = false,
                        downloadProgressPct = 100,
                        downloadedApkFile = file,
                        statusText = "Unduhan selesai, siap dipasang"
                    )
                }
                triggerInstallOrRequestPermission(file)
            }.onFailure { ex ->
                val msg = "Gagal mengunduh update: ${ex.localizedMessage ?: "coba lagi"}"
                _updateUiState.update {
                    it.copy(isDownloading = false, statusText = msg)
                }
                _toastMessage.tryEmit(msg)
            }
        }
    }

    fun openUnknownSourcesSettings() {
        _installIntentEvents.tryEmit(appUpdateManager.buildUnknownSourcesSettingsIntent())
    }

    fun onResumeCheckInstallPermission() {
        val state = _updateUiState.value
        val file = state.downloadedApkFile ?: return
        if (state.needsInstallPermission && file.exists() && appUpdateManager.canInstallPackages()) {
            _updateUiState.update { it.copy(needsInstallPermission = false) }
            _installIntentEvents.tryEmit(appUpdateManager.buildInstallIntent(file))
        }
    }

    private fun triggerInstallOrRequestPermission(apkFile: File) {
        if (appUpdateManager.canInstallPackages()) {
            _updateUiState.update { it.copy(needsInstallPermission = false) }
            _installIntentEvents.tryEmit(appUpdateManager.buildInstallIntent(apkFile))
        } else {
            _updateUiState.update {
                it.copy(
                    needsInstallPermission = true,
                    showDialog = true,
                    statusText = "Izinkan pemasangan aplikasi dari sumber ini di Pengaturan"
                )
            }
        }
    }

    class Factory(
        private val repository: HafalanRepository,
        private val playerManager: AudioPlayerManager,
        private val userPreferences: UserPreferences,
        private val cloudSyncManager: CloudSyncManager,
        private val appUpdateManager: AppUpdateManager,
        private val belajarMutunMatans: List<BelajarMutunMatan>
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(
                repository,
                playerManager,
                userPreferences,
                cloudSyncManager,
                appUpdateManager,
                belajarMutunMatans
            ) as T
        }
    }
}
