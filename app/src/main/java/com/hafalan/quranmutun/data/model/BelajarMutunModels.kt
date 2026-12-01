package com.hafalan.quranmutun.data.model

import com.hafalan.quranmutun.data.drive.GoogleDriveLinkParser
import com.hafalan.quranmutun.data.local.DriveAudioEntity

data class BelajarMutunMatan(
    val id: String,
    val arabicTitle: String,
    val indonesianTitle: String,
    val subtitle: String,
    val kitabs: List<BelajarMutunKitab>
) {
    val totalBabs: Int
        get() = kitabs.sumOf { it.babs.size }
}

data class BelajarMutunKitab(
    val id: String,
    val matanId: String,
    val orderIndex: Int,
    val numberLabel: String,
    val arabicTitle: String,
    val indonesianSubtitle: String,
    val babs: List<BelajarMutunBab>
)

data class BelajarMutunBab(
    val id: String,
    val kitabId: String,
    val orderIndex: Int,
    val globalOrder: Int,
    val numberLabel: String,
    val arabicTitle: String,
    val indonesianSubtitle: String,
    val driveAudioFileId: String,
    val drivePdfFileId: String,
    val audioTitle: String,
    val audioDurationMs: Long = 0L,
    val baits: List<BelajarMutunBait>
) {
    fun findActiveBaitIndex(positionMs: Long): Int {
        if (baits.isEmpty() || baits.all { it.endMs <= 0L }) return -1
        if (positionMs < baits.first().startMs) return -1
        val exact = baits.indexOfFirst { positionMs in it.startMs until it.endMs }
        if (exact >= 0) return exact
        return if (positionMs >= baits.last().endMs) baits.lastIndex else -1
    }
    /**
     * Negative stable ID range (-10001..-19999) so Belajar Mutun playback tracks
     * never collide with Room auto-generated drive_audios IDs (1..N) or Muraja'ah Berurutan.
     */
    val stableAudioId: Long
        get() = -10_000L - globalOrder

    val streamUrl: String
        get() = GoogleDriveLinkParser.buildStreamUrl(driveAudioFileId)

    val originalAudioUrl: String
        get() = "https://drive.google.com/file/d/$driveAudioFileId/view"

    fun toDriveAudioEntity(kitabTitle: String): DriveAudioEntity = DriveAudioEntity(
        id = stableAudioId,
        title = if (indonesianSubtitle.isNotBlank()) {
            "$arabicTitle — $indonesianSubtitle"
        } else {
            arabicTitle
        },
        reciterOrSource = "Belajar Mutun • $kitabTitle",
        originalUrl = originalAudioUrl,
        driveFileId = driveAudioFileId,
        streamUrl = streamUrl,
        targetType = AudioTargetType.MUTUN,
        surahNumber = null,
        mutunId = null,
        lastPlayedPositionMs = 0L,
        createdAt = 0L
    )
}

data class BelajarMutunBait(
    val number: String,
    val isAddition: Boolean,
    val shadr: String,
    val ajuz: String,
    val highlightTerms: List<String> = emptyList(),
    val sectionHeading: String? = null,
    val startMs: Long = 0L,
    val endMs: Long = 0L
)

data class BelajarMutunProgress(
    val memorizedBabIds: Set<String> = emptySet(),
    val babPlayCounts: Map<String, Int> = emptyMap(),
    val babNotes: Map<String, String> = emptyMap(),
    val arabicFontScale: Float = 1.0f,
    val autoAdvanceBab: Boolean = false
) {
    companion object {
        const val MIN_FONT_SCALE = 0.8f
        const val MAX_FONT_SCALE = 1.6f
    }
}
