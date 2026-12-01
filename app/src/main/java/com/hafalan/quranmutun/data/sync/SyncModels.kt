package com.hafalan.quranmutun.data.sync

import com.hafalan.quranmutun.data.local.DriveAudioEntity
import com.hafalan.quranmutun.data.local.ListeningPreferences
import com.hafalan.quranmutun.data.local.MutunItemEntity
import com.hafalan.quranmutun.data.local.MutunSectionEntity
import com.hafalan.quranmutun.data.local.SurahProgressEntity
import com.hafalan.quranmutun.data.model.AudioTargetType
import com.hafalan.quranmutun.data.model.BelajarMutunProgress
import com.hafalan.quranmutun.data.model.MemorizationStatus

data class HafalanSyncSnapshot(
    val surahs: List<SurahProgressEntity>,
    val mutunItems: List<MutunItemEntity>,
    val mutunSections: List<MutunSectionEntity>,
    val driveAudios: List<DriveAudioEntity>,
    val listeningPrefs: ListeningPreferences,
    val syncedAt: Long,
    val deviceLabel: String,
    val payloadVersion: Int = 1
)

sealed class SyncPingResult {
    data class Success(
        val lastSyncedAt: Long,
        val surahCount: Int,
        val mutunCount: Int,
        val audioCount: Int
    ) : SyncPingResult()

    data class Error(val message: String) : SyncPingResult()
}

sealed class SyncPushResult {
    data class Success(val lastSyncedAt: Long) : SyncPushResult()
    data class Error(val message: String, val isUnauthorized: Boolean = false) : SyncPushResult()
}

sealed class SyncPullResult {
    data class Success(
        val hasData: Boolean,
        val lastSyncedAt: Long,
        val snapshot: HafalanSyncSnapshot?
    ) : SyncPullResult()

    data class Error(val message: String, val isUnauthorized: Boolean = false) : SyncPullResult()
}

sealed class AuthStatusResult {
    data class Success(val hasAccount: Boolean) : AuthStatusResult()
    data class Error(val message: String) : AuthStatusResult()
}

sealed class AuthLoginResult {
    data class Success(val username: String, val sessionToken: String) : AuthLoginResult()
    data class Error(val message: String) : AuthLoginResult()
}

sealed class AuthChangePasswordResult {
    data class Success(val username: String) : AuthChangePasswordResult()
    data class Error(val message: String) : AuthChangePasswordResult()
}

object SyncJsonCodec {

    fun encodeSnapshot(snapshot: HafalanSyncSnapshot): String {
        val root = linkedMapOf<String, Any?>(
            "payloadVersion" to snapshot.payloadVersion,
            "syncedAt" to snapshot.syncedAt,
            "deviceLabel" to snapshot.deviceLabel,
            "surahs" to snapshot.surahs.map { s ->
                linkedMapOf<String, Any?>(
                    "surahNumber" to s.surahNumber,
                    "nameLatin" to s.nameLatin,
                    "nameArabic" to s.nameArabic,
                    "meaningId" to s.meaningId,
                    "totalVerses" to s.totalVerses,
                    "juzStart" to s.juzStart,
                    "juzEnd" to s.juzEnd,
                    "pageStart" to s.pageStart,
                    "pageEnd" to s.pageEnd,
                    "memorizedVerses" to s.memorizedVerses,
                    "status" to s.status.name,
                    "lastReviewedAt" to s.lastReviewedAt,
                    "reviewCount" to s.reviewCount,
                    "notes" to s.notes
                )
            },
            "mutunItems" to snapshot.mutunItems.map { m ->
                linkedMapOf<String, Any?>(
                    "id" to m.id,
                    "title" to m.title,
                    "author" to m.author,
                    "category" to m.category,
                    "unitLabel" to m.unitLabel,
                    "totalUnits" to m.totalUnits,
                    "memorizedUnits" to m.memorizedUnits,
                    "status" to m.status.name,
                    "lastReviewedAt" to m.lastReviewedAt,
                    "reviewCount" to m.reviewCount,
                    "notes" to m.notes,
                    "createdAt" to m.createdAt
                )
            },
            "mutunSections" to snapshot.mutunSections.map { sec ->
                linkedMapOf<String, Any?>(
                    "id" to sec.id,
                    "mutunId" to sec.mutunId,
                    "orderIndex" to sec.orderIndex,
                    "title" to sec.title,
                    "unitRangeLabel" to sec.unitRangeLabel,
                    "isCompleted" to sec.isCompleted,
                    "notes" to sec.notes
                )
            },
            "driveAudios" to snapshot.driveAudios.map { a ->
                linkedMapOf<String, Any?>(
                    "id" to a.id,
                    "title" to a.title,
                    "reciterOrSource" to a.reciterOrSource,
                    "originalUrl" to a.originalUrl,
                    "driveFileId" to a.driveFileId,
                    "streamUrl" to a.streamUrl,
                    "targetType" to a.targetType.name,
                    "surahNumber" to a.surahNumber,
                    "mutunId" to a.mutunId,
                    "lastPlayedPositionMs" to a.lastPlayedPositionMs,
                    "createdAt" to a.createdAt
                )
            },
            "listeningPrefs" to linkedMapOf<String, Any?>(
                "minHafalanSurah" to snapshot.listeningPrefs.minHafalanSurah,
                "maxHafalanSurah" to snapshot.listeningPrefs.maxHafalanSurah,
                "autoAdvancePlaylist" to snapshot.listeningPrefs.autoAdvancePlaylist,
                "sequentialLockEnabled" to snapshot.listeningPrefs.sequentialLockEnabled,
                "keepScreenOnInDrivingMode" to snapshot.listeningPrefs.keepScreenOnInDrivingMode,
                "completedAudioIds" to snapshot.listeningPrefs.completedAudioIds.sorted(),
                "audioPlayCounts" to snapshot.listeningPrefs.audioPlayCounts.entries
                    .associate { it.key.toString() to it.value },
                "quranCycleCount" to snapshot.listeningPrefs.quranCycleCount,
                "mutunCycleCount" to snapshot.listeningPrefs.mutunCycleCount,
                "lastActiveAudioId" to snapshot.listeningPrefs.lastActiveAudioId,
                "audioPositionsMs" to snapshot.listeningPrefs.audioPositionsMs.entries
                    .associate { it.key.toString() to it.value },
                "belajarMutunProgress" to linkedMapOf<String, Any?>(
                    "memorizedBabIds" to snapshot.listeningPrefs.belajarMutunProgress.memorizedBabIds.sorted(),
                    "babPlayCounts" to snapshot.listeningPrefs.belajarMutunProgress.babPlayCounts,
                    "babNotes" to snapshot.listeningPrefs.belajarMutunProgress.babNotes,
                    "arabicFontScale" to snapshot.listeningPrefs.belajarMutunProgress.arabicFontScale,
                    "autoAdvanceBab" to snapshot.listeningPrefs.belajarMutunProgress.autoAdvanceBab
                )
            )
        )
        return SimpleJson.stringify(root)
    }

    fun decodePingResponse(jsonText: String): SyncPingResult {
        return runCatching {
            val root = SimpleJson.parseObject(jsonText)
            if (!root.boolOrFalse("ok")) {
                return SyncPingResult.Error(root.stringOrDefault("error", "Respons server tidak valid"))
            }
            val counts = root.objectOrNull("counts")
            SyncPingResult.Success(
                lastSyncedAt = root.longOrDefault("lastSyncedAt", 0L),
                surahCount = counts?.intOrDefault("surahs", 0) ?: 0,
                mutunCount = counts?.intOrDefault("mutunItems", 0) ?: 0,
                audioCount = counts?.intOrDefault("driveAudios", 0) ?: 0
            )
        }.getOrElse { ex ->
            SyncPingResult.Error("Gagal membaca respons server: ${ex.localizedMessage ?: "format tidak dikenal"}")
        }
    }

    fun decodePushResponse(jsonText: String): SyncPushResult {
        return runCatching {
            val root = SimpleJson.parseObject(jsonText)
            if (!root.boolOrFalse("ok")) {
                return SyncPushResult.Error(root.stringOrDefault("error", "Gagal menyimpan ke MySQL"))
            }
            SyncPushResult.Success(lastSyncedAt = root.longOrDefault("lastSyncedAt", System.currentTimeMillis()))
        }.getOrElse { ex ->
            SyncPushResult.Error("Gagal membaca respons server: ${ex.localizedMessage ?: "format tidak dikenal"}")
        }
    }

    fun decodePullResponse(jsonText: String): SyncPullResult {
        return runCatching {
            val root = SimpleJson.parseObject(jsonText)
            if (!root.boolOrFalse("ok")) {
                return SyncPullResult.Error(root.stringOrDefault("error", "Gagal mengambil data dari MySQL"))
            }
            val hasData = root.boolOrFalse("hasData")
            val lastSyncedAt = root.longOrDefault("lastSyncedAt", 0L)
            if (!hasData) {
                return SyncPullResult.Success(hasData = false, lastSyncedAt = lastSyncedAt, snapshot = null)
            }

            val surahs = root.objectList("surahs").map { obj ->
                SurahProgressEntity(
                    surahNumber = obj.intOrDefault("surahNumber", 1),
                    nameLatin = obj.stringOrDefault("nameLatin", ""),
                    nameArabic = obj.stringOrDefault("nameArabic", ""),
                    meaningId = obj.stringOrDefault("meaningId", ""),
                    totalVerses = obj.intOrDefault("totalVerses", 0),
                    juzStart = obj.intOrDefault("juzStart", 1),
                    juzEnd = obj.intOrDefault("juzEnd", 1),
                    pageStart = obj.intOrDefault("pageStart", 1),
                    pageEnd = obj.intOrDefault("pageEnd", 1),
                    memorizedVerses = obj.intOrDefault("memorizedVerses", 0),
                    status = parseMemorizationStatus(obj.stringOrDefault("status", "NOT_STARTED")),
                    lastReviewedAt = obj.nullableLong("lastReviewedAt"),
                    reviewCount = obj.intOrDefault("reviewCount", 0),
                    notes = obj.stringOrDefault("notes", "")
                )
            }

            val mutunItems = root.objectList("mutunItems").map { obj ->
                MutunItemEntity(
                    id = obj.longOrDefault("id", 0L),
                    title = obj.stringOrDefault("title", ""),
                    author = obj.stringOrDefault("author", ""),
                    category = obj.stringOrDefault("category", "Umum"),
                    unitLabel = obj.stringOrDefault("unitLabel", "Bait"),
                    totalUnits = obj.intOrDefault("totalUnits", 1),
                    memorizedUnits = obj.intOrDefault("memorizedUnits", 0),
                    status = parseMemorizationStatus(obj.stringOrDefault("status", "NOT_STARTED")),
                    lastReviewedAt = obj.nullableLong("lastReviewedAt"),
                    reviewCount = obj.intOrDefault("reviewCount", 0),
                    notes = obj.stringOrDefault("notes", ""),
                    createdAt = obj.longOrDefault("createdAt", 0L)
                )
            }

            val mutunSections = root.objectList("mutunSections").map { obj ->
                MutunSectionEntity(
                    id = obj.longOrDefault("id", 0L),
                    mutunId = obj.longOrDefault("mutunId", 0L),
                    orderIndex = obj.intOrDefault("orderIndex", 0),
                    title = obj.stringOrDefault("title", ""),
                    unitRangeLabel = obj.stringOrDefault("unitRangeLabel", ""),
                    isCompleted = obj.boolOrFalse("isCompleted"),
                    notes = obj.stringOrDefault("notes", "")
                )
            }

            val driveAudios = root.objectList("driveAudios").map { obj ->
                DriveAudioEntity(
                    id = obj.longOrDefault("id", 0L),
                    title = obj.stringOrDefault("title", ""),
                    reciterOrSource = obj.stringOrDefault("reciterOrSource", ""),
                    originalUrl = obj.stringOrDefault("originalUrl", ""),
                    driveFileId = obj.stringOrDefault("driveFileId", ""),
                    streamUrl = obj.stringOrDefault("streamUrl", ""),
                    targetType = parseAudioTargetType(obj.stringOrDefault("targetType", "GENERAL")),
                    surahNumber = obj.nullableInt("surahNumber"),
                    mutunId = obj.nullableLong("mutunId"),
                    lastPlayedPositionMs = obj.longOrDefault("lastPlayedPositionMs", 0L),
                    createdAt = obj.longOrDefault("createdAt", 0L)
                )
            }

            val prefsObj = root.objectOrNull("listeningPrefs")
            val listeningPrefs = if (prefsObj != null) {
                val minSurah = prefsObj.intOrDefault("minHafalanSurah", 1).coerceIn(1, 114)
                val maxSurah = prefsObj.intOrDefault("maxHafalanSurah", 9).coerceIn(minSurah, 114)
                val completedIds = (prefsObj["completedAudioIds"] as? List<*>)
                    ?.mapNotNull { (it as? Number)?.toLong() ?: it?.toString()?.toLongOrNull() }
                    ?.toSet()
                    ?: emptySet()
                val playCounts = prefsObj.objectOrNull("audioPlayCounts")
                    ?.entries
                    ?.mapNotNull { (k, v) ->
                        val id = k.toLongOrNull()
                        val count = (v as? Number)?.toInt() ?: v?.toString()?.toIntOrNull()
                        if (id != null && count != null && count > 0) id to count else null
                    }
                    ?.toMap()
                    ?: emptyMap()
                val positionsMs = prefsObj.objectOrNull("audioPositionsMs")
                    ?.entries
                    ?.mapNotNull { (k, v) ->
                        val id = k.toLongOrNull()
                        val pos = (v as? Number)?.toLong() ?: v?.toString()?.toLongOrNull()
                        if (id != null && pos != null && pos > 0L) id to pos else null
                    }
                    ?.toMap()
                    ?: emptyMap()

                val belajarObj = prefsObj.objectOrNull("belajarMutunProgress")
                val belajarProgress = if (belajarObj != null) {
                    val memIds = (belajarObj["memorizedBabIds"] as? List<*>)
                        ?.mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } }
                        ?.toSet()
                        ?: emptySet()
                    val babPlays = belajarObj.objectOrNull("babPlayCounts")
                        ?.entries
                        ?.mapNotNull { (k, v) ->
                            val count = (v as? Number)?.toInt() ?: v?.toString()?.toIntOrNull()
                            if (k.isNotBlank() && count != null && count > 0) k to count else null
                        }
                        ?.toMap()
                        ?: emptyMap()
                    val babNotes = belajarObj.objectOrNull("babNotes")
                        ?.entries
                        ?.mapNotNull { (k, v) ->
                            val text = v?.toString()?.takeIf { it.isNotBlank() }
                            if (k.isNotBlank() && text != null) k to text else null
                        }
                        ?.toMap()
                        ?: emptyMap()
                    val fontScale = ((belajarObj["arabicFontScale"] as? Number)?.toFloat()
                        ?: belajarObj["arabicFontScale"]?.toString()?.toFloatOrNull()
                        ?: 1.0f).coerceIn(
                        BelajarMutunProgress.MIN_FONT_SCALE,
                        BelajarMutunProgress.MAX_FONT_SCALE
                    )
                    BelajarMutunProgress(
                        memorizedBabIds = memIds,
                        babPlayCounts = babPlays,
                        babNotes = babNotes,
                        arabicFontScale = fontScale,
                        autoAdvanceBab = belajarObj.boolOrDefault("autoAdvanceBab", false)
                    )
                } else {
                    BelajarMutunProgress()
                }

                ListeningPreferences(
                    minHafalanSurah = minSurah,
                    maxHafalanSurah = maxSurah,
                    autoAdvancePlaylist = prefsObj.boolOrDefault("autoAdvancePlaylist", true),
                    sequentialLockEnabled = prefsObj.boolOrDefault("sequentialLockEnabled", true),
                    keepScreenOnInDrivingMode = prefsObj.boolOrDefault("keepScreenOnInDrivingMode", false),
                    completedAudioIds = completedIds,
                    audioPlayCounts = playCounts,
                    quranCycleCount = prefsObj.intOrDefault("quranCycleCount", 0).coerceAtLeast(0),
                    mutunCycleCount = prefsObj.intOrDefault("mutunCycleCount", 0).coerceAtLeast(0),
                    lastActiveAudioId = prefsObj.nullableLong("lastActiveAudioId"),
                    audioPositionsMs = positionsMs,
                    belajarMutunProgress = belajarProgress
                )
            } else {
                ListeningPreferences()
            }

            SyncPullResult.Success(
                hasData = true,
                lastSyncedAt = lastSyncedAt,
                snapshot = HafalanSyncSnapshot(
                    surahs = surahs,
                    mutunItems = mutunItems,
                    mutunSections = mutunSections,
                    driveAudios = driveAudios,
                    listeningPrefs = listeningPrefs,
                    syncedAt = lastSyncedAt,
                    deviceLabel = root.stringOrDefault("lastDeviceLabel", ""),
                    payloadVersion = root.intOrDefault("payloadVersion", 1)
                )
            )
        }.getOrElse { ex ->
            SyncPullResult.Error("Gagal membaca data dari server: ${ex.localizedMessage ?: "format tidak dikenal"}")
        }
    }

    fun encodeLoginPayload(username: String, password: String, deviceLabel: String): String =
        SimpleJson.stringify(
            linkedMapOf<String, Any?>(
                "username" to username.trim(),
                "password" to password,
                "deviceLabel" to deviceLabel
            )
        )

    fun encodeChangePasswordPayload(
        currentPassword: String,
        newPassword: String,
        newUsername: String = ""
    ): String =
        SimpleJson.stringify(
            linkedMapOf<String, Any?>(
                "currentPassword" to currentPassword,
                "newPassword" to newPassword,
                "newUsername" to newUsername.trim()
            )
        )

    fun decodeAuthStatusResponse(jsonText: String): AuthStatusResult {
        return runCatching {
            val root = SimpleJson.parseObject(jsonText)
            if (!root.boolOrFalse("ok")) {
                return AuthStatusResult.Error(root.stringOrDefault("error", "Gagal memeriksa status akun"))
            }
            AuthStatusResult.Success(hasAccount = root.boolOrFalse("hasAccount"))
        }.getOrElse { ex ->
            AuthStatusResult.Error("Respons status akun tidak valid: ${ex.localizedMessage ?: "error"}")
        }
    }

    fun decodeAuthLoginResponse(jsonText: String): AuthLoginResult {
        return runCatching {
            val root = SimpleJson.parseObject(jsonText)
            if (!root.boolOrFalse("ok")) {
                return AuthLoginResult.Error(root.stringOrDefault("error", "Login gagal"))
            }
            val username = root.stringOrDefault("username", "")
            val token = root.stringOrDefault("sessionToken", "")
            if (token.isBlank()) {
                return AuthLoginResult.Error("Token sesi kosong dari server")
            }
            AuthLoginResult.Success(username = username, sessionToken = token)
        }.getOrElse { ex ->
            AuthLoginResult.Error("Gagal membaca respons login: ${ex.localizedMessage ?: "error"}")
        }
    }

    fun decodeChangePasswordResponse(jsonText: String): AuthChangePasswordResult {
        return runCatching {
            val root = SimpleJson.parseObject(jsonText)
            if (!root.boolOrFalse("ok")) {
                return AuthChangePasswordResult.Error(root.stringOrDefault("error", "Gagal mengubah password"))
            }
            AuthChangePasswordResult.Success(username = root.stringOrDefault("username", ""))
        }.getOrElse { ex ->
            AuthChangePasswordResult.Error("Respons ubah password tidak valid: ${ex.localizedMessage ?: "error"}")
        }
    }

    private fun parseMemorizationStatus(raw: String): MemorizationStatus =
        MemorizationStatus.entries.firstOrNull { it.name == raw } ?: MemorizationStatus.NOT_STARTED

    private fun parseAudioTargetType(raw: String): AudioTargetType =
        AudioTargetType.entries.firstOrNull { it.name == raw } ?: AudioTargetType.GENERAL

    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.objectOrNull(key: String): Map<String, Any?>? =
        this[key] as? Map<String, Any?>

    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.objectList(key: String): List<Map<String, Any?>> =
        (this[key] as? List<*>)?.mapNotNull { it as? Map<String, Any?> } ?: emptyList()

    private fun Map<String, Any?>.stringOrDefault(key: String, default: String): String =
        this[key]?.toString() ?: default

    private fun Map<String, Any?>.intOrDefault(key: String, default: Int): Int =
        (this[key] as? Number)?.toInt() ?: this[key]?.toString()?.toIntOrNull() ?: default

    private fun Map<String, Any?>.longOrDefault(key: String, default: Long): Long =
        (this[key] as? Number)?.toLong() ?: this[key]?.toString()?.toLongOrNull() ?: default

    private fun Map<String, Any?>.nullableInt(key: String): Int? =
        (this[key] as? Number)?.toInt() ?: this[key]?.toString()?.toIntOrNull()

    private fun Map<String, Any?>.nullableLong(key: String): Long? =
        (this[key] as? Number)?.toLong() ?: this[key]?.toString()?.toLongOrNull()

    private fun Map<String, Any?>.boolOrFalse(key: String): Boolean =
        boolOrDefault(key, false)

    private fun Map<String, Any?>.boolOrDefault(key: String, default: Boolean): Boolean =
        when (val v = this[key]) {
            is Boolean -> v
            is Number -> v.toInt() != 0
            is String -> v.equals("true", ignoreCase = true) || v == "1"
            else -> default
        }
}
