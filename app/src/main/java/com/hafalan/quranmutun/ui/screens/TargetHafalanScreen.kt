package com.hafalan.quranmutun.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hafalan.quranmutun.data.local.DriveAudioEntity
import com.hafalan.quranmutun.data.local.ListeningPreferences
import com.hafalan.quranmutun.data.local.MutunItemEntity
import com.hafalan.quranmutun.data.local.SurahProgressEntity
import com.hafalan.quranmutun.data.model.AudioTargetType
import com.hafalan.quranmutun.player.SequentialLockPolicy
import com.hafalan.quranmutun.ui.components.formatDuration
import com.hafalan.quranmutun.ui.theme.ScreenLayoutClass
import com.hafalan.quranmutun.ui.viewmodel.AppUpdateUiState
import com.hafalan.quranmutun.ui.viewmodel.SyncUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TargetHafalanScreen(
    surahs: List<SurahProgressEntity>,
    mutunItems: List<MutunItemEntity>,
    audios: List<DriveAudioEntity>,
    prefs: ListeningPreferences,
    syncState: SyncUiState,
    updateState: AppUpdateUiState,
    layoutClass: ScreenLayoutClass,
    activeAudioId: Long?,
    isAudioPlaying: Boolean,
    onSetHafalanRange: (Int, Int) -> Unit,
    onSetSequentialLock: (Boolean) -> Unit,
    onSaveSyncConfig: (String, String, Boolean) -> Unit,
    onTestSyncConnection: () -> Unit,
    onPushToMySql: () -> Unit,
    onPullFromMySql: () -> Unit,
    onChangePassword: (String, String, String, (Boolean) -> Unit) -> Unit,
    onLogout: () -> Unit,
    onCheckAppUpdate: () -> Unit,
    onAddAudioForSurah: (SurahProgressEntity) -> Unit,
    onAddAudioForMutun: (MutunItemEntity) -> Unit,
    onUpdateMutunDetails: (MutunItemEntity, String, String, String) -> Unit,
    onAddCustomMutun: (String, String, String) -> Unit,
    onDeleteMutun: (MutunItemEntity) -> Unit,
    onResetStats: () -> Unit,
    onPlayAudio: (DriveAudioEntity, List<DriveAudioEntity>) -> Unit
) {
    var pickingFromSurah by remember { mutableStateOf(false) }
    var pickingToSurah by remember { mutableStateOf(false) }
    var editingMutun by remember { mutableStateOf<MutunItemEntity?>(null) }
    var showAddMutunDialog by remember { mutableStateOf(false) }
    var showResetStatsDialog by remember { mutableStateOf(false) }
    var showSyncConfigDialog by remember { mutableStateOf(false) }
    var showConfirmPullDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showConfirmLogoutDialog by remember { mutableStateOf(false) }

    val targetSurahs = remember(surahs, prefs.minHafalanSurah, prefs.maxHafalanSurah) {
        surahs.filter { it.surahNumber in prefs.minHafalanSurah..prefs.maxHafalanSurah }
    }
    val audiosBySurah = remember(audios) {
        audios.filter { it.surahNumber != null }.groupBy { it.surahNumber!! }
    }
    val audiosByMutun = remember(audios) {
        audios.filter { it.mutunId != null }.groupBy { it.mutunId!! }
    }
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

    val fromSurah = surahs.find { it.surahNumber == prefs.minHafalanSurah }
    val toSurah = surahs.find { it.surahNumber == prefs.maxHafalanSurah }
    val totalQuranPlays = remember(audios, prefs.audioPlayCounts) {
        audios.filter { it.targetType == AudioTargetType.QURAN }
            .sumOf { prefs.audioPlayCounts[it.id] ?: 0 }
    }
    val totalMutunPlays = remember(audios, prefs.audioPlayCounts) {
        audios.filter { it.targetType == AudioTargetType.MUTUN }
            .sumOf { prefs.audioPlayCounts[it.id] ?: 0 }
    }

    val statsCard: @Composable () -> Unit = {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Rekap Pengulangan Saya",
                        style = MaterialTheme.typography.titleMedium
                    )
                    TextButton(onClick = { showResetStatsDialog = true }) {
                        Text("Reset")
                    }
                }
                Text(
                    text = "Al-Qur'an: ${prefs.quranCycleCount}x khatam urutan (${totalQuranPlays}x putar surah)",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Mutun Ilmiah: ${prefs.mutunCycleCount}x khatam urutan (${totalMutunPlays}x putar mutun)",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }

    val rangeCard: @Composable () -> Unit = {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Batas Hafalan Al-Qur'an Saya",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Text(
                    text = "Atur rentang surah yang ingin Anda muroja'ah. Saat ini: ${fromSurah?.nameLatin ?: "Surah ${prefs.minHafalanSurah}"} sampai ${toSurah?.nameLatin ?: "Surah ${prefs.maxHafalanSurah}"}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { pickingFromSurah = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Dari Surah",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = fromSurah?.let { "${it.surahNumber}. ${it.nameLatin}" }
                                    ?: "Surah ${prefs.minHafalanSurah}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                    }

                    OutlinedButton(
                        onClick = { pickingToSurah = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sampai Surah",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = toSurah?.let { "${it.surahNumber}. ${it.nameLatin}" }
                                    ?: "Surah ${prefs.maxHafalanSurah}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Muraja'ah Berurutan",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = if (prefs.sequentialLockEnabled) {
                                "Aktif: surah/mutun berikutnya dikunci sebelum tuntas"
                            } else {
                                "Nonaktif: bebas loncat langsung ke surah/mutun mana saja"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.sequentialLockEnabled,
                        onCheckedChange = onSetSequentialLock
                    )
                }
            }
        }
    }

    val syncCard: @Composable () -> Unit = {
        MySqlSyncCard(
            syncState = syncState,
            updateState = updateState,
            onOpenConfig = { showSyncConfigDialog = true },
            onToggleAutoSync = { enabled ->
                onSaveSyncConfig(
                    syncState.prefs.endpointUrl,
                    syncState.prefs.apiToken,
                    enabled
                )
            },
            onPush = onPushToMySql,
            onPull = { showConfirmPullDialog = true },
            onOpenChangePassword = { showChangePasswordDialog = true },
            onRequestLogout = { showConfirmLogoutDialog = true },
            onCheckAppUpdate = onCheckAppUpdate
        )
    }

    val targetItemsBlock: LazyListScope.() -> Unit = {
        item {
            val readyCount = targetSurahs.count { audiosBySurah[it.surahNumber].orEmpty().isNotEmpty() }
            Text(
                text = "Surah Hafalan ($readyCount/${targetSurahs.size} sudah punya audio)",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(
            items = targetSurahs,
            key = { "target-surah-${it.surahNumber}" },
            contentType = { "target_surah" }
        ) { surah ->
            val surahAudios = audiosBySurah[surah.surahNumber].orEmpty()
            val firstAudio = surahAudios.firstOrNull()
            val firstIdx = firstAudio?.let { audio -> orderedQuran.indexOfFirst { it.id == audio.id } } ?: -1
            val isUnlocked = firstIdx >= 0 && SequentialLockPolicy.isUnlocked(
                orderedQuran,
                firstIdx,
                prefs.completedAudioIds,
                prefs.sequentialLockEnabled
            )
            val isCompleted = firstAudio != null && firstAudio.id in prefs.completedAudioIds
            val isPlayingThis = firstAudio != null && activeAudioId == firstAudio.id && isAudioPlaying

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = surah.surahNumber.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = surah.nameLatin,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = surah.nameArabic,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        val surahPlayCount = surahAudios.sumOf { prefs.audioPlayCounts[it.id] ?: 0 }
                        val savedSurahPos = surahAudios.firstOrNull()?.let { prefs.audioPositionsMs[it.id] ?: 0L } ?: 0L
                        Text(
                            text = if (surahAudios.isEmpty()) {
                                "${surah.totalVerses} ayat • Diulang ${surahPlayCount}x"
                            } else if (savedSurahPos > 0L) {
                                "${surahAudios.size} audio • Lanjut ${formatDuration(savedSurahPos)} • Diulang ${surahPlayCount}x"
                            } else {
                                "${surahAudios.size} audio Drive • Diulang ${surahPlayCount}x"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (surahAudios.isEmpty()) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }

                    if (firstAudio != null) {
                        IconButton(onClick = { onPlayAudio(firstAudio, orderedQuran) }) {
                            Icon(
                                imageVector = when {
                                    !isUnlocked -> Icons.Rounded.Lock
                                    isPlayingThis -> Icons.Rounded.Pause
                                    isCompleted -> Icons.Rounded.CheckCircle
                                    else -> Icons.Rounded.PlayArrow
                                },
                                contentDescription = "Putar ${surah.nameLatin}",
                                tint = if (isUnlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onAddAudioForSurah(surah) }) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Tambah audio lagi",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        FilledTonalButton(onClick = { onAddAudioForSurah(surah) }) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Link Drive")
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AutoStories,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Audio Mutun Ilmiah",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                TextButton(onClick = { showAddMutunDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tambah Mutun")
                }
            }
        }

        items(
            items = mutunItems,
            key = { "target-mutun-${it.id}" },
            contentType = { "target_mutun" }
        ) { mutun ->
            val mutunAudios = audiosByMutun[mutun.id].orEmpty()
            val firstAudio = mutunAudios.firstOrNull()
            val firstIdx = firstAudio?.let { audio -> orderedMutun.indexOfFirst { it.id == audio.id } } ?: -1
            val isUnlocked = firstIdx >= 0 && SequentialLockPolicy.isUnlocked(
                orderedMutun,
                firstIdx,
                prefs.completedAudioIds,
                prefs.sequentialLockEnabled
            )
            val isCompleted = firstAudio != null && firstAudio.id in prefs.completedAudioIds
            val isPlayingThis = firstAudio != null && activeAudioId == firstAudio.id && isAudioPlaying

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (firstAudio != null) {
                            onPlayAudio(firstAudio, orderedMutun)
                        } else {
                            onAddAudioForMutun(mutun)
                        }
                    },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mutun.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val mutunPlayCount = mutunAudios.sumOf { prefs.audioPlayCounts[it.id] ?: 0 }
                        val savedMutunPos = mutunAudios.firstOrNull()?.let { prefs.audioPositionsMs[it.id] ?: 0L } ?: 0L
                        Text(
                            text = if (mutunAudios.isEmpty()) {
                                "${mutun.category} • Diulang ${mutunPlayCount}x"
                            } else if (savedMutunPos > 0L) {
                                "${mutun.category} • Lanjut ${formatDuration(savedMutunPos)} • Diulang ${mutunPlayCount}x"
                            } else {
                                "${mutun.category} • ${mutunAudios.size} audio • Diulang ${mutunPlayCount}x"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { editingMutun = mutun }) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit judul mutun",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (firstAudio != null) {
                        Surface(
                            shape = CircleShape,
                            color = if (isUnlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ) {
                            IconButton(onClick = { onPlayAudio(firstAudio, orderedMutun) }) {
                                Icon(
                                    imageVector = when {
                                        !isUnlocked -> Icons.Rounded.Lock
                                        isPlayingThis -> Icons.Rounded.Pause
                                        isCompleted -> Icons.Rounded.CheckCircle
                                        else -> Icons.Rounded.PlayArrow
                                    },
                                    contentDescription = "Putar ${mutun.title}",
                                    tint = if (isUnlocked) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { onAddAudioForMutun(mutun) }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Tambah audio")
                        }
                    } else {
                        FilledTonalButton(onClick = { onAddAudioForMutun(mutun) }) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Link Drive")
                        }
                    }
                }
            }
        }
    }

    if (layoutClass.useTwoPaneLayout) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(0.43f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                statsCard()
                rangeCard()
                syncCard()
            }

            LazyColumn(
                modifier = Modifier
                    .weight(0.57f)
                    .fillMaxHeight(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = targetItemsBlock
            )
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
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item { statsCard() }
                item { rangeCard() }
                item { syncCard() }
                targetItemsBlock()
            }
        }
    }

    editingMutun?.let { target ->
        EditMutunTitleDialog(
            initialTitle = target.title,
            initialCategory = target.category,
            initialAuthor = target.author,
            isNew = false,
            onDismiss = { editingMutun = null },
            onSave = { title, category, author ->
                onUpdateMutunDetails(target, title, category, author)
                editingMutun = null
            },
            onDelete = {
                onDeleteMutun(target)
                editingMutun = null
            }
        )
    }

    if (showAddMutunDialog) {
        EditMutunTitleDialog(
            initialTitle = "",
            initialCategory = "Umum",
            initialAuthor = "",
            isNew = true,
            onDismiss = { showAddMutunDialog = false },
            onSave = { title, category, author ->
                onAddCustomMutun(title, category, author)
                showAddMutunDialog = false
            },
            onDelete = null
        )
    }

    if (showResetStatsDialog) {
        AlertDialog(
            onDismissRequest = { showResetStatsDialog = false },
            title = { Text("Reset Catatan Pengulangan?") },
            text = { Text("Jumlah putar per surah/mutun dan jumlah khatam urutan akan kembali ke 0.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showResetStatsDialog = false
                        onResetStats()
                    }
                ) {
                    Text("Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetStatsDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (pickingFromSurah) {
        SurahPickerDialog(
            title = "Pilih Dari Surah",
            surahs = surahs,
            selectedNumber = prefs.minHafalanSurah,
            onDismiss = { pickingFromSurah = false },
            onSelect = { num ->
                val newMax = maxOf(num, prefs.maxHafalanSurah)
                onSetHafalanRange(num, newMax)
                pickingFromSurah = false
            }
        )
    }

    if (pickingToSurah) {
        SurahPickerDialog(
            title = "Pilih Sampai Surah",
            surahs = surahs,
            selectedNumber = prefs.maxHafalanSurah,
            onDismiss = { pickingToSurah = false },
            onSelect = { num ->
                val newMin = minOf(prefs.minHafalanSurah, num)
                onSetHafalanRange(newMin, num)
                pickingToSurah = false
            }
        )
    }

    if (showSyncConfigDialog) {
        SyncConfigDialog(
            initialEndpointUrl = syncState.prefs.endpointUrl,
            initialApiToken = syncState.prefs.apiToken,
            initialAutoSync = syncState.prefs.autoSyncEnabled,
            isBusy = syncState.isSyncing,
            statusMessage = syncState.statusMessage,
            onDismiss = { showSyncConfigDialog = false },
            onSave = { url, token, autoSync ->
                onSaveSyncConfig(url, token, autoSync)
                showSyncConfigDialog = false
            },
            onSaveAndTest = { url, token, autoSync ->
                onSaveSyncConfig(url, token, autoSync)
                onTestSyncConnection()
            }
        )
    }

    if (showConfirmPullDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmPullDialog = false },
            title = { Text("Pulihkan Progres dari MySQL?") },
            text = {
                Text(
                    "Data progres hafalan, mutun, catatan pengulangan, dan daftar link audio di HP ini akan diganti dengan data terakhir yang tersimpan di database MySQL."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmPullDialog = false
                        onPullFromMySql()
                    }
                ) {
                    Text("Pulihkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmPullDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showChangePasswordDialog) {
        ChangePasswordDialog(
            onDismiss = { showChangePasswordDialog = false },
            onSubmit = { currentPass, newPass, confirmPass ->
                onChangePassword(currentPass, newPass, confirmPass) { success ->
                    if (success) showChangePasswordDialog = false
                }
            }
        )
    }

    if (showConfirmLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmLogoutDialog = false },
            title = { Text("Keluar dari Akun?") },
            text = {
                Text(
                    "Progres terbaru akan disinkronkan ke MySQL sebelum keluar. Anda dapat masuk kembali kapan saja menggunakan username & password Anda."
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showConfirmLogoutDialog = false
                        onLogout()
                    }
                ) {
                    Text("Keluar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmLogoutDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun MySqlSyncCard(
    syncState: SyncUiState,
    updateState: AppUpdateUiState,
    onOpenConfig: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onPush: () -> Unit,
    onPull: () -> Unit,
    onOpenChangePassword: () -> Unit,
    onRequestLogout: () -> Unit,
    onCheckAppUpdate: () -> Unit
) {
    val isConfigured = syncState.prefs.apiToken.isNotBlank()
    val lastSyncLabel = remember(syncState.prefs.lastCloudSyncAt) {
        if (syncState.prefs.lastCloudSyncAt <= 0L) {
            "Belum pernah disimpan ke MySQL"
        } else {
            val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
            "Terakhir sync: ${fmt.format(Date(syncState.prefs.lastCloudSyncAt))}"
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudDone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Backup MySQL (elmumtaz.web-id.id)",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onOpenConfig) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Atur koneksi MySQL"
                    )
                }
            }

            Text(
                text = if (isConfigured) {
                    val userLabel = syncState.prefs.loggedInUsername.takeIf { it.isNotBlank() }?.let { "Akun: $it • " } ?: ""
                    "$userLabel$lastSyncLabel"
                } else {
                    "Token API belum diisi. Ketuk ikon gir untuk menghubungkan ke database MySQL baru Anda."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            syncState.statusMessage?.takeIf { it.isNotBlank() }?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Auto-sync saat progres berubah",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = syncState.prefs.autoSyncEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled && !isConfigured) {
                            onOpenConfig()
                        } else {
                            onToggleAutoSync(enabled)
                        }
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { if (isConfigured) onPush() else onOpenConfig() },
                    enabled = !syncState.isSyncing,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (syncState.isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.CloudUpload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Simpan ke MySQL", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = { if (isConfigured) onPull() else onOpenConfig() },
                    enabled = !syncState.isSyncing,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudDownload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pulihkan", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onOpenChangePassword) {
                    Text("Ganti Password")
                }
                TextButton(
                    onClick = onRequestLogout,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Keluar (Logout)")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Versi Aplikasi: v${updateState.currentVersionName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    updateState.statusText?.takeIf { it.isNotBlank() }?.let { status ->
                        Text(
                            text = status,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                TextButton(
                    onClick = onCheckAppUpdate,
                    enabled = !updateState.isChecking && !updateState.isDownloading
                ) {
                    Text(
                        when {
                            updateState.isChecking -> "Mengecek..."
                            updateState.availableUpdate != null -> "Update v${updateState.availableUpdate.versionName}"
                            else -> "Cek Update"
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ChangePasswordDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, String, String) -> Unit
) {
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ganti Password Akun") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = currentPassword,
                    onValueChange = { currentPassword = it },
                    label = { Text("Password Saat Ini") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = { Text("Password Baru (min. 4 karakter)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text("Konfirmasi Password Baru") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = currentPassword.isNotEmpty() && newPassword.length >= 4 && confirmPassword.isNotEmpty(),
                onClick = { onSubmit(currentPassword, newPassword, confirmPassword) }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
private fun SyncConfigDialog(
    initialEndpointUrl: String,
    initialApiToken: String,
    initialAutoSync: Boolean,
    isBusy: Boolean,
    statusMessage: String?,
    onDismiss: () -> Unit,
    onSave: (String, String, Boolean) -> Unit,
    onSaveAndTest: (String, String, Boolean) -> Unit
) {
    var endpointUrl by remember(initialEndpointUrl) { mutableStateOf(initialEndpointUrl) }
    var apiToken by remember(initialApiToken) { mutableStateOf(initialApiToken) }
    var autoSync by remember(initialAutoSync) { mutableStateOf(initialAutoSync) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pengaturan Database MySQL") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Masukkan URL endpoint PHP dan api_token dari file config.php di cPanel Anda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = endpointUrl,
                    onValueChange = { endpointUrl = it },
                    label = { Text("URL Endpoint sync.php") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apiToken,
                    onValueChange = { apiToken = it },
                    label = { Text("Token API (api_token)") },
                    placeholder = { Text("Samakan dengan config.php") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Auto-sync otomatis",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(
                        checked = autoSync,
                        onCheckedChange = { autoSync = it }
                    )
                }
                statusMessage?.takeIf { it.isNotBlank() }?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                OutlinedButton(
                    onClick = { onSaveAndTest(endpointUrl, apiToken, autoSync) },
                    enabled = !isBusy && apiToken.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isBusy) "Menghubungkan..." else "Tes Koneksi Server")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(endpointUrl, apiToken, autoSync) }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )
}

@Composable
private fun SurahPickerDialog(
    title: String,
    surahs: List<SurahProgressEntity>,
    selectedNumber: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
            ) {
                items(
                    items = surahs,
                    key = { it.surahNumber },
                    contentType = { "surah_picker" }
                ) { s ->
                    val isSelected = s.surahNumber == selectedNumber
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(s.surahNumber) }
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${s.surahNumber}. ${s.nameLatin}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = s.nameArabic,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )
}

@Composable
private fun EditMutunTitleDialog(
    initialTitle: String,
    initialCategory: String,
    initialAuthor: String,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit,
    onDelete: (() -> Unit)?
) {
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }
    var category by remember(initialCategory) { mutableStateOf(initialCategory) }
    var author by remember(initialAuthor) { mutableStateOf(initialAuthor) }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Tambah Mutun Ilmiah" else "Edit Judul Mutun") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul Mutun *") },
                    placeholder = { Text("Contoh: Mandzumah Al-Baiquniyah") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Bidang / Kategori") },
                    placeholder = { Text("Contoh: Tajwid, Hadits, Aqidah") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = author,
                    onValueChange = { author = it },
                    label = { Text("Penulis / Keterangan (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (onDelete != null) {
                    TextButton(
                        onClick = { confirmDelete = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Hapus Mutun Ini")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = { onSave(title, category, author) }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Hapus Mutun?") },
            text = { Text("Kitab \"$initialTitle\" akan dihapus dari daftar hafalan Anda.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    }
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Batal")
                }
            }
        )
    }
}
