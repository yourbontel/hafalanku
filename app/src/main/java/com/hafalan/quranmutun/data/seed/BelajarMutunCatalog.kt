package com.hafalan.quranmutun.data.seed

import android.content.Context
import com.hafalan.quranmutun.data.model.BelajarMutunBab
import com.hafalan.quranmutun.data.model.BelajarMutunBait
import com.hafalan.quranmutun.data.model.BelajarMutunKitab
import com.hafalan.quranmutun.data.model.BelajarMutunMatan
import com.hafalan.quranmutun.data.sync.SimpleJson

object BelajarMutunCatalog {
    private const val ASSET_FILE = "nazmul_jaly_ibadah.json"
    private const val BELAJAR_MUTUN_AUDIO_ID_THRESHOLD = -10_000L

    fun isBelajarMutunAudioId(audioId: Long): Boolean = audioId <= BELAJAR_MUTUN_AUDIO_ID_THRESHOLD - 1L

    fun findKitabAndBabByAudioId(
        matans: List<BelajarMutunMatan>,
        audioId: Long
    ): Pair<BelajarMutunKitab, BelajarMutunBab>? {
        for (matan in matans) {
            for (kitab in matan.kitabs) {
                val bab = kitab.babs.firstOrNull { it.stableAudioId == audioId }
                if (bab != null) return kitab to bab
            }
        }
        return null
    }

    fun loadFromAssets(context: Context): List<BelajarMutunMatan> {
        val rawJson = context.assets.open(ASSET_FILE).bufferedReader(Charsets.UTF_8).use { it.readText() }
        return parseCatalogJson(rawJson)
    }

    @Suppress("UNCHECKED_CAST")
    internal fun parseCatalogJson(jsonText: String): List<BelajarMutunMatan> {
        val root = SimpleJson.parseObject(jsonText)
        val matansRaw = root["matans"] as? List<*> ?: emptyList<Any?>()
        return matansRaw.mapNotNull { mAny ->
            val mObj = mAny as? Map<String, Any?> ?: return@mapNotNull null
            val matanId = mObj["id"]?.toString().orEmpty()
            val kitabsRaw = mObj["kitabs"] as? List<*> ?: emptyList<Any?>()
            val kitabs = kitabsRaw.mapIndexedNotNull { kIdx, kAny ->
                val kObj = kAny as? Map<String, Any?> ?: return@mapIndexedNotNull null
                val kitabId = kObj["id"]?.toString().orEmpty()
                val babsRaw = kObj["babs"] as? List<*> ?: emptyList<Any?>()
                val babs = babsRaw.mapIndexedNotNull { bIdx, bAny ->
                    val bObj = bAny as? Map<String, Any?> ?: return@mapIndexedNotNull null
                    val baitsRaw = bObj["baits"] as? List<*> ?: emptyList<Any?>()
                    val baits = baitsRaw.mapNotNull { baitAny ->
                        val baitObj = baitAny as? Map<String, Any?> ?: return@mapNotNull null
                        val highlights = (baitObj["highlightTerms"] as? List<*>)
                            ?.mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } }
                            ?: emptyList()
                        BelajarMutunBait(
                            number = baitObj["number"]?.toString().orEmpty(),
                            isAddition = (baitObj["isAddition"] as? Boolean) ?: false,
                            shadr = baitObj["shadr"]?.toString().orEmpty(),
                            ajuz = baitObj["ajuz"]?.toString().orEmpty(),
                            highlightTerms = highlights,
                            sectionHeading = baitObj["sectionHeading"]?.toString()?.takeIf { it.isNotBlank() },
                            startMs = (baitObj["startMs"] as? Number)?.toLong() ?: 0L,
                            endMs = (baitObj["endMs"] as? Number)?.toLong() ?: 0L
                        )
                    }
                    BelajarMutunBab(
                        id = bObj["id"]?.toString().orEmpty(),
                        kitabId = kitabId,
                        orderIndex = (bObj["orderIndex"] as? Number)?.toInt() ?: bIdx,
                        globalOrder = (bObj["globalOrder"] as? Number)?.toInt() ?: (bIdx + 1),
                        numberLabel = bObj["numberLabel"]?.toString().orEmpty(),
                        arabicTitle = bObj["arabicTitle"]?.toString().orEmpty(),
                        indonesianSubtitle = bObj["indonesianSubtitle"]?.toString().orEmpty(),
                        driveAudioFileId = bObj["driveAudioFileId"]?.toString().orEmpty(),
                        drivePdfFileId = bObj["drivePdfFileId"]?.toString().orEmpty(),
                        audioTitle = bObj["audioTitle"]?.toString().orEmpty(),
                        audioDurationMs = (bObj["audioDurationMs"] as? Number)?.toLong() ?: 0L,
                        baits = baits
                    )
                }
                BelajarMutunKitab(
                    id = kitabId,
                    matanId = matanId,
                    orderIndex = (kObj["orderIndex"] as? Number)?.toInt() ?: kIdx,
                    numberLabel = kObj["numberLabel"]?.toString().orEmpty(),
                    arabicTitle = kObj["arabicTitle"]?.toString().orEmpty(),
                    indonesianSubtitle = kObj["indonesianSubtitle"]?.toString().orEmpty(),
                    babs = babs
                )
            }
            BelajarMutunMatan(
                id = matanId,
                arabicTitle = mObj["arabicTitle"]?.toString().orEmpty(),
                indonesianTitle = mObj["indonesianTitle"]?.toString().orEmpty(),
                subtitle = mObj["subtitle"]?.toString().orEmpty(),
                kitabs = kitabs
            )
        }
    }
}
