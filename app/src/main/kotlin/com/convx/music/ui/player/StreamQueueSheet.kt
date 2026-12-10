/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.convx.music.LocalPlayerConnection
import com.convx.music.R
import com.convx.music.core.ActiveAudioOutput
import com.convx.music.extensions.metadata
import com.convx.music.extensions.move
import com.convx.music.playback.SleepTimer
import com.convx.music.ui.ios.compat.Icon
import com.convx.music.ui.ios.compat.Text
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import zone.ien.hig.CupertinoModalBottomSheet
import zone.ien.hig.rememberCupertinoSheetState

private val QueueSheetContainerColor = Color(0xFF1E1E1E)
private val QueueActionCardColor = Color(0xFF2A2A2A)

/**
 * Dark rounded Cupertino modal Queue sheet for [StreamPlayer]:
 * header with live audio device subtitle, pinned green active track row with equalizer & circular Play/Pause,
 * drag-to-reorder upcoming list, and bottom Shuffle + Sleep Timer action cards.
 */
@Composable
fun StreamQueueSheet(
    onDismiss: () -> Unit,
    audioOutput: ActiveAudioOutput?,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
    val queueWindows by playerConnection.queueWindows.collectAsStateWithLifecycle()
    val currentWindowIndex by playerConnection.currentWindowIndex.collectAsStateWithLifecycle()
    val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsStateWithLifecycle()
    val queueTitle by playerConnection.queueTitle.collectAsStateWithLifecycle()

    val sleepTimer = playerConnection.service.sleepTimer
    val sleepTimerActive = sleepTimer.isActive
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showSleepTimerPicker by remember { mutableStateOf(false) }

    LaunchedEffect(sleepTimerActive, sleepTimer.triggerTime, sleepTimer.pauseWhenSongEnd) {
        nowMs = System.currentTimeMillis()
        if (!sleepTimerActive || sleepTimer.pauseWhenSongEnd) return@LaunchedEffect
        while (isActive && sleepTimer.isActive && !sleepTimer.pauseWhenSongEnd) {
            delay(1_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val timerBadge = StreamPlayerModel.formatSleepTimerRemaining(
        triggerTimeMs = sleepTimer.triggerTime,
        nowMs = nowMs,
        pauseWhenSongEnd = sleepTimer.pauseWhenSongEnd,
    )

    val mutableUpcoming = remember { mutableStateListOf<Timeline.Window>() }
    var dragInfo by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var dragInvalidated by remember { mutableStateOf(false) }

    fun syncUpcomingFromPlayer() {
        val range = StreamPlayerModel.upcomingQueueIndices(queueWindows.size, currentWindowIndex)
        mutableUpcoming.clear()
        if (!range.isEmpty()) {
            for (idx in range) {
                mutableUpcoming.add(queueWindows[idx])
            }
        }
    }

    val lazyListState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(lazyListState = lazyListState) { from, to ->
        if (dragInvalidated) return@rememberReorderableLazyListState
        if (playerConnection.playbackLockedByRoom || mutableUpcoming.size <= 1) return@rememberReorderableLazyListState
        val safeFrom = from.index.coerceIn(0, mutableUpcoming.lastIndex)
        val safeTo = to.index.coerceIn(0, mutableUpcoming.lastIndex)
        if (safeFrom == safeTo) return@rememberReorderableLazyListState
        val current = dragInfo
        dragInfo = if (current == null) {
            safeFrom to safeTo
        } else {
            current.first to safeTo
        }
        mutableUpcoming.move(safeFrom, safeTo)
    }

    // Cancel stale drag state if the active track changes mid-drag.
    LaunchedEffect(currentWindowIndex) {
        dragInfo = null
        dragInvalidated = reorderableState.isAnyItemDragging
    }

    LaunchedEffect(queueWindows, currentWindowIndex) {
        if (reorderableState.isAnyItemDragging || dragInfo != null) return@LaunchedEffect
        syncUpcomingFromPlayer()
    }

    LaunchedEffect(reorderableState.isAnyItemDragging) {
        if (!reorderableState.isAnyItemDragging) {
            val wasInvalidated = dragInvalidated
            dragInvalidated = false
            val info = dragInfo
            dragInfo = null
            var committed = false
            if (!wasInvalidated && info != null && queueWindows.size > 1 && !playerConnection.playbackLockedByRoom) {
                val safeFrom = StreamPlayerModel.mapUpcomingDragIndex(info.first, currentWindowIndex)
                    .coerceIn(0, queueWindows.lastIndex)
                val safeTo = StreamPlayerModel.mapUpcomingDragIndex(info.second, currentWindowIndex)
                    .coerceIn(0, queueWindows.lastIndex)
                if (safeFrom != safeTo) {
                    if (!playerConnection.player.shuffleModeEnabled) {
                        playerConnection.player.moveMediaItem(safeFrom, safeTo)
                    } else {
                        playerConnection.player.setShuffleOrder(
                            DefaultShuffleOrder(
                                queueWindows.map { it.firstPeriodIndex }
                                    .toMutableList()
                                    .move(safeFrom, safeTo)
                                    .toIntArray(),
                                System.currentTimeMillis(),
                            ),
                        )
                    }
                    committed = true
                }
            }
            if (!committed) {
                syncUpcomingFromPlayer()
            }
        }
    }

    val sheetState = rememberCupertinoSheetState()

    CupertinoModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        containerColor = QueueSheetContainerColor,
        contentColor = Color.White,
        scrimColor = Color.Black.copy(alpha = 0.56f),
        dragHandle = { StreamSheetDragHandle() },
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .navigationBarsPadding(),
        ) {
            // Header: "Queue" + "Playing [Title] • [green icon] [Device Name]"
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
            ) {
                Text(
                    text = stringResource(R.string.queue),
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
                val activeTitle = mediaMetadata?.title?.takeIf { it.isNotBlank() }
                val activeDevice = audioOutput?.name?.takeIf { it.isNotBlank() }
                if (activeTitle != null || activeDevice != null) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (activeTitle != null) {
                            Text(
                                text = stringResource(R.string.stream_player_playing_prefix, activeTitle),
                                color = Color.White.copy(alpha = 0.68f),
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        }
                        if (activeDevice != null) {
                            if (activeTitle != null) {
                                Text(
                                    text = " • ",
                                    color = Color.White.copy(alpha = 0.50f),
                                    fontSize = 12.5.sp,
                                )
                            }
                            Icon(
                                painter = painterResource(audioOutputIconRes(audioOutput?.type)),
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = activeDevice,
                                color = accentColor,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Active track row pinned above the upcoming list
            mediaMetadata?.let { active ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(active.thumbnailUrl)
                            .build(),
                        contentDescription = stringResource(R.string.album_art),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.08f)),
                    )

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            StreamEqualizerBars(
                                isPlaying = isPlaying,
                                color = accentColor,
                                modifier = Modifier.size(width = 12.dp, height = 12.dp),
                            )
                            Text(
                                text = active.title,
                                color = accentColor,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = active.artists.joinToString(", ") { it.name },
                            color = Color.White.copy(alpha = 0.68f),
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable(
                                onClickLabel = stringResource(R.string.play_pause),
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    playerConnection.togglePlayPause()
                                },
                            ),
                    ) {
                        Icon(
                            painter = painterResource(
                                if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                            ),
                            contentDescription = stringResource(R.string.play_pause),
                            tint = Color(StreamPlayerModel.BASE_DARK_ARGB),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Section header: Shuffle icon + "Shuffling from:" or "Next in Queue"
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
            ) {
                if (shuffleModeEnabled) {
                    Icon(
                        painter = painterResource(R.drawable.shuffle),
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(15.dp),
                    )
                }
                val sectionLabel = if (shuffleModeEnabled) {
                    val base = stringResource(R.string.stream_player_shuffling_from)
                    val ctx = queueTitle?.takeIf { it.isNotBlank() }
                    if (ctx != null) "$base $ctx" else base
                } else {
                    stringResource(R.string.next_in_queue)
                }
                Text(
                    text = sectionLabel,
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Reorderable upcoming queue list
            LazyColumn(
                state = lazyListState,
                contentPadding = PaddingValues(vertical = 4.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                itemsIndexed(
                    items = mutableUpcoming,
                    key = { _, window -> window.uid.hashCode() },
                ) { _, window ->
                    ReorderableItem(
                        state = reorderableState,
                        key = window.uid.hashCode(),
                    ) { isDragging ->
                        val meta = window.mediaItem.metadata
                        val rowBg by animateColorAsState(
                            targetValue = if (isDragging) Color.White.copy(alpha = 0.08f) else Color.Transparent,
                            animationSpec = tween(150),
                            label = "queueDragRowBg",
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .clickable(enabled = !playerConnection.playbackLockedByRoom) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    playerConnection.player.seekToDefaultPosition(window.firstPeriodIndex)
                                    playerConnection.player.playWhenReady = true
                                }
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(meta?.thumbnailUrl)
                                    .build(),
                                contentDescription = stringResource(R.string.album_art),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.White.copy(alpha = 0.08f)),
                            )

                            Spacer(Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = meta?.title.orEmpty().ifBlank { stringResource(R.string.no_title) },
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = meta?.artists?.joinToString(", ") { it.name }.orEmpty(),
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            if (!playerConnection.playbackLockedByRoom && mutableUpcoming.size > 1) {
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .draggableHandle(
                                            onDragStarted = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            },
                                        ),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.drag_handle),
                                        contentDescription = stringResource(R.string.stream_player_reorder_handle),
                                        tint = Color.White.copy(alpha = 0.50f),
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom pinned 2-card action bar: Shuffle & Timer
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                StreamQueueActionCard(
                    iconRes = R.drawable.shuffle,
                    label = stringResource(R.string.shuffle),
                    isActive = shuffleModeEnabled,
                    accentColor = accentColor,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        playerConnection.player.shuffleModeEnabled = !shuffleModeEnabled
                    },
                    modifier = Modifier.weight(1f),
                )

                val timerLabel = when {
                    sleepTimer.pauseWhenSongEnd -> stringResource(R.string.stream_player_timer_end_of_track)
                    timerBadge != null -> timerBadge
                    else -> stringResource(R.string.stream_player_timer)
                }
                StreamQueueActionCard(
                    iconRes = R.drawable.timer,
                    label = timerLabel,
                    isActive = sleepTimer.pauseWhenSongEnd || timerBadge != null,
                    accentColor = accentColor,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showSleepTimerPicker = true
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    if (showSleepTimerPicker) {
        StreamSleepTimerSheet(
            sleepTimer = sleepTimer,
            accentColor = accentColor,
            onDismiss = { showSleepTimerPicker = false },
        )
    }
}

@Composable
private fun StreamQueueActionCard(
    iconRes: Int,
    label: String,
    isActive: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "queueActionCardScale",
    )
    val contentTint by animateColorAsState(
        targetValue = if (isActive) accentColor else Color.White,
        animationSpec = tween(180),
        label = "queueActionCardTint",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .height(64.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(12.dp))
            .background(QueueActionCardColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClickLabel = label,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = contentTint,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            color = contentTint,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StreamEqualizerBars(
    isPlaying: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "streamEqualizer")
        val bar1 by transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 420),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "eqBar1",
        )
        val bar2 by transition.animateFloat(
            initialValue = 0.85f,
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 340),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "eqBar2",
        )
        val bar3 by transition.animateFloat(
            initialValue = 0.40f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 500),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "eqBar3",
        )

        Canvas(modifier = modifier) {
            drawEqualizerBars(color = color, h1 = bar1, h2 = bar2, h3 = bar3)
        }
    } else {
        Canvas(modifier = modifier) {
            drawEqualizerBars(color = color, h1 = 0.35f, h2 = 0.55f, h3 = 0.30f)
        }
    }
}

private fun DrawScope.drawEqualizerBars(
    color: Color,
    h1: Float,
    h2: Float,
    h3: Float,
) {
    val barWidth = size.width / 5f
    val gap = barWidth
    val corner = CornerRadius(barWidth / 2f, barWidth / 2f)
    val b1 = (size.height * h1).coerceAtLeast(barWidth)
    val b2 = (size.height * h2).coerceAtLeast(barWidth)
    val b3 = (size.height * h3).coerceAtLeast(barWidth)
    drawRoundRect(
        color = color,
        topLeft = Offset(x = 0f, y = size.height - b1),
        size = Size(width = barWidth, height = b1),
        cornerRadius = corner,
    )
    drawRoundRect(
        color = color,
        topLeft = Offset(x = barWidth + gap, y = size.height - b2),
        size = Size(width = barWidth, height = b2),
        cornerRadius = corner,
    )
    drawRoundRect(
        color = color,
        topLeft = Offset(x = 2f * (barWidth + gap), y = size.height - b3),
        size = Size(width = barWidth, height = b3),
        cornerRadius = corner,
    )
}

@Composable
private fun StreamSheetDragHandle() {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 4.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.30f)),
        )
    }
}

/**
 * Non-Material Cupertino modal bottom sheet for configuring [SleepTimer]:
 * 5/10/15/30/45/60 minutes, End of track, and Turn off timer when active.
 */
@Composable
fun StreamSleepTimerSheet(
    sleepTimer: SleepTimer,
    accentColor: Color,
    onDismiss: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberCupertinoSheetState()
    val presetMinutes = remember { listOf(5, 10, 15, 30, 45, 60) }

    CupertinoModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        containerColor = QueueSheetContainerColor,
        contentColor = Color.White,
        scrimColor = Color.Black.copy(alpha = 0.56f),
        dragHandle = { StreamSheetDragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.sleep_timer),
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 12.dp),
            )

            presetMinutes.forEach { minutes ->
                val label = if (minutes == 60) {
                    stringResource(R.string.stream_player_timer_hour)
                } else {
                    stringResource(R.string.stream_player_timer_minutes, minutes)
                }
                StreamSleepTimerOptionRow(
                    label = label,
                    accent = false,
                    accentColor = accentColor,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        sleepTimer.start(minutes)
                        onDismiss()
                    },
                )
            }

            StreamSleepTimerOptionRow(
                label = stringResource(R.string.stream_player_timer_end_of_track),
                accent = sleepTimer.pauseWhenSongEnd,
                accentColor = accentColor,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    sleepTimer.start(-1)
                    onDismiss()
                },
            )

            if (sleepTimer.isActive) {
                Spacer(Modifier.height(6.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(QueueActionCardColor)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            sleepTimer.clear()
                            onDismiss()
                        }
                        .padding(vertical = 14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.stream_player_timer_cancel),
                        color = accentColor,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun StreamSleepTimerOptionRow(
    label: String,
    accent: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 13.dp),
    ) {
        Text(
            text = label,
            color = if (accent) accentColor else Color.White,
            fontSize = 15.5.sp,
            fontWeight = if (accent) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        if (accent) {
            Icon(
                painter = painterResource(R.drawable.check),
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
