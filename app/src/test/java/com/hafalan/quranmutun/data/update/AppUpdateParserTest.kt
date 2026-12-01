package com.hafalan.quranmutun.data.update

import org.junit.Assert.assertEquals
import org.junit.Test

class AppUpdateParserTest {

    @Test
    fun `parses valid release version json`() {
        val json = """
            {
              "versionCode": 6,
              "versionName": "1.4.0",
              "apkUrl": "https://github.com/yourbontel/hafalanku/releases/latest/download/hafalan-quran-mutun.apk",
              "notes": "Tambah auto-update aplikasi"
            }
        """.trimIndent()

        val info = AppUpdateParser.parseVersionJson(json)
        assertEquals(6, info.versionCode)
        assertEquals("1.4.0", info.versionName)
        assertEquals(
            "https://github.com/yourbontel/hafalanku/releases/latest/download/hafalan-quran-mutun.apk",
            info.apkUrl
        )
        assertEquals("Tambah auto-update aplikasi", info.releaseNotes)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects non-https apkUrl`() {
        val json = """
            {
              "versionCode": 6,
              "versionName": "1.4.0",
              "apkUrl": "http://example.com/app.apk"
            }
        """.trimIndent()
        AppUpdateParser.parseVersionJson(json)
    }
}
