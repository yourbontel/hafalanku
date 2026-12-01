package com.hafalan.quranmutun.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hafalan.quranmutun.data.model.BelajarMutunBab
import com.hafalan.quranmutun.data.model.BelajarMutunBait
import com.hafalan.quranmutun.data.model.BelajarMutunKitab
import com.hafalan.quranmutun.data.model.BelajarMutunMatan
import com.hafalan.quranmutun.data.model.BelajarMutunProgress
import com.hafalan.quranmutun.data.model.LoopMode
import com.hafalan.quranmutun.player.AudioPlayerState
import com.hafalan.quranmutun.player.PlaybackProgressState
import com.hafalan.quranmutun.ui.components.formatDuration
import com.hafalan.quranmutun.ui.theme.EmeraldLight
import com.hafalan.quranmutun.ui.theme.EmeraldPrimary
import com.hafalan.quranmutun.ui.theme.ScreenLayoutClass
import kotlinx.coroutines.flow.StateFlow

private val ReaderSpeedOptions = listOf(0.75f, 1.0f, 1.25f, 1.5f)

@Composable
fun BelajarMutunScreen(
    matans: List<BelajarMutunMatan>,
    progress: BelajarMutunProgress,
    layoutClass: ScreenLayoutClass,
    audioState: AudioPlayerState,
    progressFlow: StateFlow<PlaybackProgressState>,
    selectedMatanId: String?,
    selectedKitabId: String?,
    selectedBabId: String?,
    onSelectMatan: (String?) -> Unit,
    onSelectKitab: (String?) -> Unit,
    onSelectBab: (String?) -> Unit,
    onPlayBab: (BelajarMutunKitab, BelajarMutunBab) -> Unit,
    onSeekToBait: (BelajarMutunKitab, BelajarMutunBab, Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSetLoopMode: (LoopMode) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onToggleMemorized: (String) -> Unit,
    onSaveNote: (String, String) -> Unit,
    onSetArabicFontScale: (Float) -> Unit,
    onSetAutoAdvanceBab: (Boolean) -> Unit,
    onOpenDrivingMode: () -> Unit
) {
    val selectedMatan = remember(matans, selectedMatanId) {
        matans.firstOrNull { it.id == selectedMatanId }
    }
    val selectedKitab = remember(selectedMatan, selectedKitabId) {
        selectedMatan?.kitabs?.firstOrNull { it.id == selectedKitabId }
    }
    val selectedBab = remember(selectedKitab, selectedBabId) {
        selectedKitab?.babs?.firstOrNull { it.id == selectedBabId }
    }

    BackHandler(enabled = selectedBab != null || selectedKitab != null || selectedMatan != null) {
        when {
            selectedBab != null -> onSelectBab(null)
            selectedKitab != null -> onSelectKitab(null)
            selectedMatan != null -> onSelectMatan(null)
        }
    }

    when {
        selectedMatan != null && selectedKitab != null && selectedBab != null -> {
            BelajarMutunBabReader(
                kitab = selectedKitab,
                bab = selectedBab,
                progress = progress,
                layoutClass = layoutClass,
                audioState = audioState,
                progressFlow = progressFlow,
                onBack = { onSelectBab(null) },
                onSelectSiblingBab = { nextBab -> onSelectBab(nextBab.id) },
                onPlayBab = { targetBab -> onPlayBab(selectedKitab, targetBab) },
                onSeekToBait = { targetBab, startMs -> onSeekToBait(selectedKitab, targetBab, startMs) },
                onTogglePlayPause = onTogglePlayPause,
                onSetLoopMode = onSetLoopMode,
                onSetSpeed = onSetSpeed,
                onToggleMemorized = { onToggleMemorized(selectedBab.id) },
                onSaveNote = { note -> onSaveNote(selectedBab.id, note) },
                onSetArabicFontScale = onSetArabicFontScale,
                onSetAutoAdvanceBab = onSetAutoAdvanceBab,
                onOpenDrivingMode = onOpenDrivingMode
            )
        }

        selectedMatan != null && selectedKitab != null -> {
            BelajarMutunBabList(
                kitab = selectedKitab,
                progress = progress,
                layoutClass = layoutClass,
                audioState = audioState,
                onBack = { onSelectKitab(null) },
                onOpenBab = { bab -> onSelectBab(bab.id) },
                onPlayBab = { bab -> onPlayBab(selectedKitab, bab) },
                onToggleMemorized = onToggleMemorized
            )
        }

        selectedMatan != null -> {
            BelajarMutunKitabList(
                matan = selectedMatan,
                progress = progress,
                layoutClass = layoutClass,
                audioState = audioState,
                onBack = { onSelectMatan(null) },
                onOpenKitab = { kitab -> onSelectKitab(kitab.id) },
                onOpenBab = { kitab, bab ->
                    onSelectKitab(kitab.id)
                    onSelectBab(bab.id)
                },
                onPlayBab = onPlayBab,
                onToggleMemorized = onToggleMemorized
            )
        }

        else -> {
            BelajarMutunMatanList(
                matans = matans,
                progress = progress,
                layoutClass = layoutClass,
                onOpenMatan = { matan -> onSelectMatan(matan.id) }
            )
        }
    }
}

@Composable
private fun BelajarMutunMatanList(
    matans: List<BelajarMutunMatan>,
    progress: BelajarMutunProgress,
    layoutClass: ScreenLayoutClass,
    onOpenMatan: (BelajarMutunMatan) -> Unit
) {
    val maxWidth = if (layoutClass.useNavigationRail) 820.dp else 700.dp
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = maxWidth)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.linearGradient(listOf(EmeraldPrimary, EmeraldLight)))
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Belajar Mutun (Per Bab)",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                        Text(
                            text = "Baca teks Arab berharakat lengkap sambil mendengarkan audio Google Drive per bab. Bebas pilih bab mana saja dan terpisah dari Muraja'ah Berurutan.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }

            if (matans.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = "Katalog mutun sedang disiapkan atau belum tersedia.",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            } else {
                items(matans, key = { it.id }) { matan ->
                    val allBabs = remember(matan) { matan.kitabs.flatMap { it.babs } }
                    val memorizedCount = allBabs.count { it.id in progress.memorizedBabIds }
                    val totalBaits = allBabs.sumOf { it.baits.size }
                    val fraction = if (allBabs.isEmpty()) 0f else memorizedCount.toFloat() / allBabs.size

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenMatan(matan) },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = "Fiqih Hanbali • Bebas Urutan",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = matan.arabicTitle,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = matan.indonesianTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${matan.kitabs.size} Kitab • ${allBabs.size} Bab • $totalBaits Bait",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoStories,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            LinearProgressIndicator(
                                progress = { fraction.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$memorizedCount / ${allBabs.size} Bab sudah hafal",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Buka Kitab →",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BelajarMutunKitabList(
    matan: BelajarMutunMatan,
    progress: BelajarMutunProgress,
    layoutClass: ScreenLayoutClass,
    audioState: AudioPlayerState,
    onBack: () -> Unit,
    onOpenKitab: (BelajarMutunKitab) -> Unit,
    onOpenBab: (BelajarMutunKitab, BelajarMutunBab) -> Unit,
    onPlayBab: (BelajarMutunKitab, BelajarMutunBab) -> Unit,
    onToggleMemorized: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val trimmedQuery = searchQuery.trim()
    val matchingBabs = remember(matan, trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            emptyList()
        } else {
            matan.kitabs.flatMap { kitab ->
                kitab.babs.filter { bab ->
                    bab.arabicTitle.contains(trimmedQuery, ignoreCase = true) ||
                        bab.indonesianSubtitle.contains(trimmedQuery, ignoreCase = true) ||
                        kitab.arabicTitle.contains(trimmedQuery, ignoreCase = true) ||
                        kitab.indonesianSubtitle.contains(trimmedQuery, ignoreCase = true)
                }.map { bab -> kitab to bab }
            }
        }
    }

    val maxWidth = if (layoutClass.useNavigationRail) 860.dp else 700.dp
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = maxWidth)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = matan.indonesianTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = matan.arabicTitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari nama bab (misal: Wudhu, Shalat Jumat, Fidyah)...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Hapus pencarian")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (trimmedQuery.isNotEmpty()) {
                item {
                    Text(
                        text = "Hasil Pencarian (${matchingBabs.size} bab)",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                if (matchingBabs.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = "Tidak ada bab yang cocok dengan \"$trimmedQuery\".",
                                modifier = Modifier.padding(16.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(matchingBabs, key = { it.second.id }) { (kitab, bab) ->
                        BabListRowCard(
                            bab = bab,
                            kitabLabel = kitab.indonesianSubtitle,
                            isMemorized = bab.id in progress.memorizedBabIds,
                            playCount = progress.babPlayCounts[bab.id] ?: 0,
                            isCurrentTrack = audioState.currentAudio?.id == bab.stableAudioId,
                            isPlaying = audioState.isPlaying,
                            onOpen = { onOpenBab(kitab, bab) },
                            onPlay = { onPlayBab(kitab, bab) },
                            onToggleMemorized = { onToggleMemorized(bab.id) }
                        )
                    }
                }
            } else {
                items(matan.kitabs, key = { it.id }) { kitab ->
                    val memorizedInKitab = kitab.babs.count { it.id in progress.memorizedBabIds }
                    val baitCount = kitab.babs.sumOf { it.baits.size }
                    val fraction = if (kitab.babs.isEmpty()) 0f else memorizedInKitab.toFloat() / kitab.babs.size

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenKitab(kitab) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = kitab.numberLabel,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = kitab.arabicTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = kitab.indonesianSubtitle,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "${kitab.babs.size} Bab • $baitCount Bait • $memorizedInKitab hafal",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.MenuBook,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            LinearProgressIndicator(
                                progress = { fraction.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BelajarMutunBabList(
    kitab: BelajarMutunKitab,
    progress: BelajarMutunProgress,
    layoutClass: ScreenLayoutClass,
    audioState: AudioPlayerState,
    onBack: () -> Unit,
    onOpenBab: (BelajarMutunBab) -> Unit,
    onPlayBab: (BelajarMutunBab) -> Unit,
    onToggleMemorized: (String) -> Unit
) {
    val maxWidth = if (layoutClass.useNavigationRail) 860.dp else 700.dp
    val memorizedCount = kitab.babs.count { it.id in progress.memorizedBabIds }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = maxWidth)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali ke daftar kitab"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${kitab.arabicTitle} — ${kitab.indonesianSubtitle}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$memorizedCount / ${kitab.babs.size} Bab sudah hafal",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            items(kitab.babs, key = { it.id }) { bab ->
                BabListRowCard(
                    bab = bab,
                    kitabLabel = null,
                    isMemorized = bab.id in progress.memorizedBabIds,
                    playCount = progress.babPlayCounts[bab.id] ?: 0,
                    isCurrentTrack = audioState.currentAudio?.id == bab.stableAudioId,
                    isPlaying = audioState.isPlaying,
                    onOpen = { onOpenBab(bab) },
                    onPlay = { onPlayBab(bab) },
                    onToggleMemorized = { onToggleMemorized(bab.id) }
                )
            }
        }
    }
}

@Composable
private fun BabListRowCard(
    bab: BelajarMutunBab,
    kitabLabel: String?,
    isMemorized: Boolean,
    playCount: Int,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onToggleMemorized: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrentTrack) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (isCurrentTrack) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                IconButton(onClick = onPlay) {
                    Icon(
                        imageVector = when {
                            isCurrentTrack && isPlaying -> Icons.Rounded.Pause
                            isCurrentTrack -> Icons.Rounded.GraphicEq
                            else -> Icons.Rounded.PlayArrow
                        },
                        contentDescription = "Putar ${bab.arabicTitle}",
                        tint = if (isCurrentTrack) Color.White else MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${bab.numberLabel}. ${bab.arabicTitle}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = bab.indonesianSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = buildString {
                    if (!kitabLabel.isNullOrBlank()) {
                        append(kitabLabel)
                        append(" • ")
                    }
                    append("${bab.baits.size} bait")
                    if (playCount > 0) {
                        append(" • Diputar ${playCount}x")
                    }
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onToggleMemorized) {
                Icon(
                    imageVector = if (isMemorized) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (isMemorized) "Sudah hafal" else "Tandai hafal",
                    tint = if (isMemorized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BelajarMutunBabReader(
    kitab: BelajarMutunKitab,
    bab: BelajarMutunBab,
    progress: BelajarMutunProgress,
    layoutClass: ScreenLayoutClass,
    audioState: AudioPlayerState,
    progressFlow: StateFlow<PlaybackProgressState>,
    onBack: () -> Unit,
    onSelectSiblingBab: (BelajarMutunBab) -> Unit,
    onPlayBab: (BelajarMutunBab) -> Unit,
    onSeekToBait: (BelajarMutunBab, Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSetLoopMode: (LoopMode) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onToggleMemorized: () -> Unit,
    onSaveNote: (String) -> Unit,
    onSetArabicFontScale: (Float) -> Unit,
    onSetAutoAdvanceBab: (Boolean) -> Unit,
    onOpenDrivingMode: () -> Unit
) {
    val isMemorized = bab.id in progress.memorizedBabIds
    val playCount = progress.babPlayCounts[bab.id] ?: 0
    val savedNote = progress.babNotes[bab.id].orEmpty()
    var noteDraft by remember(bab.id, savedNote) { mutableStateOf(savedNote) }

    val currentIndex = remember(kitab, bab) { kitab.babs.indexOfFirst { it.id == bab.id } }
    val prevBab = if (currentIndex > 0) kitab.babs[currentIndex - 1] else null
    val nextBab = if (currentIndex in 0 until kitab.babs.lastIndex) kitab.babs[currentIndex + 1] else null

    val isCurrentBabTrack = audioState.currentAudio?.id == bab.stableAudioId
    val playbackProgress by progressFlow.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var autoFollowActiveBait by remember { mutableStateOf(true) }

    val activeBaitIndex = remember(isCurrentBabTrack, audioState.isPlaying, playbackProgress.positionMs, bab.id) {
        if (isCurrentBabTrack && (audioState.isPlaying || playbackProgress.positionMs > 0L)) {
            bab.findActiveBaitIndex(playbackProgress.positionMs)
        } else {
            -1
        }
    }

    LaunchedEffect(bab.id, activeBaitIndex, autoFollowActiveBait) {
        if (autoFollowActiveBait && activeBaitIndex >= 0) {
            val targetLazyIndex = activeBaitIndex + 1 // offset 1 for header row
            val layoutInfo = listState.layoutInfo
            val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetLazyIndex }
            val viewportHeight = layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset
            val isComfortablyVisible = visibleItem != null &&
                visibleItem.offset >= layoutInfo.viewportStartOffset &&
                (visibleItem.offset + visibleItem.size) <= (layoutInfo.viewportStartOffset + viewportHeight)
            if (!isComfortablyVisible) {
                listState.animateScrollToItem(index = activeBaitIndex.coerceAtLeast(0))
            }
        }
    }

    val maxWidth = if (layoutClass.useNavigationRail) 900.dp else 720.dp

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header bar with Back, Font Scale, and Memorized button
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali ke daftar bab"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bab.arabicTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${bab.numberLabel}. ${bab.indonesianSubtitle} • ${bab.baits.size} bait",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = { onSetArabicFontScale(progress.arabicFontScale - 0.1f) },
                            enabled = progress.arabicFontScale > BelajarMutunProgress.MIN_FONT_SCALE,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("A-", fontWeight = FontWeight.Bold)
                        }
                        TextButton(
                            onClick = { onSetArabicFontScale(progress.arabicFontScale + 0.1f) },
                            enabled = progress.arabicFontScale < BelajarMutunProgress.MAX_FONT_SCALE,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("A+", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                FilterChip(
                    selected = isMemorized,
                    onClick = onToggleMemorized,
                    label = { Text(if (isMemorized) "Hafal" else "Tandai") },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isMemorized) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }
        }

        // Scrollable baits + notes
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .widthIn(max = maxWidth)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${kitab.arabicTitle} (${kitab.indonesianSubtitle})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Diputar ${playCount}x • Ketuk bait untuk putar",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            itemsIndexed(bab.baits) { index, bait ->
                ArabicBaitCard(
                    bait = bait,
                    fontScale = progress.arabicFontScale,
                    useTwoColumn = layoutClass.useNavigationRail || progress.arabicFontScale <= 1.05f,
                    isCurrentlyRecited = index == activeBaitIndex,
                    onClick = { onSeekToBait(bab, bait.startMs) }
                )
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Catatan Hafalan Bab Ini",
                            style = MaterialTheme.typography.titleMedium
                        )
                        OutlinedTextField(
                            value = noteDraft,
                            onValueChange = { noteDraft = it },
                            placeholder = { Text("Tulis catatan mutasyabihat / bait yang masih tertukar...") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                onClick = { onSaveNote(noteDraft) },
                                enabled = noteDraft.trim() != savedNote
                            ) {
                                Text("Simpan Catatan")
                            }
                        }
                    }
                }
            }
        }

        // Sticky Audio Control Bar for the current bab
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = maxWidth)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isCurrentBabTrack && audioState.errorMessage != null) {
                    Text(
                        text = audioState.errorMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isCurrentBabTrack && playbackProgress.durationMs > 0L) {
                    val ratio = (playbackProgress.positionMs.toFloat() / playbackProgress.durationMs).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { ratio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = {
                                if (prevBab != null) {
                                    onSelectSiblingBab(prevBab)
                                    if (audioState.isPlaying || isCurrentBabTrack) {
                                        onPlayBab(prevBab)
                                    }
                                }
                            },
                            enabled = prevBab != null,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Bab sebelumnya", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("Prev")
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Surface(
                            onClick = {
                                if (isCurrentBabTrack) {
                                    onTogglePlayPause()
                                } else {
                                    onPlayBab(bab)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isCurrentBabTrack && audioState.isBuffering) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isCurrentBabTrack && audioState.isPlaying) {
                                            Icons.Rounded.Pause
                                        } else {
                                            Icons.Rounded.PlayArrow
                                        },
                                        contentDescription = null,
                                        tint = Color.White
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        isCurrentBabTrack && audioState.isPlaying -> "Jeda"
                                        isCurrentBabTrack -> "Lanjut"
                                        else -> "Putar Bab"
                                    },
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        OutlinedButton(
                            onClick = {
                                if (nextBab != null) {
                                    onSelectSiblingBab(nextBab)
                                    if (audioState.isPlaying || isCurrentBabTrack) {
                                        onPlayBab(nextBab)
                                    }
                                }
                            },
                            enabled = nextBab != null,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Next")
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Bab berikutnya", modifier = Modifier.size(18.dp))
                        }
                    }

                    IconButton(onClick = onOpenDrivingMode) {
                        Icon(
                            imageVector = Icons.Rounded.DirectionsBike,
                            contentDescription = "Mode Motor",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isCurrentBabTrack && playbackProgress.durationMs > 0L) {
                        Text(
                            text = "${formatDuration(playbackProgress.positionMs)}/${formatDuration(playbackProgress.durationMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "Ulang:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LoopMode.entries.forEach { mode ->
                        FilterChip(
                            selected = audioState.loopMode == mode,
                            onClick = { onSetLoopMode(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                    Text(
                        text = "Speed:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ReaderSpeedOptions.forEach { speed ->
                        FilterChip(
                            selected = audioState.playbackSpeed == speed,
                            onClick = { onSetSpeed(speed) },
                            label = { Text("${speed}x") }
                        )
                    }
                    FilterChip(
                        selected = autoFollowActiveBait,
                        onClick = { autoFollowActiveBait = !autoFollowActiveBait },
                        label = {
                            Text(if (autoFollowActiveBait) "Ikuti Teks: ON" else "Ikuti Teks: OFF")
                        }
                    )
                    FilterChip(
                        selected = progress.autoAdvanceBab,
                        onClick = { onSetAutoAdvanceBab(!progress.autoAdvanceBab) },
                        label = {
                            Text(if (progress.autoAdvanceBab) "Auto-Lanjut: ON" else "Auto-Lanjut: OFF")
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ArabicBaitCard(
    bait: BelajarMutunBait,
    fontScale: Float,
    useTwoColumn: Boolean,
    isCurrentlyRecited: Boolean,
    onClick: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val additionColor = if (isDark) Color(0xFFFF8A80) else Color(0xFFC62828)
    val highlightColor = if (isDark) Color(0xFFF48FB1) else Color(0xFFAD1457)
    val baseTextColor = if (bait.isAddition) additionColor else MaterialTheme.colorScheme.onSurface
    val activeBorderColor = if (bait.isAddition) additionColor else MaterialTheme.colorScheme.primary

    val fontSizeSp = (19f * fontScale).sp
    val lineHeightSp = (33f * fontScale).sp

    val shadrStyled = remember(bait.shadr, bait.highlightTerms, baseTextColor, highlightColor) {
        buildHighlightedArabic(bait.shadr, bait.highlightTerms, baseTextColor, highlightColor)
    }
    val ajuzStyled = remember(bait.ajuz, bait.highlightTerms, baseTextColor, highlightColor) {
        buildHighlightedArabic(bait.ajuz, bait.highlightTerms, baseTextColor, highlightColor)
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!bait.sectionHeading.isNullOrBlank()) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        text = bait.sectionHeading,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                    )
                }
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(14.dp),
            border = when {
                isCurrentlyRecited -> BorderStroke(2.dp, activeBorderColor)
                bait.isAddition -> BorderStroke(1.dp, additionColor.copy(alpha = 0.45f))
                else -> null
            },
            colors = CardDefaults.cardColors(
                containerColor = when {
                    isCurrentlyRecited && bait.isAddition ->
                        additionColor.copy(alpha = if (isDark) 0.24f else 0.16f)
                    isCurrentlyRecited ->
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.55f else 0.72f)
                    bait.isAddition ->
                        additionColor.copy(alpha = 0.06f)
                    else ->
                        MaterialTheme.colorScheme.surface
                }
            )
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                if (useTwoColumn) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = shadrStyled,
                            fontSize = fontSizeSp,
                            lineHeight = lineHeightSp,
                            textAlign = TextAlign.Start,
                            modifier = Modifier.weight(1f)
                        )
                        BaitNumberBadge(
                            number = bait.number,
                            isAddition = bait.isAddition,
                            isActive = isCurrentlyRecited,
                            additionColor = additionColor,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        Text(
                            text = ajuzStyled,
                            fontSize = fontSizeSp,
                            lineHeight = lineHeightSp,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BaitNumberBadge(
                                number = bait.number,
                                isAddition = bait.isAddition,
                                isActive = isCurrentlyRecited,
                                additionColor = additionColor
                            )
                            if (bait.isAddition) {
                                Text(
                                    text = "إضافة",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = additionColor,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Text(
                            text = shadrStyled,
                            fontSize = fontSizeSp,
                            lineHeight = lineHeightSp,
                            textAlign = TextAlign.Start,
                            modifier = Modifier.fillMaxWidth()
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )
                        Text(
                            text = ajuzStyled,
                            fontSize = fontSizeSp,
                            lineHeight = lineHeightSp,
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BaitNumberBadge(
    number: String,
    isAddition: Boolean,
    isActive: Boolean,
    additionColor: Color,
    modifier: Modifier = Modifier
) {
    if (number.isBlank() && !isActive) return
    val badgeColor = if (isAddition) additionColor else MaterialTheme.colorScheme.primary
    val text = if (number.isBlank()) "" else if (isAddition) "[$number]" else "($number)"
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = if (isActive) badgeColor else badgeColor.copy(alpha = 0.12f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isActive) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = "Sedang dibaca",
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
            }
            if (text.isNotBlank()) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isActive) Color.White else badgeColor
                )
            }
        }
    }
}

private fun buildHighlightedArabic(
    text: String,
    highlightTerms: List<String>,
    baseColor: Color,
    highlightColor: Color
): AnnotatedString = buildAnnotatedString {
    append(text)
    addStyle(SpanStyle(color = baseColor), 0, text.length)
    for (term in highlightTerms) {
        if (term.isBlank()) continue
        var startIndex = text.indexOf(term)
        while (startIndex >= 0) {
            addStyle(
                SpanStyle(color = highlightColor, fontWeight = FontWeight.Bold),
                startIndex,
                startIndex + term.length
            )
            startIndex = text.indexOf(term, startIndex + term.length)
        }
    }
}
