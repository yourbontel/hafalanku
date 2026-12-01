package com.hafalan.quranmutun.data.seed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BelajarMutunCatalogTest {

    @Test
    fun `parses nazmul_jaly_ibadah asset with all 7 kitabs, 68 babs, and valid drive ids`() {
        val candidates = listOf(
            File("src/main/assets/nazmul_jaly_ibadah.json"),
            File("app/src/main/assets/nazmul_jaly_ibadah.json")
        )
        val assetFile = candidates.firstOrNull { it.exists() }
            ?: error("nazmul_jaly_ibadah.json not found in ${candidates.map { it.absolutePath }}")

        val matans = BelajarMutunCatalog.parseCatalogJson(assetFile.readText(Charsets.UTF_8))
        assertEquals(1, matans.size)

        val nazmul = matans.first()
        assertEquals("nazmul_jaly_ibadah", nazmul.id)
        assertEquals(7, nazmul.kitabs.size)
        assertEquals(68, nazmul.totalBabs)

        val seenBabIds = HashSet<String>()
        val seenAudioIds = HashSet<Long>()
        var totalBaits = 0

        for (kitab in nazmul.kitabs) {
            assertTrue(kitab.arabicTitle.isNotBlank())
            assertTrue(kitab.indonesianSubtitle.isNotBlank())
            assertTrue(kitab.babs.isNotEmpty())

            for (bab in kitab.babs) {
                assertTrue("Duplicate bab id ${bab.id}", seenBabIds.add(bab.id))
                assertTrue("Duplicate audio id ${bab.stableAudioId}", seenAudioIds.add(bab.stableAudioId))
                assertTrue("Expected Belajar Mutun audio id < -10000 for ${bab.id}", BelajarMutunCatalog.isBelajarMutunAudioId(bab.stableAudioId))
                assertTrue("Empty arabicTitle on ${bab.id}", bab.arabicTitle.isNotBlank())
                assertTrue("Empty indonesianSubtitle on ${bab.id}", bab.indonesianSubtitle.isNotBlank())
                assertTrue("Empty driveAudioFileId on ${bab.id}", bab.driveAudioFileId.isNotBlank())
                assertTrue("Empty drivePdfFileId on ${bab.id}", bab.drivePdfFileId.isNotBlank())
                assertTrue("Invalid audioDurationMs on ${bab.id}", bab.audioDurationMs > 0L)
                assertTrue("No baits on ${bab.id}", bab.baits.isNotEmpty())

                for ((idx, bait) in bab.baits.withIndex()) {
                    assertTrue("Empty shadr on ${bab.id}#${bait.number}", bait.shadr.isNotBlank())
                    assertTrue("Empty ajuz on ${bab.id}#${bait.number}", bait.ajuz.isNotBlank())
                    assertTrue(
                        "Invalid timestamps on ${bab.id}#${bait.number}: ${bait.startMs}..${bait.endMs}",
                        bait.startMs >= 0L && bait.endMs > bait.startMs && bait.endMs <= bab.audioDurationMs
                    )
                    if (idx > 0) {
                        assertTrue(
                            "Non-monotonic timestamps on ${bab.id}#${bait.number}",
                            bait.startMs >= bab.baits[idx - 1].endMs
                        )
                    }
                    for (term in bait.highlightTerms) {
                        assertTrue(
                            "Highlight term '$term' not found in ${bab.id}#${bait.number}",
                            bait.shadr.contains(term) || bait.ajuz.contains(term)
                        )
                    }
                    totalBaits++
                }
                assertEquals(-1, bab.findActiveBaitIndex(0L))
                assertEquals(0, bab.findActiveBaitIndex(bab.baits.first().startMs))
                assertEquals(bab.baits.lastIndex, bab.findActiveBaitIndex(bab.baits.last().startMs))
            }
        }

        assertEquals(449, totalBaits)
    }
}
