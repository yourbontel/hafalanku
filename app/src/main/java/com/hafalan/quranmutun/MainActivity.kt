package com.hafalan.quranmutun

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hafalan.quranmutun.data.model.AudioTargetType
import com.hafalan.quranmutun.player.SequentialLockPolicy
import com.hafalan.quranmutun.ui.components.AddDriveAudioDialog
import com.hafalan.quranmutun.ui.components.FullAudioPlayerSheet
import com.hafalan.quranmutun.ui.components.MiniAudioPlayerBar
import com.hafalan.quranmutun.ui.screens.AudioLibraryScreen
import com.hafalan.quranmutun.ui.screens.BelajarMutunScreen
import com.hafalan.quranmutun.ui.screens.DrivingModeOverlay
import com.hafalan.quranmutun.ui.screens.ListenScreen
import com.hafalan.quranmutun.ui.screens.LoginScreen
import com.hafalan.quranmutun.ui.screens.TargetHafalanScreen
import com.hafalan.quranmutun.ui.theme.HafalanTheme
import com.hafalan.quranmutun.ui.theme.rememberScreenLayoutClass
import com.hafalan.quranmutun.ui.viewmodel.AppUpdateUiState
import com.hafalan.quranmutun.ui.viewmodel.MainViewModel

private enum class AppTab(val label: String, val title: String, val icon: ImageVector) {
    LISTEN("Dengarkan", "Muraja'ah Berurutan", Icons.Rounded.Headphones),
    BELAJAR_MUTUN("Belajar Mutun", "Belajar Mutun", Icons.Rounded.AutoStories),
    TARGET("Hafalan Saya", "Target Hafalan & Mutun", Icons.Rounded.MenuBook),
    LIBRARY("Pustaka Audio", "Pustaka Audio", Icons.Rounded.CloudQueue)
}

private data class AddAudioDialogConfig(
    val targetType: AudioTargetType = AudioTargetType.QURAN,
    val surahNumber: Int? = null,
    val mutunId: Long? = null,
    val lockTarget: Boolean = false
)

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels {
        val app = application as HafalanApp
        MainViewModel.Factory(
            app.repository,
            app.audioPlayerManager,
            app.userPreferences,
            app.cloudSyncManager,
            app.appUpdateManager,
            app.belajarMutunMatans
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HafalanTheme {
                HafalanRootScreen(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onResumeCheckInstallPermission()
    }

    override fun onPause() {
        super.onPause()
        viewModel.persistPlaybackPosition()
    }

    override fun onStop() {
        super.onStop()
        viewModel.persistPlaybackPosition()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HafalanRootScreen(viewModel: MainViewModel) {
    val authState by viewModel.authUiState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val audioState by viewModel.audioState.collectAsStateWithLifecycle()
    val syncState by viewModel.syncUiState.collectAsStateWithLifecycle()
    val updateState by viewModel.updateUiState.collectAsStateWithLifecycle()
    val layoutClass = rememberScreenLayoutClass()
    val context = LocalContext.current

    var currentTab by remember { mutableStateOf(AppTab.LISTEN) }
    var selectedBelajarMatanId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedBelajarKitabId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedBelajarBabId by rememberSaveable { mutableStateOf<String?>(null) }
    var showFullPlayerSheet by remember { mutableStateOf(false) }
    var showDrivingMode by remember { mutableStateOf(false) }
    var addAudioConfig by remember { mutableStateOf<AddAudioDialogConfig?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.installIntentEvents.collect { intent ->
            runCatching { context.startActivity(intent) }
        }
    }

    LaunchedEffect(authState.isLoggedIn) {
        if (!authState.isLoggedIn) {
            viewModel.checkAuthServerStatus()
        }
    }

    if (updateState.showDialog && updateState.availableUpdate != null) {
        AppUpdateDialog(
            updateState = updateState,
            onDismiss = viewModel::dismissUpdateDialog,
            onDownloadAndInstall = viewModel::startUpdateDownloadAndInstall,
            onOpenPermissionSettings = viewModel::openUnknownSourcesSettings
        )
    }

    if (!authState.isLoggedIn) {
        LoginScreen(
            authState = authState,
            snackbarHostState = snackbarHostState,
            onRetryCheckServer = viewModel::checkAuthServerStatus,
            onLogin = viewModel::submitLogin,
            onSetupOwner = viewModel::submitSetupOwner
        )
        return
    }

    val currentIndexInPlaylist = remember(audioState.currentAudio, audioState.playlist) {
        val id = audioState.currentAudio?.id ?: return@remember -1
        audioState.playlist.indexOfFirst { it.id == id }
    }
    val effectiveSequentialLock = if (audioState.isFreeStudySession) {
        false
    } else {
        uiState.listeningPrefs.sequentialLockEnabled
    }
    val canSkipPrevious = remember(
        audioState.playlist,
        currentIndexInPlaylist,
        uiState.listeningPrefs.completedAudioIds,
        effectiveSequentialLock
    ) {
        SequentialLockPolicy.canGoToPrevious(
            audioState.playlist,
            currentIndexInPlaylist,
            uiState.listeningPrefs.completedAudioIds,
            effectiveSequentialLock
        )
    }
    val canSkipNext = remember(
        audioState.playlist,
        currentIndexInPlaylist,
        uiState.listeningPrefs.completedAudioIds,
        effectiveSequentialLock
    ) {
        SequentialLockPolicy.canAdvanceToNext(
            audioState.playlist,
            currentIndexInPlaylist,
            uiState.listeningPrefs.completedAudioIds,
            effectiveSequentialLock
        )
    }

    val topTitle = if (currentTab == AppTab.LISTEN && !uiState.listeningPrefs.sequentialLockEnabled) {
        "Muraja'ah Bebas"
    } else {
        currentTab.title
    }

    val mainContent: @Composable (Modifier) -> Unit = { scaffoldModifier ->
        Scaffold(
            modifier = scaffoldModifier,
            topBar = {
                TopAppBar(
                    title = { Text(topTitle) },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val isInsideBelajarMutunReader =
                        currentTab == AppTab.BELAJAR_MUTUN &&
                            selectedBelajarMatanId != null &&
                            selectedBelajarKitabId != null &&
                            selectedBelajarBabId != null
                    if (audioState.currentAudio != null && !isInsideBelajarMutunReader) {
                        MiniAudioPlayerBar(
                            state = audioState,
                            progressFlow = viewModel.audioProgressState,
                            onExpand = { showFullPlayerSheet = true },
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onCycleLoop = viewModel::cycleLoopMode,
                            onDismiss = viewModel::stopPlayer,
                            modifier = if (layoutClass.useNavigationRail) {
                                Modifier.widthIn(max = 880.dp)
                            } else {
                                Modifier
                            }
                        )
                    }
                    if (!layoutClass.useNavigationRail) {
                        NavigationBar {
                            AppTab.entries.forEach { tab ->
                                NavigationBarItem(
                                    selected = currentTab == tab,
                                    onClick = { currentTab = tab },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                } else {
                    when (currentTab) {
                        AppTab.LISTEN -> ListenScreen(
                            audios = uiState.audios,
                            surahs = uiState.surahs,
                            mutunItems = uiState.mutunItems,
                            prefs = uiState.listeningPrefs,
                            layoutClass = layoutClass,
                            activeAudioId = audioState.currentAudio?.id,
                            isAudioPlaying = audioState.isPlaying,
                            loopMode = audioState.loopMode,
                            playbackSpeed = audioState.playbackSpeed,
                            onPlayAudio = viewModel::playAudio,
                            onPlayOrderedCategory = viewModel::playOrderedCategory,
                            onResetSequence = viewModel::resetSequenceProgress,
                            onOpenDrivingMode = { showDrivingMode = true },
                            onOpenAddAudio = { addAudioConfig = AddAudioDialogConfig() },
                            onSetAutoAdvance = viewModel::setAutoAdvancePlaylist,
                            onSetSequentialLock = viewModel::setSequentialLockEnabled,
                            onSetLoopMode = viewModel::setLoopMode,
                            onSetSpeed = viewModel::setPlaybackSpeed,
                            onDeleteAudio = viewModel::deleteAudio
                        )

                        AppTab.BELAJAR_MUTUN -> BelajarMutunScreen(
                            matans = uiState.belajarMutunMatans,
                            progress = uiState.listeningPrefs.belajarMutunProgress,
                            layoutClass = layoutClass,
                            audioState = audioState,
                            progressFlow = viewModel.audioProgressState,
                            selectedMatanId = selectedBelajarMatanId,
                            selectedKitabId = selectedBelajarKitabId,
                            selectedBabId = selectedBelajarBabId,
                            onSelectMatan = { matanId ->
                                selectedBelajarMatanId = matanId
                                selectedBelajarKitabId = null
                                selectedBelajarBabId = null
                            },
                            onSelectKitab = { kitabId ->
                                selectedBelajarKitabId = kitabId
                                selectedBelajarBabId = null
                            },
                            onSelectBab = { babId ->
                                selectedBelajarBabId = babId
                            },
                            onPlayBab = viewModel::playBelajarMutunBab,
                            onSeekToBait = viewModel::seekBelajarMutunToBait,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSetLoopMode = viewModel::setLoopMode,
                            onSetSpeed = viewModel::setPlaybackSpeed,
                            onToggleMemorized = viewModel::toggleBelajarMutunBabMemorized,
                            onSaveNote = viewModel::saveBelajarMutunBabNote,
                            onSetArabicFontScale = viewModel::setBelajarMutunArabicFontScale,
                            onSetAutoAdvanceBab = viewModel::setBelajarMutunAutoAdvanceBab,
                            onOpenDrivingMode = { showDrivingMode = true }
                        )

                        AppTab.TARGET -> TargetHafalanScreen(
                            surahs = uiState.surahs,
                            mutunItems = uiState.mutunItems,
                            audios = uiState.audios,
                            prefs = uiState.listeningPrefs,
                            syncState = syncState,
                            updateState = updateState,
                            layoutClass = layoutClass,
                            activeAudioId = audioState.currentAudio?.id,
                            isAudioPlaying = audioState.isPlaying,
                            onSetHafalanRange = viewModel::setHafalanRange,
                            onSetSequentialLock = viewModel::setSequentialLockEnabled,
                            onSaveSyncConfig = viewModel::saveSyncConfig,
                            onTestSyncConnection = viewModel::testSyncConnection,
                            onPushToMySql = viewModel::pushProgressToMySql,
                            onPullFromMySql = viewModel::pullProgressFromMySql,
                            onChangePassword = viewModel::changePassword,
                            onLogout = viewModel::logout,
                            onCheckAppUpdate = { viewModel.openUpdateDialogIfAvailable() },
                            onAddAudioForSurah = { surah ->
                                addAudioConfig = AddAudioDialogConfig(
                                    targetType = AudioTargetType.QURAN,
                                    surahNumber = surah.surahNumber,
                                    lockTarget = true
                                )
                            },
                            onAddAudioForMutun = { mutun ->
                                addAudioConfig = AddAudioDialogConfig(
                                    targetType = AudioTargetType.MUTUN,
                                    mutunId = mutun.id,
                                    lockTarget = true
                                )
                            },
                            onUpdateMutunDetails = viewModel::updateMutunDetails,
                            onAddCustomMutun = { title, category, author ->
                                viewModel.addMutun(
                                    title = title,
                                    author = author,
                                    category = category,
                                    unitLabel = "Bagian",
                                    totalUnits = 1,
                                    sectionNamesRaw = ""
                                )
                            },
                            onDeleteMutun = viewModel::deleteMutun,
                            onResetStats = viewModel::resetRepetitionStats,
                            onPlayAudio = viewModel::playAudio
                        )

                        AppTab.LIBRARY -> AudioLibraryScreen(
                            audios = uiState.audios,
                            surahs = uiState.surahs,
                            mutunItems = uiState.mutunItems,
                            prefs = uiState.listeningPrefs,
                            layoutClass = layoutClass,
                            activeAudioId = audioState.currentAudio?.id,
                            isAudioPlaying = audioState.isPlaying,
                            onOpenAddAudio = { addAudioConfig = AddAudioDialogConfig() },
                            onPlayAudio = viewModel::playAudio,
                            onDeleteAudio = viewModel::deleteAudio
                        )
                    }
                }
            }
        }
    }

    if (layoutClass.useNavigationRail) {
        Row(modifier = Modifier.fillMaxSize()) {
            NavigationRail(
                modifier = Modifier
                    .fillMaxHeight()
                    .statusBarsPadding(),
                containerColor = MaterialTheme.colorScheme.surface,
                header = {
                    Spacer(modifier = Modifier.height(8.dp))
                    FloatingActionButton(
                        onClick = { showDrivingMode = true },
                        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 0.dp),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DirectionsBike,
                            contentDescription = "Mode Motor"
                        )
                    }
                }
            ) {
                Spacer(modifier = Modifier.height(12.dp))
                AppTab.entries.forEach { tab ->
                    NavigationRailItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) }
                    )
                }
            }
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            mainContent(Modifier.weight(1f))
        }
    } else {
        mainContent(Modifier.fillMaxSize())
    }

    if (showFullPlayerSheet && audioState.currentAudio != null) {
        FullAudioPlayerSheet(
            state = audioState,
            progressFlow = viewModel.audioProgressState,
            canSkipPrevious = canSkipPrevious,
            canSkipNext = canSkipNext,
            onDismiss = { showFullPlayerSheet = false },
            onTogglePlayPause = viewModel::togglePlayPause,
            onSetLoopMode = viewModel::setLoopMode,
            onSetSpeed = viewModel::setPlaybackSpeed,
            onPrevious = viewModel::playPreviousInPlaylist,
            onNext = viewModel::playNextInPlaylist
        )
    }

    if (showDrivingMode) {
        DrivingModeOverlay(
            audioState = audioState,
            progressFlow = viewModel.audioProgressState,
            canSkipPrevious = canSkipPrevious,
            canSkipNext = canSkipNext,
            keepScreenOn = uiState.listeningPrefs.keepScreenOnInDrivingMode,
            onToggleKeepScreenOn = viewModel::setKeepScreenOnInDrivingMode,
            onTogglePlayPause = viewModel::togglePlayPause,
            onPrevious = viewModel::playPreviousInPlaylist,
            onNext = viewModel::playNextInPlaylist,
            onCycleLoop = viewModel::cycleLoopMode,
            onDismiss = { showDrivingMode = false }
        )
    }

    addAudioConfig?.let { config ->
        AddDriveAudioDialog(
            surahs = uiState.surahs,
            mutunItems = uiState.mutunItems,
            isFetchingFolder = uiState.isFetchingFolder,
            initialTargetType = config.targetType,
            initialSurahNumber = config.surahNumber,
            initialMutunId = config.mutunId,
            lockTarget = config.lockTarget,
            onDismiss = { addAudioConfig = null },
            onSaveLinks = viewModel::addSingleOrBatchDriveLinks
        )
    }
}

@Composable
private fun AppUpdateDialog(
    updateState: AppUpdateUiState,
    onDismiss: () -> Unit,
    onDownloadAndInstall: () -> Unit,
    onOpenPermissionSettings: () -> Unit
) {
    val info = updateState.availableUpdate ?: return
    AlertDialog(
        onDismissRequest = { if (!updateState.isDownloading) onDismiss() },
        title = { Text("Update Aplikasi Tersedia (v${info.versionName})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Versi saat ini: v${updateState.currentVersionName} → Baru: v${info.versionName}",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (info.releaseNotes.isNotBlank()) {
                    Text(
                        text = info.releaseNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (updateState.isDownloading) {
                    Spacer(modifier = Modifier.height(4.dp))
                    if (updateState.downloadProgressPct >= 0) {
                        LinearProgressIndicator(
                            progress = { updateState.downloadProgressPct / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Mengunduh... ${updateState.downloadProgressPct}%",
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(
                            text = "Mengunduh pembaruan...",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                if (updateState.needsInstallPermission) {
                    Text(
                        text = "APK sudah diunduh. Aktifkan izin \"Izinkan dari sumber ini\" di Pengaturan agar bisa langsung dipasang.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            if (updateState.needsInstallPermission) {
                Button(onClick = onOpenPermissionSettings) {
                    Text("Buka Izin Pasang")
                }
            } else {
                Button(
                    enabled = !updateState.isDownloading,
                    onClick = onDownloadAndInstall
                ) {
                    Text(
                        when {
                            updateState.isDownloading -> "Mengunduh..."
                            updateState.downloadedApkFile != null -> "Pasang Sekarang"
                            else -> "Unduh & Pasang"
                        }
                    )
                }
            }
        },
        dismissButton = {
            if (!updateState.isDownloading) {
                TextButton(onClick = onDismiss) {
                    Text("Nanti")
                }
            }
        }
    )
}
