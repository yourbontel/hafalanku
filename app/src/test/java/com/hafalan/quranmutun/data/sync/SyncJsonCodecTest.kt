package com.hafalan.quranmutun.data.sync

import com.hafalan.quranmutun.data.local.DriveAudioEntity
import com.hafalan.quranmutun.data.local.ListeningPreferences
import com.hafalan.quranmutun.data.local.MutunItemEntity
import com.hafalan.quranmutun.data.local.MutunSectionEntity
import com.hafalan.quranmutun.data.local.SurahProgressEntity
import com.hafalan.quranmutun.data.model.AudioTargetType
import com.hafalan.quranmutun.data.model.BelajarMutunProgress
import com.hafalan.quranmutun.data.model.MemorizationStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncJsonCodecTest {

    @Test
    fun `round-trips snapshot through JSON encoding and pull decoding`() {
        val snapshot = HafalanSyncSnapshot(
            surahs = listOf(
                SurahProgressEntity(
                    surahNumber = 1,
                    nameLatin = "Al-Fatihah",
                    nameArabic = "الفاتحة",
                    meaningId = "Pembukaan",
                    totalVerses = 7,
                    juzStart = 1,
                    juzEnd = 1,
                    pageStart = 1,
                    pageEnd = 1,
                    memorizedVerses = 7,
                    status = MemorizationStatus.MUTQIN,
                    lastReviewedAt = 1733000000000L,
                    reviewCount = 12,
                    notes = "Lancar \"tajwid\"\nbaris baru"
                )
            ),
            mutunItems = listOf(
                MutunItemEntity(
                    id = 1L,
                    title = "Tuhfatul Athfal",
                    author = "Syaikh Al-Jamzuri",
                    category = "Tajwid",
                    unitLabel = "Bait",
                    totalUnits = 61,
                    memorizedUnits = 30,
                    status = MemorizationStatus.MEMORIZING,
                    lastReviewedAt = 1733000005000L,
                    reviewCount = 4,
                    notes = "Sampai ahkamul mim",
                    createdAt = 1732900000000L
                )
            ),
            mutunSections = listOf(
                MutunSectionEntity(
                    id = 10L,
                    mutunId = 1L,
                    orderIndex = 0,
                    title = "Muqaddimah",
                    unitRangeLabel = "Bait 1–5",
                    isCompleted = true,
                    notes = ""
                )
            ),
            driveAudios = listOf(
                DriveAudioEntity(
                    id = 99L,
                    title = "001 Al-Fatihah",
                    reciterOrSource = "Mishary",
                    originalUrl = "https://drive.google.com/file/d/abc123/view",
                    driveFileId = "abc123",
                    streamUrl = "https://drive.google.com/uc?export=download&id=abc123",
                    targetType = AudioTargetType.QURAN,
                    surahNumber = 1,
                    mutunId = null,
                    lastPlayedPositionMs = 12_500L,
                    createdAt = 1732900000000L
                )
            ),
            listeningPrefs = ListeningPreferences(
                minHafalanSurah = 1,
                maxHafalanSurah = 30,
                autoAdvancePlaylist = true,
                sequentialLockEnabled = false,
                keepScreenOnInDrivingMode = true,
                completedAudioIds = setOf(99L),
                audioPlayCounts = mapOf(99L to 5),
                quranCycleCount = 3,
                mutunCycleCount = 1,
                lastActiveAudioId = 99L,
                audioPositionsMs = mapOf(99L to 12_500L),
                belajarMutunProgress = BelajarMutunProgress(
                    memorizedBabIds = setOf("nj_ibadah_01_01", "nj_ibadah_02_05"),
                    babPlayCounts = mapOf("nj_ibadah_01_01" to 3),
                    babNotes = mapOf("nj_ibadah_01_01" to "Perhatikan bait 14"),
                    arabicFontScale = 1.2f,
                    autoAdvanceBab = true
                )
            ),
            syncedAt = 1733000100000L,
            deviceLabel = "Pixel Test"
        )

        val encoded = SyncJsonCodec.encodeSnapshot(snapshot)
        // Simulate server pull envelope wrapping the encoded payload fields
        val parsedMap = SimpleJson.parseObject(encoded).toMutableMap()
        parsedMap["ok"] = true
        parsedMap["hasData"] = true
        parsedMap["lastSyncedAt"] = 1733000100000L
        parsedMap["lastDeviceLabel"] = "Pixel Test"
        val pullJson = SimpleJson.stringify(parsedMap)

        val result = SyncJsonCodec.decodePullResponse(pullJson)
        assertTrue(result is SyncPullResult.Success)
        val success = result as SyncPullResult.Success
        assertTrue(success.hasData)
        assertNotNull(success.snapshot)

        val decoded = success.snapshot!!
        assertEquals(1, decoded.surahs.size)
        assertEquals("الفاتحة", decoded.surahs[0].nameArabic)
        assertEquals("Lancar \"tajwid\"\nbaris baru", decoded.surahs[0].notes)
        assertEquals(MemorizationStatus.MUTQIN, decoded.surahs[0].status)
        assertEquals(1, decoded.mutunItems.size)
        assertEquals(1, decoded.mutunSections.size)
        assertTrue(decoded.mutunSections[0].isCompleted)
        assertEquals(1, decoded.driveAudios.size)
        assertEquals(AudioTargetType.QURAN, decoded.driveAudios[0].targetType)
        assertEquals(1, decoded.listeningPrefs.minHafalanSurah)
        assertEquals(30, decoded.listeningPrefs.maxHafalanSurah)
        assertEquals(false, decoded.listeningPrefs.sequentialLockEnabled)
        assertEquals(setOf(99L), decoded.listeningPrefs.completedAudioIds)
        assertEquals(mapOf(99L to 5), decoded.listeningPrefs.audioPlayCounts)
        assertEquals(mapOf(99L to 12_500L), decoded.listeningPrefs.audioPositionsMs)
        assertEquals(3, decoded.listeningPrefs.quranCycleCount)
        assertEquals(1, decoded.listeningPrefs.mutunCycleCount)
        assertEquals(99L, decoded.listeningPrefs.lastActiveAudioId)
        assertEquals(
            setOf("nj_ibadah_01_01", "nj_ibadah_02_05"),
            decoded.listeningPrefs.belajarMutunProgress.memorizedBabIds
        )
        assertEquals(
            mapOf("nj_ibadah_01_01" to 3),
            decoded.listeningPrefs.belajarMutunProgress.babPlayCounts
        )
        assertEquals(
            mapOf("nj_ibadah_01_01" to "Perhatikan bait 14"),
            decoded.listeningPrefs.belajarMutunProgress.babNotes
        )
        assertEquals(1.2f, decoded.listeningPrefs.belajarMutunProgress.arabicFontScale, 0.001f)
        assertTrue(decoded.listeningPrefs.belajarMutunProgress.autoAdvanceBab)
    }

    @Test
    fun `decodes ping and empty pull responses`() {
        val pingRes = SyncJsonCodec.decodePingResponse(
            """{"ok":true,"lastSyncedAt":1733000000000,"counts":{"surahs":114,"mutunItems":6,"driveAudios":12}}"""
        )
        assertTrue(pingRes is SyncPingResult.Success)
        val pingOk = pingRes as SyncPingResult.Success
        assertEquals(114, pingOk.surahCount)
        assertEquals(6, pingOk.mutunCount)
        assertEquals(12, pingOk.audioCount)

        val emptyPull = SyncJsonCodec.decodePullResponse(
            """{"ok":true,"hasData":false,"lastSyncedAt":0}"""
        )
        assertTrue(emptyPull is SyncPullResult.Success)
        val pullOk = emptyPull as SyncPullResult.Success
        assertEquals(false, pullOk.hasData)
        assertNull(pullOk.snapshot)
    }

    @Test
    fun `validates sync endpoint url and api token`() {
        assertNotNull(MySqlSyncClient.validateConfig("elmumtaz.web-id.id", "secret123"))
        assertNotNull(MySqlSyncClient.validateConfig(MySqlSyncClient.DEFAULT_SYNC_ENDPOINT, ""))
        assertNull(MySqlSyncClient.validateConfig(MySqlSyncClient.DEFAULT_SYNC_ENDPOINT, "my_secret_token"))
        assertEquals(
            "https://elmumtaz.web-id.id/hafalan-api/sync.php?action=ping",
            MySqlSyncClient.buildActionUrl(MySqlSyncClient.DEFAULT_SYNC_ENDPOINT, "ping")
        )
        assertEquals(
            "https://elmumtaz.web-id.id/hafalan-api/sync.php?v=1&action=push",
            MySqlSyncClient.buildActionUrl("https://elmumtaz.web-id.id/hafalan-api/sync.php?v=1", "push")
        )
    }

    @Test
    fun `decodes auth status, login, and change password responses`() {
        val statusRes = SyncJsonCodec.decodeAuthStatusResponse("""{"ok":true,"hasAccount":false}""")
        assertTrue(statusRes is AuthStatusResult.Success)
        assertEquals(false, (statusRes as AuthStatusResult.Success).hasAccount)

        val loginPayload = SyncJsonCodec.encodeLoginPayload("azhar", "secret123", "Pixel")
        val loginMap = SimpleJson.parseObject(loginPayload)
        assertEquals("azhar", loginMap["username"])
        assertEquals("secret123", loginMap["password"])

        val loginOk = SyncJsonCodec.decodeAuthLoginResponse(
            """{"ok":true,"username":"azhar","sessionToken":"tok_abc123"}"""
        )
        assertTrue(loginOk is AuthLoginResult.Success)
        assertEquals("azhar", (loginOk as AuthLoginResult.Success).username)
        assertEquals("tok_abc123", loginOk.sessionToken)

        val loginErr = SyncJsonCodec.decodeAuthLoginResponse(
            """{"ok":false,"error":"Username atau password salah."}"""
        )
        assertTrue(loginErr is AuthLoginResult.Error)

        val changeOk = SyncJsonCodec.decodeChangePasswordResponse("""{"ok":true,"username":"azhar"}""")
        assertTrue(changeOk is AuthChangePasswordResult.Success)
    }
}
