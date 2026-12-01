package com.hafalan.quranmutun.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hafalan.quranmutun.data.local.DriveAudioEntity
import com.hafalan.quranmutun.data.local.ListeningPreferences
import com.hafalan.quranmutun.data.local.MutunItemEntity
import com.hafalan.quranmutun.data.local.SurahProgressEntity
import com.hafalan.quranmutun.data.model.AudioTargetType
import com.hafalan.quranmutun.player.SequentialLockPolicy
import com.hafalan.quranmutun.ui.components.DriveAudioRow
import com.hafalan.quranmutun.ui.theme.ScreenLayoutClass

@Composable
fun AudioLibraryScreen(
    audios: List<DriveAudioEntity>,
    surahs: List<SurahProgressEntity>,
    mutunItems: List<MutunItemEntity>,
    prefs: ListeningPreferences,
    layoutClass: ScreenLayoutClass,
    activeAudioId: Long?,
    isAudioPlaying: Boolean,
    onOpenAddAudio: () -> Unit,
    onPlayAudio: (DriveAudioEntity, List<DriveAudioEntity>) -> Unit,
    onDeleteAudio: (DriveAudioEntity) -> Unit
) {
    var selectedType by remember { mutableStateOf<AudioTargetType?>(null) }

    val surahMap = remember(surahs) { surahs.associateBy { it.surahNumber } }
    val mutunMap = remember(mutunItems) { mutunItems.associateBy { it.id } }

    val orderedQuran = remember(audios, prefs.minHafalanSurah, prefs.maxHafalanSurah) {
        SequentialLockPolicy.orderedPlaylistForCategory(
            allAudios = audios,
            targetType = AudioTargetType.QURAN,
            minHafalanSurah = prefs.minHafalanSurah,
            maxHafalanSurah = prefs.maxHafalanSurah
        )
    }
    val orderedMutun = remember(audios, prefs.minHafalanSurah, prefs.maxHafalanSurah) {
        SequentialLockPolicy.orderedPlaylistForCategory(
            allAudios = audios,
            targetType = AudioTargetType.MUTUN,
            minHafalanSurah = prefs.minHafalanSurah,
            maxHafalanSurah = prefs.maxHafalanSurah
        )
    }
    val orderedGeneral = remember(audios, prefs.minHafalanSurah, prefs.maxHafalanSurah) {
        SequentialLockPolicy.orderedPlaylistForCategory(
            allAudios = audios,
            targetType = AudioTargetType.GENERAL,
            minHafalanSurah = prefs.minHafalanSurah,
            maxHafalanSurah = prefs.maxHafalanSurah
        )
    }

    val filteredAudios = remember(audios, selectedType) {
        if (selectedType == null) audios else audios.filter { it.targetType == selectedType }
    }

    val infoBannerCard: @Composable () -> Unit = {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            )
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudQueue,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Sumber Audio Al-Qur'an & Mutun",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "• Al-Qur'an (114 Surah) sudah otomatis terisi dari QuranicAudio (Mishari Rashid al-'Afasy).\n" +
                            "• Untuk Mutun atau audio tambahan, ketuk \"+ Link\" dan tempel link MP3 langsung atau link Google Drive.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    val emptyAudioCard: @Composable () -> Unit = {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.Headphones,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Belum ada audio tersimpan",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Tambahkan link MP3/M4A murottal atau rekaman mutun dari Google Drive Anda.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    val audioRowItem: @Composable (DriveAudioEntity) -> Unit = { audio ->
        val targetName = when (audio.targetType) {
            AudioTargetType.QURAN -> audio.surahNumber?.let { num ->
                surahMap[num]?.let { "Surah ${it.surahNumber}. ${it.nameLatin}" }
            } ?: "Al-Qur'an"
            AudioTargetType.MUTUN -> audio.mutunId?.let { id ->
                mutunMap[id]?.title
            } ?: "Mutun"
            AudioTargetType.GENERAL -> "Umum"
        }
        val playCount = prefs.audioPlayCounts[audio.id] ?: 0
        val subtitle = buildString {
            append(targetName)
            if (audio.reciterOrSource.isNotBlank()) {
                append(" • ")
                append(audio.reciterOrSource)
            }
            append(" • Diulang ${playCount}x")
        }
        val categoryQueue = when (audio.targetType) {
            AudioTargetType.QURAN -> orderedQuran
            AudioTargetType.MUTUN -> orderedMutun
            AudioTargetType.GENERAL -> orderedGeneral
        }
        val idxInQueue = categoryQueue.indexOfFirst { it.id == audio.id }
        val isLocked = if (!prefs.sequentialLockEnabled) {
            false
        } else {
            idxInQueue < 0 || !SequentialLockPolicy.isUnlocked(
                categoryQueue,
                idxInQueue,
                prefs.completedAudioIds,
                prefs.sequentialLockEnabled
            )
        }
        val isCompleted = audio.id in prefs.completedAudioIds

        DriveAudioRow(
            audio = audio,
            isCurrentTrack = activeAudioId == audio.id,
            isPlaying = isAudioPlaying,
            onPlayClick = { onPlayAudio(audio, categoryQueue) },
            onDeleteClick = { onDeleteAudio(audio) },
            subtitleOverride = subtitle,
            isLocked = isLocked,
            isCompleted = isCompleted
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (layoutClass.useTwoPaneLayout) 20.dp else 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedType == null,
                    onClick = { selectedType = null },
                    label = { Text("Semua (${audios.size})") }
                )
                AudioTargetType.entries.forEach { type ->
                    FilterChip(
                        selected = selectedType == type,
                        onClick = { selectedType = if (selectedType == type) null else type },
                        label = { Text(type.labelId) }
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            FilledTonalButton(onClick = onOpenAddAudio) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Link")
            }
        }

        if (layoutClass.useTwoPaneLayout) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    infoBannerCard()
                }
                if (filteredAudios.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        emptyAudioCard()
                    }
                } else {
                    items(
                        items = filteredAudios,
                        key = { it.id },
                        contentType = { "library_audio" }
                    ) { audio ->
                        audioRowItem(audio)
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxHeight()
                        .let { if (layoutClass == ScreenLayoutClass.MEDIUM) it.widthIn(max = 700.dp) else it.fillMaxWidth() },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item { infoBannerCard() }
                    if (filteredAudios.isEmpty()) {
                        item { emptyAudioCard() }
                    } else {
                        items(
                            items = filteredAudios,
                            key = { it.id },
                            contentType = { "library_audio" }
                        ) { audio ->
                            audioRowItem(audio)
                        }
                    }
                }
            }
        }
    }
}
