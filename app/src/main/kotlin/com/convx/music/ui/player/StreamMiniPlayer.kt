/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.palette.graphics.Palette
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.convx.music.LocalPlayerConnection
import com.convx.music.R
import com.convx.music.core.AudioDeviceMenu
import com.convx.music.ui.component.shapes.ContinuousRoundedRectangle
import com.convx.music.ui.ios.compat.CircularProgressIndicator
import com.convx.music.ui.ios.compat.Icon
import com.convx.music.ui.ios.compat.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Self-contained compact dark-tinted mini-player bar for docking above the bottom navigation bar.
 * Polls playback progress internally (paused-aware & track-change-aware) when no [ProgressState] is supplied.
 */
@Composable
fun StreamMiniPlayer(
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StreamMiniPlayerContent(
        progressState = null,
        modifier = modifier,
        onExpand = onExpand,
    )
}

/**
 * Compact dark-tinted mini-player bar matching [StreamPlayer]:
 * rounded artwork, stacked title + artist/device subtitle,
 * audio-device switcher, circular +/check save toggle, play/pause with buffering indicator, and a slim 2dp bottom progress line.
 */
@Composable
fun StreamMiniPlayer(
    progressState: ProgressState,
    modifier: Modifier = Modifier,
    onExpand: (() -> Unit)? = null,
) {
    StreamMiniPlayerContent(
        progressState = progressState,
        modifier = modifier,
        onExpand = onExpand,
    )
}

@Composable
private fun StreamMiniPlayerContent(
    progressState: ProgressState?,
    modifier: Modifier,
    onExpand: (() -> Unit)?,
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
    val playbackState by playerConnection.playbackState.collectAsStateWithLifecycle()
    val currentSong by playerConnection.currentSong.collectAsStateWithLifecycle(initialValue = null)
    val canSkipNext by playerConnection.canSkipNext.collectAsStateWithLifecycle()
    val canSkipPrevious by playerConnection.canSkipPrevious.collectAsStateWithLifecycle()
    val audioOutput by rememberActiveAudioOutput()

    var showAudioDevices by remember { mutableStateOf(false) }

    var polledProgress by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playerConnection, progressState, isPlaying, mediaMetadata?.id) {
        if (progressState != null) return@LaunchedEffect
        val player = playerConnection.player
        fun updateProgress() {
            val dur = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
            polledProgress = if (dur > 0L) {
                (player.currentPosition.coerceAtLeast(0L).toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
        }
        updateProgress()
        if (!isPlaying) return@LaunchedEffect
        while (isActive) {
            delay(250L)
            updateProgress()
        }
    }

    val isLiked = currentSong?.song?.liked == true
    val isBuffering = playbackState == Player.STATE_BUFFERING
    val palette = rememberStreamArtworkPalette(mediaMetadata?.thumbnailUrl)
    val animatedSurface by animateColorAsState(
        targetValue = Color(palette.miniPlayerArgb),
        animationSpec = tween(durationMillis = 450),
        label = "streamMiniPlayerSurface",
    )
    val accentColor = Color(palette.accentColorArgb)

    val swipeOffsetX = remember { Animatable(0f) }

    val titleText = mediaMetadata?.title.orEmpty().ifBlank { stringResource(R.string.not_playing) }
    val artistText = mediaMetadata?.artists?.joinToString(", ") { it.name }.orEmpty()
    val activeDeviceName = audioOutput?.name?.takeIf { it.isNotBlank() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .height(56.dp)
            .clip(ContinuousRoundedRectangle(6.dp))
            .background(animatedSurface)
            .then(
                if (onExpand != null) Modifier.clickable(onClick = onExpand) else Modifier,
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 8.dp, end = 6.dp, bottom = 2.dp),
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(mediaMetadata?.thumbnailUrl)
                    .build(),
                contentDescription = stringResource(R.string.album_art),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(ContinuousRoundedRectangle(4.dp))
                    .background(Color.White.copy(alpha = 0.08f)),
            )

            Spacer(Modifier.width(10.dp))

            Column(
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer { translationX = swipeOffsetX.value * 0.35f }
                    .pointerInput(canSkipNext, canSkipPrevious) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { _, dragAmount ->
                                coroutineScope.launch {
                                    swipeOffsetX.snapTo((swipeOffsetX.value + dragAmount).coerceIn(-160f, 160f))
                                }
                            },
                            onDragEnd = {
                                val delta = swipeOffsetX.value
                                coroutineScope.launch {
                                    if (abs(delta) > 72f) {
                                        if (delta < 0f && canSkipNext) {
                                            playerConnection.seekToNext()
                                        } else if (delta > 0f && canSkipPrevious) {
                                            playerConnection.seekToPrevious()
                                        }
                                    }
                                    swipeOffsetX.animateTo(
                                        0f,
                                        spring(stiffness = Spring.StiffnessMediumLow),
                                    )
                                }
                            },
                            onDragCancel = {
                                coroutineScope.launch {
                                    swipeOffsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                }
                            },
                        )
                    },
            ) {
                Text(
                    text = titleText,
                    color = Color.White,
                    fontSize = 13.5.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.basicMarquee(),
                )
                if (activeDeviceName != null) {
                    Spacer(Modifier.height(1.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            painter = painterResource(audioOutputIconRes(audioOutput?.type)),
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = activeDeviceName,
                            color = accentColor,
                            fontSize = 11.5.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else if (artistText.isNotBlank()) {
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = artistText,
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.width(4.dp))

            StreamMiniIconButton(
                onClick = { showAudioDevices = true },
                contentDescription = stringResource(R.string.stream_player_audio_output),
            ) {
                Icon(
                    painter = painterResource(audioOutputIconRes(audioOutput?.type)),
                    contentDescription = stringResource(R.string.stream_player_audio_output),
                    tint = if (activeDeviceName != null) accentColor else Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp),
                )
            }

            StreamSaveToggleButton(
                isSaved = isLiked,
                accentColor = accentColor,
                onClick = playerConnection::toggleLike,
                circleSize = 22.dp,
                touchTargetSize = 36.dp,
            )

            StreamMiniIconButton(
                onClick = playerConnection::togglePlayPause,
                contentDescription = stringResource(R.string.play_pause),
            ) {
                if (isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = Color.White,
                    )
                } else {
                    Icon(
                        painter = painterResource(
                            if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                        ),
                        contentDescription = stringResource(R.string.play_pause),
                        tint = Color.White,
                        modifier = Modifier.size(25.dp),
                    )
                }
            }
        }

        // Bottom edge progress line read directly inside Canvas draw scope to avoid recomposition.
        Canvas(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .height(2.dp),
        ) {
            val fraction = progressState?.progress ?: polledProgress
            val radius = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(
                color = Color.White.copy(alpha = 0.22f),
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = radius,
            )
            if (fraction > 0f) {
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset.Zero,
                    size = Size(size.width * fraction, size.height),
                    cornerRadius = radius,
                )
            }
        }
    }

    if (showAudioDevices) {
        AudioDeviceMenu(onDismiss = { showAudioDevices = false })
    }
}

@Composable
private fun StreamMiniIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "streamMiniIconScale",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(38.dp)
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

private val streamPaletteCache = android.util.LruCache<String, StreamPlayerPalette>(32)

/** Extracts the dominant artwork color on IO (cached per URL) and derives a [StreamPlayerPalette]. */
@Composable
internal fun rememberStreamArtworkPalette(artworkUrl: String?): StreamPlayerPalette {
    val context = LocalContext.current
    var palette by remember(artworkUrl) {
        mutableStateOf(
            artworkUrl?.let { streamPaletteCache.get(it) } ?: StreamPlayerModel.derivePalette(null),
        )
    }

    LaunchedEffect(artworkUrl) {
        if (artworkUrl.isNullOrBlank()) {
            palette = StreamPlayerModel.derivePalette(null)
            return@LaunchedEffect
        }
        streamPaletteCache.get(artworkUrl)?.let { cached ->
            palette = cached
            return@LaunchedEffect
        }
        val dominant = withContext(Dispatchers.IO) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(artworkUrl)
                    .size(96, 96)
                    .allowHardware(false)
                    .build()
                val bitmap: Bitmap = context.imageLoader.execute(request).image?.toBitmap() ?: return@runCatching null
                val extracted = Palette.from(bitmap).clearFilters().generate()
                (extracted.vibrantSwatch ?: extracted.dominantSwatch ?: extracted.mutedSwatch)?.rgb
            }.getOrNull()
        }
        val derived = StreamPlayerModel.derivePalette(dominant)
        streamPaletteCache.put(artworkUrl, derived)
        palette = derived
    }

    return palette
}
