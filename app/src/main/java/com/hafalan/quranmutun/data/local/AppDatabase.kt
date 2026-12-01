package com.hafalan.quranmutun.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.withTransaction
import com.hafalan.quranmutun.data.seed.MutunSeedCatalog
import com.hafalan.quranmutun.data.seed.QuranCatalog
import com.hafalan.quranmutun.data.seed.QuranicAudioCatalog

@Database(
    entities = [
        SurahProgressEntity::class,
        MutunItemEntity::class,
        MutunSectionEntity::class,
        DriveAudioEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun surahDao(): SurahDao
    abstract fun mutunDao(): MutunDao
    abstract fun driveAudioDao(): DriveAudioDao

    suspend fun ensureSeeded() {
        withTransaction {
            val surahCount = surahDao().count()
            if (surahCount == 0) {
                surahDao().insertAll(QuranCatalog.allSurahs)
            }
            val mutunCount = mutunDao().count()
            if (mutunCount == 0) {
                MutunSeedCatalog.defaults.forEach { template ->
                    val id = mutunDao().insertMutun(template.item)
                    val sections = MutunSeedCatalog.buildSections(id, template)
                    if (sections.isNotEmpty()) {
                        mutunDao().insertSections(sections)
                    }
                }
            }
            if (driveAudioDao().countQuranicAudio5() == 0) {
                driveAudioDao().insertAll(QuranicAudioCatalog.qari5Entries())
            }
        }
    }

    suspend fun replaceAllFromSync(
        surahs: List<SurahProgressEntity>,
        mutunItems: List<MutunItemEntity>,
        mutunSections: List<MutunSectionEntity>,
        driveAudios: List<DriveAudioEntity>
    ) {
        withTransaction {
            if (surahs.isNotEmpty()) {
                surahDao().upsertAll(surahs)
            }
            mutunDao().deleteAllSections()
            mutunDao().deleteAllMutun()
            if (mutunItems.isNotEmpty()) {
                mutunDao().insertMutunItems(mutunItems)
                val validMutunIds = mutunItems.map { it.id }.toSet()
                val validSections = mutunSections.filter { it.mutunId in validMutunIds }
                if (validSections.isNotEmpty()) {
                    mutunDao().insertSections(validSections)
                }
            }
            driveAudioDao().deleteAll()
            if (driveAudios.isNotEmpty()) {
                driveAudioDao().insertAll(driveAudios)
            }
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "hafalan_quran_mutun.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
