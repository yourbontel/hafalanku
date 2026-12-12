package com.hafalan.quranmutun.player

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.hafalan.quranmutun.data.drive.GoogleDriveLinkParser
import com.hafalan.quranmutun.data.local.DriveAudioEntity
import com.hafalan.quranmutun.data.model.LoopMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class AudioPlayerState(
    val currentAudio: DriveAudioEntity? = null,
    val playlist: List<DriveAudioEntity> = emptyList(),
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val loopMode: LoopMode = LoopMode.ONCE,
    val currentLoopIteration: Int = 1,
    val autoAdvancePlaylist: Boolean = true,
    val isFreeStudySession: Boolean = false,
    val autoAdvanceOverride: Boolean? = null,
    val errorMessage: String? = null
)

data class PlaybackProgressState(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
)

class AudioPlayerManager(
    context: Context,
    private val completedAudioIdsProvider: () -> Set<Long>,
    private val sequentialLockEnabledProvider: () -> Boolean,
    private val savedPositionProvider: (Long) -> Long,
    private val onSavePosition: (Long, Long) -> Unit,
    private val onClearPosition: (Long) -> Unit,
    private val onAudioPlayFinished: (Long) -> Unit,
    private val onAudioSequenceCompleted: (DriveAudioEntity) -> Unit
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var positionTickerJob: Job? = null

    private var exoPlayer: ExoPlayer? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var pendingPlayRequest: Boolean = false
    private var pendingStartPositionMs: Long = 0L
    private var tickerSaveCounter: Int = 0

    private val _state = MutableStateFlow(AudioPlayerState())
    val state: StateFlow<AudioPlayerState> = _state.asStateFlow()

    private val _progressState = MutableStateFlow(PlaybackProgressState())
    val progressState: StateFlow<PlaybackProgressState> = _progressState.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                startPositionTicker()
            } else {
                stopPositionTicker()
                persistCurrentPositionNow()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val player = exoPlayer ?: return
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    _state.update { it.copy(isBuffering = true, errorMessage = null) }
                }
                Player.STATE_READY -> {
                    val dur = player.duration.takeIf { it != C.TIME_UNSET } ?: 0L
                    _state.update { it.copy(isBuffering = false) }
                    _progressState.value = PlaybackProgressState(
                        positionMs = player.currentPosition.coerceAtLeast(0L),
                        durationMs = dur
                    )
                }
                Player.STATE_ENDED -> {
                    handleTrackEnded()
                }
                Player.STATE_IDLE -> {
                    _state.update { it.copy(isBuffering = false) }
                }
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION &&
                _state.value.loopMode == LoopMode.INFINITE
            ) {
                val currentAudio = _state.value.currentAudio ?: return
                onClearPosition(currentAudio.id)
                onAudioPlayFinished(currentAudio.id)
                onAudioSequenceCompleted(currentAudio)
                _state.update { it.copy(currentLoopIteration = it.currentLoopIteration + 1) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            persistCurrentPositionNow()
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "Audio gagal diputar (${error.errorCodeName}). " +
                        "Pastikan koneksi internet aktif dan akses file Google Drive sudah diset ke 'Siapa saja yang memiliki link'."
                )
            }
        }
    }

    internal fun attachServicePlayer(player: ExoPlayer) {
        exoPlayer?.removeListener(playerListener)
        exoPlayer = player
        player.addListener(playerListener)
        if (pendingPlayRequest) {
            pendingPlayRequest = false
            val startMs = pendingStartPositionMs
            pendingStartPositionMs = 0L
            _state.value.currentAudio?.let { audio ->
                loadAndPlayOnAttachedPlayer(player, audio, startMs)
            }
        }
    }

    internal fun detachServicePlayer() {
        persistCurrentPositionNow()
        stopPositionTicker()
        exoPlayer?.removeListener(playerListener)
        exoPlayer = null
    }

    fun persistCurrentPositionNow() {
        val audio = _state.value.currentAudio ?: return
        val player = exoPlayer
        val pos = if (player != null && player.playbackState != Player.STATE_ENDED) {
            player.currentPosition.coerceAtLeast(0L)
        } else {
            _progressState.value.positionMs.coerceAtLeast(0L)
        }
        if (pos > 0L) {
            onSavePosition(audio.id, pos)
        }
    }

    fun restorePausedSessionIfIdle(
        audio: DriveAudioEntity,
        playlist: List<DriveAudioEntity>,
        savedPositionMs: Long,
        isFreeStudySession: Boolean = false,
        autoAdvanceOverride: Boolean? = null
    ) {
        if (_state.value.currentAudio != null || exoPlayer != null) return
        _state.update {
            it.copy(
                currentAudio = audio,
                playlist = playlist,
                isPlaying = false,
                isBuffering = false,
                currentLoopIteration = 1,
                isFreeStudySession = isFreeStudySession,
                autoAdvanceOverride = autoAdvanceOverride,
                errorMessage = null
            )
        }
        _progressState.value = PlaybackProgressState(
            positionMs = savedPositionMs.coerceAtLeast(0L),
            durationMs = 0L
        )
    }

    private fun ensureServiceConnected() {
        if (exoPlayer != null || controllerFuture != null) return
        val token = SessionToken(appContext, ComponentName(appContext, HafalanPlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    mediaController = future.get()
                }
            },
            ContextCompat.getMainExecutor(appContext)
        )
    }

    fun playAudio(
        audio: DriveAudioEntity,
        playlist: List<DriveAudioEntity> = listOf(audio),
        isFreeStudySession: Boolean = false,
        autoAdvanceOverride: Boolean? = null
    ) {
        val current = _state.value.currentAudio
        if (current?.id == audio.id && current.streamUrl == audio.streamUrl && exoPlayer != null) {
            if (_state.value.errorMessage != null) {
                startNewTrack(audio, playlist, isFreeStudySession, autoAdvanceOverride)
            } else {
                _state.update {
                    it.copy(
                        playlist = playlist,
                        isFreeStudySession = isFreeStudySession,
                        autoAdvanceOverride = autoAdvanceOverride
                    )
                }
                togglePlayPause()
            }
            return
        }
        if (current != null && current.id != audio.id) {
            persistCurrentPositionNow()
        }
        startNewTrack(audio, playlist, isFreeStudySession, autoAdvanceOverride)
    }

    private fun startNewTrack(
        audio: DriveAudioEntity,
        playlist: List<DriveAudioEntity>,
        isFreeStudySession: Boolean = _state.value.isFreeStudySession,
        autoAdvanceOverride: Boolean? = _state.value.autoAdvanceOverride
    ) {
        val resumeMs = savedPositionProvider(audio.id).coerceAtLeast(0L)
        _state.update {
            it.copy(
                currentAudio = audio,
                playlist = playlist,
                isBuffering = true,
                currentLoopIteration = 1,
                isFreeStudySession = isFreeStudySession,
                autoAdvanceOverride = autoAdvanceOverride,
                errorMessage = null
            )
        }
        _progressState.value = PlaybackProgressState(positionMs = resumeMs, durationMs = 0L)
        onSavePosition(audio.id, resumeMs)

        ensureServiceConnected()
        val player = exoPlayer
        if (player != null) {
            loadAndPlayOnAttachedPlayer(player, audio, resumeMs)
        } else {
            pendingStartPositionMs = resumeMs
            pendingPlayRequest = true
        }
    }

    private fun loadAndPlayOnAttachedPlayer(
        player: ExoPlayer,
        audio: DriveAudioEntity,
        startPositionMs: Long
    ) {
        applyLoopToExoPlayer(player, _state.value.loopMode)
        player.setPlaybackParameters(PlaybackParameters(_state.value.playbackSpeed))
        val metadata = MediaMetadata.Builder()
            .setTitle(audio.title)
            .setArtist(audio.reciterOrSource.ifBlank { "Muraja'ah • Google Drive" })
            .build()
        val playableUrl = GoogleDriveLinkParser.normalizePlayableUrl(audio.streamUrl, audio.driveFileId)
        val item = MediaItem.Builder()
            .setMediaId(audio.id.toString())
            .setUri(playableUrl)
            .setMediaMetadata(metadata)
            .build()
        player.setMediaItem(item, startPositionMs.coerceAtLeast(0L))
        player.prepare()
        player.playWhenReady = true
    }

    fun togglePlayPause() {
        val current = _state.value.currentAudio ?: return
        val player = exoPlayer
        if (player == null) {
            startNewTrack(current, _state.value.playlist)
            return
        }
        if (player.playbackState == Player.STATE_ENDED) {
            _state.update { it.copy(currentLoopIteration = 1) }
            player.seekTo(0L)
            player.play()
            return
        }
        if (player.isPlaying) {
            player.pause()
        } else {
            player.play()
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        exoPlayer?.setPlaybackParameters(PlaybackParameters(clamped))
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    fun setLoopMode(loopMode: LoopMode) {
        exoPlayer?.let { applyLoopToExoPlayer(it, loopMode) }
        _state.update {
            it.copy(
                loopMode = loopMode,
                currentLoopIteration = 1
            )
        }
    }

    fun setAutoAdvancePlaylist(enabled: Boolean) {
        _state.update { it.copy(autoAdvancePlaylist = enabled) }
    }

    fun setAutoAdvanceOverrideIfFreeStudy(enabled: Boolean) {
        _state.update {
            if (it.isFreeStudySession) it.copy(autoAdvanceOverride = enabled) else it
        }
    }

    fun seekToIfFreeStudy(positionMs: Long) {
        if (!_state.value.isFreeStudySession) return
        val player = exoPlayer ?: return
        val safePos = positionMs.coerceAtLeast(0L)
        player.seekTo(safePos)
        _progressState.update { it.copy(positionMs = safePos) }
        _state.value.currentAudio?.let { audio ->
            onSavePosition(audio.id, safePos)
        }
    }

    fun cycleLoopMode() {
        val modes = LoopMode.entries
        val nextIndex = (modes.indexOf(_state.value.loopMode) + 1) % modes.size
        setLoopMode(modes[nextIndex])
    }

    private fun effectiveSequentialLockEnabled(): Boolean =
        if (_state.value.isFreeStudySession) false else sequentialLockEnabledProvider()

    fun hasNextInPlaylist(): Boolean {
        val list = _state.value.playlist
        val current = _state.value.currentAudio ?: return false
        val idx = list.indexOfFirst { it.id == current.id }
        return SequentialLockPolicy.canAdvanceToNext(
            list,
            idx,
            completedAudioIdsProvider(),
            effectiveSequentialLockEnabled()
        )
    }

    fun hasPreviousInPlaylist(): Boolean {
        val list = _state.value.playlist
        val current = _state.value.currentAudio ?: return false
        val idx = list.indexOfFirst { it.id == current.id }
        return SequentialLockPolicy.canGoToPrevious(
            list,
            idx,
            completedAudioIdsProvider(),
            effectiveSequentialLockEnabled()
        )
    }

    fun playNextInPlaylist(): Boolean {
        val list = _state.value.playlist
        val current = _state.value.currentAudio ?: return false
        val idx = list.indexOfFirst { it.id == current.id }
        if (!SequentialLockPolicy.canAdvanceToNext(
                list,
                idx,
                completedAudioIdsProvider(),
                effectiveSequentialLockEnabled()
            )
        ) {
            return false
        }
        persistCurrentPositionNow()
        startNewTrack(list[idx + 1], list)
        return true
    }

    fun playPreviousInPlaylist(): Boolean {
        val list = _state.value.playlist
        val current = _state.value.currentAudio ?: return false
        val idx = list.indexOfFirst { it.id == current.id }
        if (!SequentialLockPolicy.canGoToPrevious(
                list,
                idx,
                completedAudioIdsProvider(),
                effectiveSequentialLockEnabled()
            )
        ) {
            return false
        }
        persistCurrentPositionNow()
        startNewTrack(list[idx - 1], list)
        return true
    }

    fun stopAndDismiss() {
        persistCurrentPositionNow()
        stopPositionTicker()
        pendingPlayRequest = false
        pendingStartPositionMs = 0L
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
        _state.update {
            AudioPlayerState(
                playbackSpeed = it.playbackSpeed,
                loopMode = it.loopMode,
                autoAdvancePlaylist = it.autoAdvancePlaylist
            )
        }
        _progressState.value = PlaybackProgressState()
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    private fun applyLoopToExoPlayer(player: ExoPlayer, loopMode: LoopMode) {
        player.repeatMode = if (loopMode == LoopMode.INFINITE) {
            Player.REPEAT_MODE_ONE
        } else {
            Player.REPEAT_MODE_OFF
        }
    }

    private fun handleTrackEnded() {
        val snapshot = _state.value
        val player = exoPlayer ?: return
        val currentAudio = snapshot.currentAudio ?: return
        val target = snapshot.loopMode.targetCount

        onClearPosition(currentAudio.id)
        onAudioPlayFinished(currentAudio.id)

        if (!snapshot.isFreeStudySession && target != null && snapshot.currentLoopIteration >= target) {
            onAudioSequenceCompleted(currentAudio)
        }

        val action = LoopRepeatTracker.onTrackEnded(
            loopMode = snapshot.loopMode,
            currentIteration = snapshot.currentLoopIteration,
            autoAdvancePlaylist = snapshot.autoAdvanceOverride ?: snapshot.autoAdvancePlaylist,
            hasNextTrack = hasNextInPlaylist()
        )
        when (action) {
            is LoopNextAction.ReplayCurrent -> {
                _state.update { it.copy(currentLoopIteration = action.nextIteration) }
                _progressState.update { it.copy(positionMs = 0L) }
                player.seekTo(0L)
                player.play()
            }
            LoopNextAction.AdvanceToNext -> {
                playNextInPlaylist()
            }
            LoopNextAction.StopAtEnd -> {
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        currentLoopIteration = 1
                    )
                }
                _progressState.update { it.copy(positionMs = 0L) }
            }
        }
    }

    private fun startPositionTicker() {
        if (positionTickerJob?.isActive == true) return
        tickerSaveCounter = 0
        positionTickerJob = scope.launch {
            while (isActive) {
                val player = exoPlayer
                if (player != null) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val dur = player.duration.takeIf { it != C.TIME_UNSET } ?: _progressState.value.durationMs
                    _progressState.value = PlaybackProgressState(
                        positionMs = pos,
                        durationMs = dur
                    )
                    tickerSaveCounter++
                    if (tickerSaveCounter >= 10) {
                        tickerSaveCounter = 0
                        _state.value.currentAudio?.let { audio ->
                            if (pos > 0L) onSavePosition(audio.id, pos)
                        }
                    }
                }
                delay(200L)
            }
        }
    }

    private fun stopPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    fun release() {
        persistCurrentPositionNow()
        stopPositionTicker()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
        detachServicePlayer()
    }
}
