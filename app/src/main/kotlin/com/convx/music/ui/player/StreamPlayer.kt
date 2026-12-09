/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.convx.music.LocalPlayerConnection
import com.convx.music.R
import com.convx.music.constants.PlayerBackgroundStyle
import com.convx.music.core.ActiveAudioOutput
import com.convx.music.core.AudioDeviceMenu
import com.convx.music.core.getActiveAudioOutput
import com.convx.music.extensions.toggleRepeatMode
import com.convx.music.ui.component.BottomSheetState
import com.convx.music.ui.component.LocalBottomSheetPageState
import com.convx.music.ui.component.LocalMenuState
import com.convx.music.ui.component.rememberBottomSheetState
import com.convx.music.ui.component.shapes.ContinuousRoundedRectangle
import com.convx.music.ui.ios.compat.Icon
import com.convx.music.ui.ios.compat.Text
import com.convx.music.ui.menu.PlayerMenu
import com.convx.music.ui.utils.ShowMediaInfo
import com.convx.music.utils.ShareUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class StreamPlayerOverlay {
    NONE,
    LYRICS,
    QUEUE,
}

/**
 * Full-screen Stream Now Playing layout:
 * album-tinted vertical gradient into deep charcoal, swipeable hero artwork,
 * slim high-contrast scrubber, 5-button transport row with circular play/pause,
 * utility row, and a scrollable album-tinted synced lyrics card.
 */
@Composable
fun StreamPlayer(
    state: BottomSheetState,
    navController: NavController,
    modifier: Modifier = Modifier,
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val menuState = LocalMenuState.current
    val bottomSheetPageState = LocalBottomSheetPageState.current
    val coroutineScope = rememberCoroutineScope()

    val ui = rememberPlayerUiState(playerConnection)
    val mediaMetadata by ui.mediaMetadata
    val isPlaying by ui.isPlaying
    val currentSong by ui.currentSong
    val currentLyrics by ui.currentLyrics
    val canSkipPrevious by ui.canSkipPrevious
    val canSkipNext by ui.canSkipNext

    val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsStateWithLifecycle()
    val repeatMode by playerConnection.repeatMode.collectAsStateWithLifecycle()
    val queueTitle by playerConnection.queueTitle.collectAsStateWithLifecycle()
    val isLiked = currentSong?.song?.liked == true

    val palette = rememberStreamArtworkPalette(mediaMetadata?.thumbnailUrl)
    val topColor by animateColorAsState(
        targetValue = Color(palette.topColorArgb),
        animationSpec = tween(durationMillis = 550),
        label = "streamTopColor",
    )
    val midColor by animateColorAsState(
        targetValue = Color(palette.midColorArgb),
        animationSpec = tween(durationMillis = 550),
        label = "streamMidColor",
    )
    val bottomColor = Color(palette.bottomColorArgb)
    val lyricsCardColor by animateColorAsState(
        targetValue = Color(palette.lyricsCardArgb),
        animationSpec = tween(durationMillis = 500),
        label = "streamLyricsCardColor",
    )
    val accentColor = Color(palette.accentColorArgb)

    var activeOverlay by remember { mutableStateOf(StreamPlayerOverlay.NONE) }
    var showAudioDevices by remember { mutableStateOf(false) }

    BackHandler(enabled = activeOverlay != StreamPlayerOverlay.NONE) {
        activeOverlay = StreamPlayerOverlay.NONE
    }

    val audioOutput by produceState<ActiveAudioOutput?>(
        initialValue = getActiveAudioOutput(context),
        key1 = showAudioDevices,
    ) {
        value = getActiveAudioOutput(context)
    }

    val scrollState = rememberScrollState()
    val playingFromLabel = queueTitle?.takeIf { it.isNotBlank() }
        ?: mediaMetadata?.album?.title?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.app_name)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to topColor,
                    0.46f to midColor,
                    0.82f to bottomColor,
                    1.0f to bottomColor,
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(scrollState),
        ) {
            // Top bar: collapse chevron, PLAYING FROM context, overflow menu
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                StreamPressIconButton(
                    size = 42.dp,
                    contentDescription = stringResource(R.string.stream_player_close),
                    onClick = { state.collapseSoft() },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.expand_more),
                        contentDescription = stringResource(R.string.stream_player_close),
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.stream_player_playing_from).uppercase(),
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.1.sp,
                        maxLines = 1,
                    )
                    Text(
                        text = playingFromLabel,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                StreamPressIconButton(
                    size = 42.dp,
                    contentDescription = stringResource(R.string.more_options),
                    onClick = {
                        menuState.show {
                            PlayerMenu(
                                mediaMetadata = mediaMetadata,
                                navController = navController,
                                playerBottomSheetState = state,
                                onShowDetailsDialog = {
                                    mediaMetadata?.id?.let { id ->
                                        bottomSheetPageState.showFloating { ShowMediaInfo(id) }
                                    }
                                },
                                onDismiss = menuState::dismiss,
                            )
                        }
                    },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.more_horiz),
                        contentDescription = stringResource(R.string.more_options),
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Hero Artwork with swipe-to-skip and breathing play/pause scale
            StreamHeroArtwork(
                artworkUrl = mediaMetadata?.thumbnailUrl,
                isPlaying = isPlaying,
                canSkipPrevious = canSkipPrevious,
                canSkipNext = canSkipNext,
                onSkipPrevious = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    playerConnection.seekToPrevious()
                },
                onSkipNext = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    playerConnection.seekToNext()
                },
                onSeekByMs = { deltaMs ->
                    val current = playerConnection.player.currentPosition
                    val dur = playerConnection.player.duration.takeIf { it != C.TIME_UNSET } ?: 0L
                    val target = (current + deltaMs).coerceIn(0L, dur.coerceAtLeast(0L))
                    playerConnection.player.seekTo(target)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
            )

            Spacer(Modifier.height(26.dp))

            // Track Info + Like button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = mediaMetadata?.title.orEmpty().ifBlank { stringResource(R.string.not_playing) },
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.basicMarquee(),
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = mediaMetadata?.artists?.joinToString(", ") { it.name }.orEmpty(),
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.width(12.dp))

                StreamPressIconButton(
                    size = 44.dp,
                    contentDescription = stringResource(R.string.like),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        playerConnection.toggleLike()
                    },
                ) {
                    Icon(
                        painter = painterResource(
                            if (isLiked) R.drawable.ic_widget_heart_nav else R.drawable.ic_widget_heart_outline_nav,
                        ),
                        contentDescription = stringResource(R.string.like),
                        tint = if (isLiked) accentColor else Color.White.copy(alpha = 0.88f),
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // Isolated high-contrast scrubber
            StreamSeekBar(
                isPlaying = isPlaying,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
            )

            Spacer(Modifier.height(14.dp))

            // 5-button transport row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                StreamToggleDotButton(
                    active = shuffleModeEnabled,
                    accentColor = accentColor,
                    contentDescription = stringResource(R.string.shuffle),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        playerConnection.player.shuffleModeEnabled = !shuffleModeEnabled
                    },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.shuffle),
                        contentDescription = stringResource(R.string.shuffle),
                        tint = if (shuffleModeEnabled) accentColor else Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(22.dp),
                    )
                }

                StreamPressIconButton(
                    size = 48.dp,
                    contentDescription = stringResource(R.string.previous),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        playerConnection.seekToPrevious()
                    },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_widget_skip_previous),
                        contentDescription = stringResource(R.string.previous),
                        tint = Color.White.copy(alpha = if (canSkipPrevious) 1f else 0.45f),
                        modifier = Modifier.size(32.dp),
                    )
                }

                // Large high-contrast solid white circular Play/Pause button
                StreamPlayPauseCircleButton(
                    isPlaying = isPlaying,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        playerConnection.togglePlayPause()
                    },
                )

                StreamPressIconButton(
                    size = 48.dp,
                    contentDescription = stringResource(R.string.next),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        playerConnection.seekToNext()
                    },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_widget_skip_next),
                        contentDescription = stringResource(R.string.next),
                        tint = Color.White.copy(alpha = if (canSkipNext) 1f else 0.45f),
                        modifier = Modifier.size(32.dp),
                    )
                }

                val repeatActive = repeatMode != Player.REPEAT_MODE_OFF
                StreamToggleDotButton(
                    active = repeatActive,
                    accentColor = accentColor,
                    contentDescription = stringResource(R.string.repeat),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        playerConnection.player.toggleRepeatMode()
                    },
                ) {
                    Icon(
                        painter = painterResource(
                            if (repeatMode == Player.REPEAT_MODE_ONE) R.drawable.repeat_one else R.drawable.repeat,
                        ),
                        contentDescription = stringResource(R.string.repeat),
                        tint = if (repeatActive) accentColor else Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // Bottom utility bar: Audio Output on left; Share & Queue on right
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(ContinuousRoundedRectangle(999.dp))
                        .clickable { showAudioDevices = true }
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_widget_music_note),
                        contentDescription = stringResource(R.string.stream_player_audio_output),
                        tint = accentColor,
                        modifier = Modifier.size(18.dp),
                    )
                    val outputName = audioOutput?.name?.takeIf { it.isNotBlank() }
                    if (outputName != null) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = outputName,
                            color = accentColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                StreamPressIconButton(
                    size = 40.dp,
                    contentDescription = stringResource(R.string.share),
                    onClick = {
                        val id = mediaMetadata?.id ?: return@StreamPressIconButton
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, ShareUtils.songUrl(id))
                        }
                        context.startActivity(Intent.createChooser(intent, null))
                    },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.share),
                        contentDescription = stringResource(R.string.share),
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp),
                    )
                }

                Spacer(Modifier.width(8.dp))

                StreamPressIconButton(
                    size = 40.dp,
                    contentDescription = stringResource(R.string.queue),
                    onClick = { activeOverlay = StreamPlayerOverlay.QUEUE },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.queue_music),
                        contentDescription = stringResource(R.string.queue),
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // Scrollable album-tinted Lyrics preview card
            StreamLyricsPreviewCard(
                rawLyrics = currentLyrics?.lyrics,
                isPlaying = isPlaying,
                cardColor = lyricsCardColor,
                onExpand = { activeOverlay = StreamPlayerOverlay.LYRICS },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            )

            Spacer(Modifier.height(32.dp))
        }

        // Full-screen Synced Lyrics overlay
        AnimatedVisibility(
            visible = activeOverlay == StreamPlayerOverlay.LYRICS,
            enter = fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 8 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(220)) { it / 8 },
            modifier = Modifier.fillMaxSize(),
        ) {
            StreamFullLyricsOverlay(
                title = mediaMetadata?.title.orEmpty(),
                artist = mediaMetadata?.artists?.joinToString(", ") { it.name }.orEmpty(),
                rawLyrics = currentLyrics?.lyrics,
                isPlaying = isPlaying,
                backgroundColor = lyricsCardColor,
                onClose = { activeOverlay = StreamPlayerOverlay.NONE },
                onTogglePlayPause = playerConnection::togglePlayPause,
            )
        }

        // Full-screen Queue overlay
        AnimatedVisibility(
            visible = activeOverlay == StreamPlayerOverlay.QUEUE,
            enter = fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 8 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(220)) { it / 8 },
            modifier = Modifier.fillMaxSize(),
        ) {
            val queueSheetState = rememberBottomSheetState(
                dismissedBound = 0.dp,
                expandedBound = 1000.dp,
                initialAnchor = 1,
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bottomColor)
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.queue),
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    StreamPressIconButton(
                        size = 40.dp,
                        contentDescription = stringResource(R.string.stream_player_close),
                        onClick = { activeOverlay = StreamPlayerOverlay.NONE },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.expand_more),
                            contentDescription = stringResource(R.string.stream_player_close),
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Queue(
                        state = queueSheetState,
                        playerBottomSheetState = state,
                        navController = navController,
                        background = Color.Transparent,
                        onBackgroundColor = Color.White,
                        TextBackgroundColor = Color.White,
                        textButtonColor = Color.White,
                        iconButtonColor = Color.White,
                        pureBlack = false,
                        showInlineLyrics = false,
                        playerBackground = PlayerBackgroundStyle.DEFAULT,
                        showHeaderRow = false,
                        sheetDraggable = false,
                        handleBack = false,
                        applyTopSystemInset = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        if (showAudioDevices) {
            AudioDeviceMenu(onDismiss = { showAudioDevices = false })
        }
    }
}

@Composable
private fun StreamHeroArtwork(
    artworkUrl: String?,
    isPlaying: Boolean,
    canSkipPrevious: Boolean,
    canSkipNext: Boolean,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekByMs: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val dragOffsetX = remember { Animatable(0f) }

    val playbackScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.96f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "streamArtworkBreath",
    )

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .graphicsLayer {
                scaleX = playbackScale
                scaleY = playbackScale
                translationX = dragOffsetX.value * 0.45f
            }
            .shadow(elevation = 16.dp, shape = RoundedCornerShape(12.dp), clip = false)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .pointerInput(canSkipPrevious, canSkipNext) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, dragAmount ->
                        coroutineScope.launch {
                            dragOffsetX.snapTo((dragOffsetX.value + dragAmount).coerceIn(-220f, 220f))
                        }
                    },
                    onDragEnd = {
                        val delta = dragOffsetX.value
                        coroutineScope.launch {
                            if (abs(delta) > 90f) {
                                if (delta < 0f && canSkipNext) onSkipNext()
                                else if (delta > 0f && canSkipPrevious) onSkipPrevious()
                            }
                            dragOffsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                        }
                    },
                    onDragCancel = {
                        coroutineScope.launch {
                            dragOffsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { offset ->
                        if (offset.x < size.width / 2f) onSeekByMs(-10_000L) else onSeekByMs(10_000L)
                    },
                )
            },
    ) {
        Crossfade(
            targetState = artworkUrl,
            animationSpec = tween(durationMillis = 320),
            label = "streamArtworkCrossfade",
        ) { url ->
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(url)
                    .build(),
                contentDescription = stringResource(R.string.album_art),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun StreamSeekBar(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val haptic = LocalHapticFeedback.current

    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(playerConnection, isPlaying) {
        val player = playerConnection.player
        durationMs = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
        if (!isScrubbing) {
            positionMs = player.currentPosition.coerceAtLeast(0L)
        }
        if (!isPlaying) return@LaunchedEffect
        while (isActive) {
            delay(250L)
            durationMs = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
            if (!isScrubbing) {
                positionMs = player.currentPosition.coerceAtLeast(0L)
            }
        }
    }

    val displayedFraction = if (isScrubbing) {
        scrubFraction
    } else if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val displayedPositionMs = if (isScrubbing) {
        StreamPlayerModel.scrubFractionToPositionMs(scrubFraction, durationMs)
    } else {
        positionMs
    }

    val thumbRadiusFactor by animateFloatAsState(
        targetValue = if (isScrubbing) 1.35f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "streamThumbScale",
    )

    Column(modifier = modifier) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .pointerInput(durationMs) {
                    detectTapGestures { offset ->
                        if (durationMs <= 0L) return@detectTapGestures
                        val fraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val target = StreamPlayerModel.scrubFractionToPositionMs(fraction, durationMs)
                        positionMs = target
                        playerConnection.player.seekTo(target)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
                .pointerInput(durationMs) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            if (durationMs <= 0L) return@detectHorizontalDragGestures
                            isScrubbing = true
                            scrubFraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        onHorizontalDrag = { change, _ ->
                            if (!isScrubbing) return@detectHorizontalDragGestures
                            scrubFraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            if (!isScrubbing) return@detectHorizontalDragGestures
                            val target = StreamPlayerModel.scrubFractionToPositionMs(scrubFraction, durationMs)
                            positionMs = target
                            playerConnection.player.seekTo(target)
                            isScrubbing = false
                        },
                        onDragCancel = {
                            isScrubbing = false
                        },
                    )
                },
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(20.dp)) {
                val trackHeight = (if (isScrubbing) 4.5.dp else 3.5.dp).toPx()
                val centerY = size.height / 2f
                val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

                drawRoundRect(
                    color = Color.White.copy(alpha = 0.24f),
                    topLeft = Offset(0f, centerY - trackHeight / 2f),
                    size = Size(size.width, trackHeight),
                    cornerRadius = corner,
                )

                val activeWidth = (size.width * displayedFraction).coerceIn(0f, size.width)
                if (activeWidth > 0f) {
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(0f, centerY - trackHeight / 2f),
                        size = Size(activeWidth, trackHeight),
                        cornerRadius = corner,
                    )
                }

                val thumbRadius = 5.5.dp.toPx() * thumbRadiusFactor
                drawCircle(
                    color = Color.White,
                    radius = thumbRadius,
                    center = Offset(activeWidth.coerceIn(thumbRadius, (size.width - thumbRadius).coerceAtLeast(thumbRadius)), centerY),
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = StreamPlayerModel.formatTimestamp(displayedPositionMs),
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = StreamPlayerModel.formatTimestamp(durationMs),
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun StreamPlayPauseCircleButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "streamPlayCircleScale",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(66.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(Color.White)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClickLabel = stringResource(R.string.play_pause),
                onClick = onClick,
            ),
    ) {
        Icon(
            painter = painterResource(if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play),
            contentDescription = stringResource(R.string.play_pause),
            tint = Color(StreamPlayerModel.BASE_DARK_ARGB),
            modifier = Modifier.size(28.dp),
        )
    }
}

@Composable
private fun StreamToggleDotButton(
    active: Boolean,
    accentColor: Color,
    contentDescription: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.width(44.dp),
    ) {
        StreamPressIconButton(
            size = 40.dp,
            contentDescription = contentDescription,
            onClick = onClick,
        ) {
            icon()
        }
        Box(
            modifier = Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(if (active) accentColor else Color.Transparent),
        )
    }
}

@Composable
private fun StreamPressIconButton(
    size: androidx.compose.ui.unit.Dp,
    contentDescription: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "streamPressScale",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClickLabel = contentDescription,
                onClick = onClick,
            ),
    ) {
        content()
    }
}

@Composable
private fun StreamLyricsPreviewCard(
    rawLyrics: String?,
    isPlaying: Boolean,
    cardColor: Color,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val playerConnection = LocalPlayerConnection.current
    val parsed = remember(rawLyrics) { StreamPlayerModel.parseLyrics(rawLyrics) }
    var activeIndex by remember(parsed) { mutableIntStateOf(if (parsed.isSynced) 0 else -1) }

    LaunchedEffect(playerConnection, isPlaying, parsed) {
        if (playerConnection == null || !parsed.isSynced) return@LaunchedEffect
        activeIndex = StreamPlayerModel.findActiveLineIndex(
            parsed,
            playerConnection.player.currentPosition.coerceAtLeast(0L),
        )
        if (!isPlaying) return@LaunchedEffect
        while (isActive) {
            delay(250L)
            val nextIndex = StreamPlayerModel.findActiveLineIndex(
                parsed,
                playerConnection.player.currentPosition.coerceAtLeast(0L),
            )
            if (nextIndex != activeIndex) {
                activeIndex = nextIndex
            }
        }
    }

    val preview = remember(parsed, activeIndex) {
        if (parsed.isEmpty) {
            null
        } else if (parsed.isSynced) {
            val safeIndex = activeIndex.coerceIn(0, parsed.syncedEntries.lastIndex)
            StreamLyricsPreview(
                currentLine = parsed.syncedEntries[safeIndex].text,
                upcomingLines = parsed.syncedEntries.drop(safeIndex + 1).take(3).map { it.text },
                isSynced = true,
            )
        } else {
            StreamLyricsPreview(
                currentLine = parsed.plainLines.first(),
                upcomingLines = parsed.plainLines.drop(1).take(3),
                isSynced = false,
            )
        }
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(cardColor)
            .clickable(onClick = onExpand)
            .padding(18.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.lyrics),
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.24f))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                Text(
                    text = stringResource(R.string.stream_player_lyrics_expand),
                    color = Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        if (preview == null) {
            Text(
                text = stringResource(R.string.widget_no_lyrics),
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
            )
        } else {
            AnimatedContent(
                targetState = preview,
                transitionSpec = {
                    (fadeIn(tween(240)) + slideInVertically(tween(260)) { it / 6 })
                        .togetherWith(fadeOut(tween(180)) + slideOutVertically(tween(220)) { -it / 6 })
                },
                label = "streamLyricsPreviewTransition",
            ) { shown ->
                Column {
                    Text(
                        text = shown.currentLine,
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 25.sp,
                    )
                    shown.upcomingLines.forEach { line ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = line,
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 23.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamFullLyricsOverlay(
    title: String,
    artist: String,
    rawLyrics: String?,
    isPlaying: Boolean,
    backgroundColor: Color,
    onClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
) {
    val playerConnection = LocalPlayerConnection.current
    val haptic = LocalHapticFeedback.current
    val parsed = remember(rawLyrics) { StreamPlayerModel.parseLyrics(rawLyrics) }
    val listState = rememberLazyListState()

    var activeIndex by remember(parsed) { mutableIntStateOf(if (parsed.isSynced) 0 else -1) }
    var userScrolledAtMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            userScrolledAtMs = System.currentTimeMillis()
        }
    }

    // Track active synced lyric line at 100ms while playing; only updates state when line index changes.
    LaunchedEffect(playerConnection, isPlaying, parsed) {
        if (playerConnection == null || !parsed.isSynced) return@LaunchedEffect
        activeIndex = StreamPlayerModel.findActiveLineIndex(
            parsed,
            playerConnection.player.currentPosition.coerceAtLeast(0L),
        )
        if (!isPlaying) return@LaunchedEffect
        while (isActive) {
            delay(100L)
            val nextIndex = StreamPlayerModel.findActiveLineIndex(
                parsed,
                playerConnection.player.currentPosition.coerceAtLeast(0L),
            )
            if (nextIndex != activeIndex) {
                activeIndex = nextIndex
            }
        }
    }

    // Smoothly keep the active line comfortably in the upper-middle of the viewport.
    LaunchedEffect(activeIndex) {
        if (activeIndex < 0 || !parsed.isSynced) return@LaunchedEffect
        if (System.currentTimeMillis() - userScrolledAtMs < 4_000L) return@LaunchedEffect
        val viewportHeight = listState.layoutInfo.viewportSize.height
        val targetOffset = -(viewportHeight * 0.28f).toInt()
        listState.animateScrollToItem(index = activeIndex, scrollOffset = targetOffset)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = artist,
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            StreamPressIconButton(
                size = 40.dp,
                contentDescription = stringResource(R.string.stream_player_close),
                onClick = onClose,
            ) {
                Icon(
                    painter = painterResource(R.drawable.expand_more),
                    contentDescription = stringResource(R.string.stream_player_close),
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                parsed.isEmpty -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.widget_no_lyrics),
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                parsed.isSynced -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            start = 24.dp,
                            end = 24.dp,
                            top = 48.dp,
                            bottom = 140.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        itemsIndexed(
                            items = parsed.syncedEntries,
                            key = { index, entry -> "${index}_${entry.time}" },
                        ) { index, entry ->
                            val isActiveLine = index == activeIndex
                            val isPassed = index < activeIndex
                            StreamSyncedLyricLine(
                                text = entry.text,
                                isActive = isActiveLine,
                                isPassed = isPassed,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    userScrolledAtMs = 0L
                                    activeIndex = index
                                    playerConnection?.player?.seekTo(entry.time)
                                },
                            )
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 24.dp,
                            end = 24.dp,
                            top = 24.dp,
                            bottom = 100.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        itemsIndexed(
                            items = parsed.plainLines,
                            key = { index, _ -> index },
                        ) { _, line ->
                            Text(
                                text = line,
                                color = Color.White.copy(alpha = 0.92f),
                                fontSize = 21.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 29.sp,
                            )
                        }
                    }
                }
            }

            // Smooth top & bottom edge fade matching the lyrics backdrop.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(listOf(backgroundColor, Color.Transparent)),
                    ),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, backgroundColor)),
                    ),
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
        ) {
            StreamPlayPauseCircleButton(
                isPlaying = isPlaying,
                onClick = onTogglePlayPause,
            )
        }
    }
}

@Composable
private fun StreamSyncedLyricLine(
    text: String,
    isActive: Boolean,
    isPassed: Boolean,
    onClick: () -> Unit,
) {
    val targetAlpha = when {
        isActive -> 1f
        isPassed -> 0.52f
        else -> 0.38f
    }
    val animatedAlpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(durationMillis = 260),
        label = "streamLyricAlpha",
    )
    val animatedScale by animateFloatAsState(
        targetValue = if (isActive) 1.03f else 1f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "streamLyricScale",
    )

    Text(
        text = text,
        color = Color.White,
        fontSize = 23.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 31.sp,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = animatedAlpha
                scaleX = animatedScale
                scaleY = animatedScale
                transformOrigin = TransformOrigin(0f, 0.5f)
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    )
}
