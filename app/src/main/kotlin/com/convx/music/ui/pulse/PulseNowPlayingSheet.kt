/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.pulse

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import kotlin.math.hypot
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Downloading
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

@Composable
fun PulseNowPlayingSheet(
    track: PulseTrack,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionMs: Long,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatEnabled: Boolean,
    waveformMode: Boolean,
    lyricsLines: List<PulseLyricLine>,
    lyricsZoom: Float,
    onLyricsZoomChange: (Float) -> Unit,
    onCollapse: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleWaveform: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleDownload: () -> Unit,
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    val progress = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    var liveZoom by remember { mutableFloatStateOf(lyricsZoom) }
    var isPinching by remember { mutableStateOf(false) }
    var expandLyrics by remember { mutableStateOf(false) }

    LaunchedEffect(lyricsZoom) {
        if (!isPinching) liveZoom = lyricsZoom
    }

    val isSynced = remember(lyricsLines) { lyricsLines.any { it.timeMs != null } }
    val activeLyricIndex = remember(lyricsLines, positionMs, isSynced) {
        if (!isSynced) -1
        else lyricsLines.indexOfLast { (it.timeMs ?: Long.MAX_VALUE) <= positionMs + 300L }.coerceAtLeast(0)
    }

    BackHandler(enabled = expandLyrics) {
        expandLyrics = false
    }

    val pinchModifier = Modifier.pointerInput(track.id) {
        // Initial pass ensures two-finger pinch always beats parent verticalScroll;
        // single-finger touches pass straight through.
        awaitEachGesture {
            var lastSpan = 0f
            var activePinch = false
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pressed = event.changes.filter { it.pressed }
                if (pressed.size >= 2) {
                    val p1 = pressed[0].position
                    val p2 = pressed[1].position
                    val span = hypot((p1.x - p2.x).toDouble(), (p1.y - p2.y).toDouble()).toFloat()
                    if (!activePinch) {
                        activePinch = true
                        isPinching = true
                        lastSpan = span
                    } else if (lastSpan > 12f && span > 12f) {
                        val scale = (span / lastSpan).coerceIn(0.85f, 1.18f)
                        liveZoom = (liveZoom * scale).coerceIn(0.75f, 1.85f)
                        lastSpan = span
                    } else {
                        lastSpan = span
                    }
                    event.changes.forEach { it.consume() }
                } else if (activePinch) {
                    activePinch = false
                    isPinching = false
                    lastSpan = 0f
                    onLyricsZoomChange(liveZoom)
                }
            } while (pressed.isNotEmpty())
            if (activePinch) {
                isPinching = false
                onLyricsZoomChange(liveZoom)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF284839), Color(0xFF17261F), PulseBlack),
                ),
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onCollapse) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(30.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Text("PLAYING FROM PULSE", color = PulseSubtext, fontSize = 10.sp, letterSpacing = 1.sp)
                Text(
                    track.album.ifBlank { track.source.label },
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(onClick = onToggleWaveform) {
                Text(
                    if (waveformMode) "Slider" else "Wave",
                    color = PulseGreen,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        PulseArtwork(
            url = track.artworkUrl,
            contentDescription = track.title,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(10.dp)),
        )

        Spacer(Modifier.height(26.dp))

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(track.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(track.artist, color = PulseSubtext, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (track.source != PulseSource.LOCAL) {
                IconButton(onClick = onToggleDownload) {
                    val icon = when {
                        track.isDownloading -> Icons.Filled.Downloading
                        track.isDownloaded -> Icons.Filled.DownloadDone
                        else -> Icons.Outlined.DownloadForOffline
                    }
                    Icon(
                        icon,
                        contentDescription = "Download",
                        tint = if (track.isDownloaded || track.isDownloading) PulseGreen else Color.White,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            IconButton(onClick = onToggleLike) {
                Icon(
                    if (track.isLiked) Icons.Filled.CheckCircle else Icons.Filled.AddCircleOutline,
                    contentDescription = "Save to Liked Songs",
                    tint = if (track.isLiked) PulseGreen else Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        if (waveformMode) {
            WaveformScrubber(
                trackId = track.id,
                progress = progress,
                onSeekFraction = { onSeek((it * safeDuration).toLong()) },
            )
        } else {
            Slider(
                value = progress,
                onValueChange = { onSeek((it * safeDuration).toLong()) },
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.24f),
                ),
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatMs(positionMs), color = PulseSubtext, fontSize = 11.5.sp)
            Text(formatMs(safeDuration), color = PulseSubtext, fontSize = 11.5.sp)
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        Icons.Filled.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (shuffleEnabled) PulseGreen else Color.White.copy(alpha = 0.75f),
                    )
                }
                if (shuffleEnabled) Box(Modifier.size(4.dp).clip(CircleShape).background(PulseGreen))
            }

            IconButton(onClick = onPrev) {
                Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(38.dp))
            }

            Box(
                modifier = Modifier.size(66.dp).clip(CircleShape).background(Color.White).clickable(onClick = onTogglePlay),
                contentAlignment = Alignment.Center,
            ) {
                if (isBuffering) {
                    CircularProgressIndicator(color = Color.Black, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
                } else {
                    Icon(
                        if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.Black,
                        modifier = Modifier.size(38.dp),
                    )
                }
            }

            IconButton(onClick = onNext) {
                Icon(Icons.Filled.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(38.dp))
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onToggleRepeat) {
                    Icon(
                        Icons.Filled.Repeat,
                        contentDescription = "Repeat",
                        tint = if (repeatEnabled) PulseGreen else Color.White.copy(alpha = 0.75f),
                    )
                }
                if (repeatEnabled) Box(Modifier.size(4.dp).clip(CircleShape).background(PulseGreen))
            }
        }

        Spacer(Modifier.height(22.dp))

        val fontSizeSp = (19f * liveZoom).sp
        val lineHeightSp = (26f * liveZoom).sp
        val previewLyrics = remember(lyricsLines, activeLyricIndex, isSynced) {
            if (lyricsLines.size <= 5) {
                lyricsLines.mapIndexed { index, line -> index to line }
            } else {
                val center = if (isSynced && activeLyricIndex >= 0) activeLyricIndex else 0
                val start = (center - 3).coerceIn(0, (lyricsLines.size - 5).coerceAtLeast(0))
                val end = (start + 5).coerceAtMost(lyricsLines.size)
                (start until end).map { idx -> idx to lyricsLines[idx] }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF2E1E8A))
                .then(pinchModifier)
                .clickable { expandLyrics = true }
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Lyrics preview",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
            )

            if (lyricsLines.isEmpty()) {
                Text(
                    text = "Playing \"${track.title}\" by ${track.artist}.\nNo saved lyrics yet for this track.",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = fontSizeSp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = lineHeightSp,
                    style = TextStyle(textDirection = TextDirection.Content),
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    previewLyrics.forEach { (index, line) ->
                        val isActive = isSynced && index == activeLyricIndex
                        Text(
                            text = line.text,
                            fontSize = fontSizeSp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = lineHeightSp,
                            style = TextStyle(textDirection = TextDirection.Content),
                            color = if (!isSynced || isActive) Color.White else Color.White.copy(alpha = 0.60f),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable { expandLyrics = true }
                    .padding(horizontal = 22.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "Show lyrics",
                    color = Color.Black,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    if (expandLyrics) {
        val fsFontSizeSp = (22f * liveZoom).sp
        val fsLineHeightSp = (31f * liveZoom).sp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF322196), Color(0xFF24176F), Color(0xFF170F47)),
                    ),
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .then(pinchModifier)
                .padding(horizontal = 22.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { expandLyrics = false }) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = "Close lyrics",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = track.title,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artist,
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.size(48.dp))
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (lyricsLines.isEmpty()) {
                    Text(
                        text = "No saved lyrics yet for this track.",
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = fsFontSizeSp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = fsLineHeightSp,
                    )
                } else {
                    lyricsLines.forEachIndexed { index, line ->
                        val isActive = isSynced && index == activeLyricIndex
                        val isPast = isSynced && index < activeLyricIndex
                        Text(
                            text = line.text,
                            fontSize = fsFontSizeSp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = fsLineHeightSp,
                            style = TextStyle(textDirection = TextDirection.Content),
                            color = when {
                                !isSynced || isActive -> Color.White
                                isPast -> Color.White.copy(alpha = 0.52f)
                                else -> Color.White.copy(alpha = 0.45f)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(onClick = onTogglePlay),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isBuffering) {
                        CircularProgressIndicator(color = Color.Black, strokeWidth = 3.dp, modifier = Modifier.size(24.dp))
                    } else {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.Black,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
            }
        }
    }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%d:%02d", totalSec / 60L, totalSec % 60L)
}
