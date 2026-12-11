/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player

import android.content.Intent
import android.widget.Toast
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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.convx.music.LocalDatabase
import com.convx.music.LocalPlayerConnection
import com.convx.music.R
import com.convx.music.constants.AiProviderKey
import com.convx.music.constants.DeeplApiKey
import com.convx.music.constants.DeeplFormalityKey
import com.convx.music.constants.OpenRouterApiKey
import com.convx.music.constants.OpenRouterBaseUrlKey
import com.convx.music.constants.OpenRouterModelKey
import com.convx.music.constants.StreamLyricsZoomKey
import com.convx.music.constants.TranslateLanguageKey
import com.convx.music.constants.TranslateModeKey
import com.convx.music.core.ActiveAudioOutput
import com.convx.music.core.AudioDeviceMenu
import com.convx.music.db.entities.LyricsEntity
import com.convx.music.extensions.toggleRepeatMode
import com.convx.music.lyrics.LyricsTranslationHelper
import com.convx.music.ui.component.BottomSheetState
import com.convx.music.ui.component.LocalBottomSheetPageState
import com.convx.music.ui.component.LocalMenuState
import com.convx.music.ui.component.shapes.ContinuousRoundedRectangle
import com.convx.music.ui.ios.compat.Icon
import com.convx.music.ui.ios.compat.LocalTextStyle
import com.convx.music.ui.ios.compat.Text
import com.convx.music.ui.menu.PlayerMenu
import com.convx.music.ui.utils.ShowMediaInfo
import com.convx.music.utils.ShareUtils
import com.convx.music.utils.rememberPreference
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val StreamPlayerFontFamily = FontFamily(
    Font(R.font.sf_pro_text_regular, FontWeight.Normal),
    Font(R.font.sf_pro_text_medium, FontWeight.Medium),
    Font(R.font.sf_pro_text_semibold, FontWeight.SemiBold),
    Font(R.font.sf_pro_text_bold, FontWeight.Bold),
)

private enum class StreamPlayerOverlay {
    NONE,
    LYRICS,
    QUEUE,
}

/**
 * Full-screen Stream Now Playing layout:
 * album-tinted vertical gradient into deep charcoal, sticky compact top header on scroll,
 * swipeable hero artwork, slim high-contrast scrubber, 5-button transport row,
 * live audio output bar, RTL-aware Lyrics preview card, About the artist & Credits cards,
 * full-screen lyrics overlay, and Cupertino modal Queue sheet.
 */
@Composable
fun StreamPlayer(
    state: BottomSheetState,
    navController: NavController,
    modifier: Modifier = Modifier,
    isSheetExpanded: Boolean = true,
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val menuState = LocalMenuState.current
    val bottomSheetPageState = LocalBottomSheetPageState.current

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
    val audioOutput by rememberActiveAudioOutput()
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
    val stickyHeaderColor by animateColorAsState(
        targetValue = Color(palette.miniPlayerArgb),
        animationSpec = tween(durationMillis = 450),
        label = "streamStickyHeaderColor",
    )
    val accentColor = Color(palette.accentColorArgb)

    var activeOverlay by remember { mutableStateOf(StreamPlayerOverlay.NONE) }
    var showAudioDevices by remember { mutableStateOf(false) }

    LaunchedEffect(playerConnection) {
        playerConnection.requestShowLyrics.collect { requested ->
            if (requested) {
                activeOverlay = StreamPlayerOverlay.LYRICS
                playerConnection.requestShowLyrics.value = false
            }
        }
    }

    LaunchedEffect(playerConnection) {
        playerConnection.requestShowQueue.collect { requested ->
            if (requested) {
                activeOverlay = StreamPlayerOverlay.QUEUE
                playerConnection.requestShowQueue.value = false
            }
        }
    }

    BackHandler(enabled = activeOverlay != StreamPlayerOverlay.NONE) {
        activeOverlay = StreamPlayerOverlay.NONE
    }

    val isMainPollingActive = isSheetExpanded && activeOverlay == StreamPlayerOverlay.NONE
    val scrollState = rememberScrollState()
    val stickyThresholdPx = remember(density) { with(density) { 420.dp.toPx() } }
    val showStickyHeader by remember(scrollState, stickyThresholdPx) {
        derivedStateOf { scrollState.value > stickyThresholdPx }
    }

    val (rawContextHeader, rawContextTitle) = remember(queueTitle, mediaMetadata?.album?.title) {
        StreamPlayerModel.formatPlayingFromContext(queueTitle, mediaMetadata?.album?.title)
    }
    val playingFromHeader = if (rawContextHeader == "Playing from Album") {
        stringResource(R.string.stream_player_playing_from_album)
    } else {
        stringResource(R.string.stream_player_playing_from)
    }
    val playingFromLabel = rawContextTitle.ifBlank { stringResource(R.string.app_name) }

    val openPlayerMenu: () -> Unit = {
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
    }

    val navigateToArtist: (String) -> Unit = { artistId ->
        state.collapseSoft()
        navController.navigate("artist/$artistId")
    }

    val sleepTimer = playerConnection.service.sleepTimer
    var showSleepTimerSheet by remember { mutableStateOf(false) }

    CompositionLocalProvider(
        LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = StreamPlayerFontFamily),
    ) {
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
            // Top bar: collapse chevron, Playing from context, vertical overflow menu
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
                        text = playingFromHeader,
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                    )
                    Text(
                        text = playingFromLabel,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                StreamPressIconButton(
                    size = 42.dp,
                    contentDescription = stringResource(R.string.more_options),
                    onClick = openPlayerMenu,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.more_vert),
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

            // Track Info + Circular +/Check Save button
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

                StreamSaveToggleButton(
                    isSaved = isLiked,
                    accentColor = accentColor,
                    onClick = playerConnection::toggleLike,
                    circleSize = 26.dp,
                    touchTargetSize = 44.dp,
                )
            }

            Spacer(Modifier.height(18.dp))

            // Isolated high-contrast scrubber (polling gated on sheet & overlay visibility)
            StreamSeekBar(
                mediaId = mediaMetadata?.id,
                isPlaying = isPlaying,
                pollingEnabled = isMainPollingActive,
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
                        modifier = Modifier.size(36.dp),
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
                        modifier = Modifier.size(36.dp),
                    )
                }

                val sleepTimerActive = sleepTimer.isActive
                StreamToggleDotButton(
                    active = sleepTimerActive,
                    accentColor = accentColor,
                    contentDescription = stringResource(R.string.sleep_timer),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showSleepTimerSheet = true
                    },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.timer),
                        contentDescription = stringResource(R.string.sleep_timer),
                        tint = if (sleepTimerActive) accentColor else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // Bottom utility bar: Live Audio Output on left; Share & Queue pinned flush right
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp),
            ) {
                val outputName = audioOutput?.name?.takeIf { it.isNotBlank() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clip(ContinuousRoundedRectangle(999.dp))
                        .clickable { showAudioDevices = true }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                ) {
                    Icon(
                        painter = painterResource(audioOutputIconRes(audioOutput?.type)),
                        contentDescription = stringResource(R.string.stream_player_audio_output),
                        tint = if (outputName != null) accentColor else Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = outputName ?: stringResource(R.string.stream_player_audio_output),
                        color = if (outputName != null) accentColor else Color.White.copy(alpha = 0.72f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.width(8.dp))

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
                pollingEnabled = isMainPollingActive,
                cardColor = lyricsCardColor,
                onExpand = { activeOverlay = StreamPlayerOverlay.LYRICS },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            )

            val primaryArtist = mediaMetadata?.artists?.firstOrNull()
            if (primaryArtist != null) {
                Spacer(Modifier.height(16.dp))
                StreamAboutArtistCard(
                    artistId = primaryArtist.id,
                    artistName = primaryArtist.name,
                    fallbackArtworkUrl = mediaMetadata?.thumbnailUrl,
                    isLocalTrack = mediaMetadata?.isLocalFile == true,
                    onArtistClick = navigateToArtist,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }

            val trackArtists = mediaMetadata?.artists.orEmpty()
            if (trackArtists.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                StreamCreditsCard(
                    mediaId = mediaMetadata?.id,
                    artists = trackArtists,
                    accentColor = accentColor,
                    onShowAll = {
                        mediaMetadata?.id?.let { id ->
                            bottomSheetPageState.showFloating { ShowMediaInfo(id) }
                        }
                    },
                    onArtistClick = navigateToArtist,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }

            Spacer(Modifier.height(36.dp))
        }

        // Sticky Compact Top Header pinned on scroll
        AnimatedVisibility(
            visible = showStickyHeader && activeOverlay == StreamPlayerOverlay.NONE,
            enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { -it / 3 },
            exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { -it / 3 },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            StreamStickyTopHeader(
                mediaId = mediaMetadata?.id,
                title = mediaMetadata?.title.orEmpty().ifBlank { stringResource(R.string.not_playing) },
                artist = mediaMetadata?.artists?.joinToString(", ") { it.name }.orEmpty(),
                audioOutput = audioOutput,
                isSaved = isLiked,
                isPlaying = isPlaying,
                pollingEnabled = showStickyHeader && isMainPollingActive,
                surfaceColor = stickyHeaderColor,
                accentColor = accentColor,
                onToggleSave = playerConnection::toggleLike,
                onTogglePlayPause = playerConnection::togglePlayPause,
                onOpenAudioDevices = { showAudioDevices = true },
            )
        }

        // Full-screen Synced Lyrics overlay
        AnimatedVisibility(
            visible = activeOverlay == StreamPlayerOverlay.LYRICS,
            enter = fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 8 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(220)) { it / 8 },
            modifier = Modifier.fillMaxSize(),
        ) {
            StreamFullLyricsOverlay(
                songId = mediaMetadata?.id.orEmpty(),
                title = mediaMetadata?.title.orEmpty(),
                artist = mediaMetadata?.artists?.joinToString(", ") { it.name }.orEmpty(),
                lyricsEntity = currentLyrics,
                rawLyrics = currentLyrics?.lyrics,
                isPlaying = isPlaying,
                pollingEnabled = isSheetExpanded && activeOverlay == StreamPlayerOverlay.LYRICS,
                backgroundColor = lyricsCardColor,
                onClose = { activeOverlay = StreamPlayerOverlay.NONE },
                onOpenMenu = openPlayerMenu,
                onTogglePlayPause = playerConnection::togglePlayPause,
            )
        }

        // Dark rounded Cupertino Modal Queue sheet
        if (activeOverlay == StreamPlayerOverlay.QUEUE) {
            StreamQueueSheet(
                onDismiss = { activeOverlay = StreamPlayerOverlay.NONE },
                audioOutput = audioOutput,
                accentColor = accentColor,
            )
        }

        if (showAudioDevices) {
            AudioDeviceMenu(onDismiss = { showAudioDevices = false })
        }

        if (showSleepTimerSheet) {
            StreamSleepTimerSheet(
                sleepTimer = sleepTimer,
                accentColor = accentColor,
                onDismiss = { showSleepTimerSheet = false },
            )
        }
    }
    }
}

@Composable
private fun StreamStickyTopHeader(
    mediaId: String?,
    title: String,
    artist: String,
    audioOutput: ActiveAudioOutput?,
    isSaved: Boolean,
    isPlaying: Boolean,
    pollingEnabled: Boolean,
    surfaceColor: Color,
    accentColor: Color,
    onToggleSave: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onOpenAudioDevices: () -> Unit,
) {
    val playerConnection = LocalPlayerConnection.current
    var progressFraction by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(playerConnection, mediaId, isPlaying, pollingEnabled) {
        if (playerConnection == null || !pollingEnabled) return@LaunchedEffect
        val player = playerConnection.player
        fun updateProgress() {
            val dur = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
            progressFraction = if (dur > 0L) {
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

    val titleArtistAnnotated = remember(title, artist) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold)) {
                append(title)
            }
            if (artist.isNotBlank()) {
                withStyle(SpanStyle(color = Color.White.copy(alpha = 0.70f), fontWeight = FontWeight.Normal)) {
                    append(" • ")
                    append(artist)
                }
            }
        }
    }
    val deviceName = audioOutput?.name?.takeIf { it.isNotBlank() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(surfaceColor)
            .statusBarsPadding(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(start = 18.dp, end = 8.dp),
        ) {
            Column(
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = titleArtistAnnotated,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.basicMarquee(),
                )
                if (deviceName != null) {
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.clickable(onClick = onOpenAudioDevices),
                    ) {
                        Icon(
                            painter = painterResource(audioOutputIconRes(audioOutput?.type)),
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = deviceName,
                            color = accentColor,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(Modifier.width(6.dp))

            StreamSaveToggleButton(
                isSaved = isSaved,
                accentColor = accentColor,
                onClick = onToggleSave,
                circleSize = 23.dp,
                touchTargetSize = 38.dp,
            )

            StreamPressIconButton(
                size = 38.dp,
                contentDescription = stringResource(R.string.play_pause),
                onClick = onTogglePlayPause,
            ) {
                Icon(
                    painter = painterResource(
                        if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                    ),
                    contentDescription = stringResource(R.string.play_pause),
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp),
        ) {
            drawRect(color = Color.White.copy(alpha = 0.20f))
            if (progressFraction > 0f) {
                drawRect(
                    color = Color.White,
                    size = Size(size.width * progressFraction, size.height),
                )
            }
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
    mediaId: String?,
    isPlaying: Boolean,
    pollingEnabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val haptic = LocalHapticFeedback.current

    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(playerConnection, mediaId, isPlaying, pollingEnabled) {
        if (!pollingEnabled) return@LaunchedEffect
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
            modifier = Modifier.size(34.dp),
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
    modifier: Modifier = Modifier,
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
        modifier = modifier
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
    pollingEnabled: Boolean,
    cardColor: Color,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val playerConnection = LocalPlayerConnection.current
    val parsed = remember(rawLyrics) { StreamPlayerModel.parseLyrics(rawLyrics) }
    var activeIndex by remember(parsed) { mutableIntStateOf(if (parsed.isSynced) 0 else -1) }

    LaunchedEffect(playerConnection, isPlaying, pollingEnabled, parsed) {
        if (playerConnection == null || !parsed.isSynced || !pollingEnabled) return@LaunchedEffect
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
        Text(
            text = stringResource(R.string.stream_player_lyrics_preview),
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
        )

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
                Column(modifier = Modifier.fillMaxWidth()) {
                    val currentRtl = StreamPlayerModel.isRtlText(shown.currentLine)
                    Text(
                        text = shown.currentLine,
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 26.sp,
                        textAlign = if (currentRtl) TextAlign.Right else TextAlign.Left,
                        style = TextStyle(
                            textDirection = if (currentRtl) TextDirection.Rtl else TextDirection.Ltr,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    shown.upcomingLines.forEach { line ->
                        Spacer(Modifier.height(8.dp))
                        val lineRtl = StreamPlayerModel.isRtlText(line)
                        Text(
                            text = line,
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 24.sp,
                            textAlign = if (lineRtl) TextAlign.Right else TextAlign.Left,
                            style = TextStyle(
                                textDirection = if (lineRtl) TextDirection.Rtl else TextDirection.Ltr,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Bottom-left solid white "Show lyrics" pill
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable(onClick = onExpand)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(
                    text = stringResource(R.string.stream_player_show_lyrics),
                    color = Color(StreamPlayerModel.BASE_DARK_ARGB),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun StreamFullLyricsOverlay(
    songId: String,
    title: String,
    artist: String,
    lyricsEntity: LyricsEntity?,
    rawLyrics: String?,
    isPlaying: Boolean,
    pollingEnabled: Boolean,
    backgroundColor: Color,
    onClose: () -> Unit,
    onOpenMenu: () -> Unit,
    onTogglePlayPause: () -> Unit,
) {
    val playerConnection = LocalPlayerConnection.current
    val context = LocalContext.current
    val database = LocalDatabase.current.get()
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val parsed = remember(rawLyrics) { StreamPlayerModel.parseLyrics(rawLyrics) }
    val listState = rememberLazyListState()

    val openRouterApiKey by rememberPreference(OpenRouterApiKey, "")
    val deeplApiKey by rememberPreference(DeeplApiKey, "")
    val aiProvider by rememberPreference(AiProviderKey, "OpenRouter")
    val openRouterBaseUrl by rememberPreference(
        OpenRouterBaseUrlKey,
        "https://openrouter.ai/api/v1/chat/completions",
    )
    val openRouterModel by rememberPreference(OpenRouterModelKey, "google/gemini-2.5-flash-lite")
    val translateLanguage by rememberPreference(TranslateLanguageKey, "en")
    val translateMode by rememberPreference(TranslateModeKey, "Literal")
    val deeplFormality by rememberPreference(DeeplFormalityKey, "default")

    val translationStatus by LyricsTranslationHelper.status.collectAsStateWithLifecycle()
    val hasActiveTranslations by LyricsTranslationHelper.hasActiveTranslations.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        LyricsTranslationHelper.setCompositionActive(true)
        onDispose {
            LyricsTranslationHelper.setCompositionActive(false)
            LyricsTranslationHelper.cancelTranslation()
            LyricsTranslationHelper.resetStatus()
        }
    }

    LaunchedEffect(translationStatus) {
        val status = translationStatus
        if (status is LyricsTranslationHelper.TranslationStatus.Error) {
            Toast.makeText(context, status.message, Toast.LENGTH_SHORT).show()
            LyricsTranslationHelper.resetStatus()
        }
    }

    LaunchedEffect(parsed, lyricsEntity, translateLanguage, translateMode) {
        if (parsed.isSynced && lyricsEntity != null) {
            LyricsTranslationHelper.loadTranslationsFromDatabase(
                lyrics = parsed.syncedEntries,
                lyricsEntity = lyricsEntity,
                targetLanguage = translateLanguage,
                mode = translateMode,
            )
        }
    }

    var activeIndex by remember(parsed) { mutableIntStateOf(if (parsed.isSynced) 0 else -1) }
    var isAutoScrollPaused by remember { mutableStateOf(false) }
    var lastManualDragAtMs by remember { mutableLongStateOf(0L) }
    val isUserDragging by listState.interactionSource.collectIsDraggedAsState()

    val (savedLyricsZoom, setSavedLyricsZoom) = rememberPreference(StreamLyricsZoomKey, 1f)
    var liveZoom by remember { mutableFloatStateOf(savedLyricsZoom.coerceIn(0.70f, 1.70f)) }
    var isPinching by remember { mutableStateOf(false) }
    var showZoomBadge by remember { mutableStateOf(false) }

    // Sync initial DataStore value without replacing liveZoom's MutableFloatState instance.
    LaunchedEffect(savedLyricsZoom) {
        if (!isPinching) {
            liveZoom = savedLyricsZoom.coerceIn(0.70f, 1.70f)
        }
    }

    LaunchedEffect(isPinching) {
        if (isPinching) {
            showZoomBadge = true
        } else if (showZoomBadge) {
            setSavedLyricsZoom(liveZoom.coerceIn(0.70f, 1.70f))
            delay(900L)
            showZoomBadge = false
        }
    }

    // Only real user finger drags pause auto-scroll — never programmatic animateScrollToItem().
    LaunchedEffect(isUserDragging) {
        if (isUserDragging) {
            isAutoScrollPaused = true
            lastManualDragAtMs = System.currentTimeMillis()
        }
    }

    // Automatically resume auto-scrolling 3.5s after the user finishes dragging.
    LaunchedEffect(lastManualDragAtMs, isUserDragging) {
        if (!isAutoScrollPaused || isUserDragging) return@LaunchedEffect
        delay(3_500L)
        isAutoScrollPaused = false
    }

    // Track active synced lyric line at 100ms while playing; only updates state when line index changes.
    LaunchedEffect(playerConnection, isPlaying, pollingEnabled, parsed) {
        if (playerConnection == null || !parsed.isSynced || !pollingEnabled) return@LaunchedEffect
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
    LaunchedEffect(activeIndex, isAutoScrollPaused, parsed) {
        if (activeIndex < 0 || !parsed.isSynced || isAutoScrollPaused) return@LaunchedEffect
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
        // Centered header: left expand_more, center title/artist, right more_vert
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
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

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = artist,
                    color = Color.White.copy(alpha = 0.80f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            StreamPressIconButton(
                size = 40.dp,
                contentDescription = stringResource(R.string.more_options),
                onClick = onOpenMenu,
            ) {
                Icon(
                    painter = painterResource(R.drawable.more_vert),
                    contentDescription = stringResource(R.string.more_options),
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        var pinchActive = false
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount >= 2) {
                                val zoomChange = event.calculateZoom()
                                if (zoomChange != 1f) {
                                    if (!pinchActive) {
                                        pinchActive = true
                                        isPinching = true
                                    }
                                    liveZoom = (liveZoom * zoomChange).coerceIn(0.70f, 1.70f)
                                    event.changes.forEach { it.consume() }
                                }
                            } else {
                                if (pinchActive) {
                                    pinchActive = false
                                    isPinching = false
                                }
                                if (pressedCount == 0) {
                                    break
                                }
                            }
                        }
                    }
                },
        ) {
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
                        verticalArrangement = Arrangement.spacedBy((18f * liveZoom).dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        itemsIndexed(
                            items = parsed.syncedEntries,
                            key = { index, entry -> "${index}_${entry.time}" },
                        ) { index, entry ->
                            val isActiveLine = index == activeIndex
                            val isPassed = index < activeIndex
                            val translated by entry.translatedTextFlow.collectAsStateWithLifecycle()
                            StreamSyncedLyricLine(
                                text = entry.text,
                                translatedText = translated,
                                isActive = isActiveLine,
                                isPassed = isPassed,
                                zoomScale = liveZoom,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    isAutoScrollPaused = false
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
                        verticalArrangement = Arrangement.spacedBy((14f * liveZoom).dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        itemsIndexed(
                            items = parsed.plainLines,
                            key = { index, _ -> index },
                        ) { _, line ->
                            val isRtl = StreamPlayerModel.isRtlText(line)
                            Text(
                                text = line,
                                color = Color.White.copy(alpha = 0.92f),
                                fontSize = (21f * liveZoom).sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = (29f * liveZoom).sp,
                                textAlign = if (isRtl) TextAlign.Right else TextAlign.Left,
                                style = TextStyle(
                                    fontFamily = StreamPlayerFontFamily,
                                    textDirection = if (isRtl) TextDirection.Rtl else TextDirection.Ltr,
                                ),
                                modifier = Modifier.fillMaxWidth(),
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

            // Floating zoom percentage indicator — visible only while pinching.
            androidx.compose.animation.AnimatedVisibility(
                visible = showZoomBadge,
                enter = fadeIn(tween(120)),
                exit = fadeOut(tween(220)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "${(liveZoom * 100).roundToInt()}%",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // Quick pill to snap back to the current lyric line after a manual scroll.
            androidx.compose.animation.AnimatedVisibility(
                visible = parsed.isSynced && isAutoScrollPaused,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(180)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            isAutoScrollPaused = false
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = stringResource(R.string.stream_player_resume_sync),
                        color = Color.Black,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Bottom-left Translate pill above the scrubber (synced lyrics only)
        if (parsed.isSynced) {
            val isTranslating = translationStatus is LyricsTranslationHelper.TranslationStatus.Translating
            val pillLabel = when {
                isTranslating -> stringResource(R.string.stream_player_translating)
                hasActiveTranslations -> stringResource(R.string.stream_player_original)
                else -> stringResource(R.string.stream_player_translate)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.26f))
                        .clickable(enabled = !isTranslating) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (hasActiveTranslations) {
                                parsed.syncedEntries.forEach { it.translatedTextFlow.value = null }
                                LyricsTranslationHelper.triggerClearTranslations()
                                return@clickable
                            }
                            val effectiveApiKey = if (aiProvider == "DeepL") deeplApiKey else openRouterApiKey
                            if (effectiveApiKey.isBlank()) {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.ai_api_key_required),
                                    Toast.LENGTH_SHORT,
                                ).show()
                                return@clickable
                            }
                            if (parsed.syncedEntries.isNotEmpty()) {
                                LyricsTranslationHelper.translateLyrics(
                                    lyrics = parsed.syncedEntries,
                                    targetLanguage = translateLanguage,
                                    apiKey = openRouterApiKey,
                                    baseUrl = openRouterBaseUrl,
                                    model = openRouterModel,
                                    mode = translateMode,
                                    scope = scope,
                                    context = context,
                                    provider = aiProvider,
                                    deeplApiKey = deeplApiKey,
                                    deeplFormality = deeplFormality,
                                    useStreaming = true,
                                    songId = songId,
                                    database = database,
                                )
                            } else {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.ai_error_no_lyrics),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.translate),
                        contentDescription = pillLabel,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = pillLabel,
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Full-width scrubber
        StreamSeekBar(
            mediaId = songId,
            isPlaying = isPlaying,
            pollingEnabled = pollingEnabled,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 6.dp),
        )

        // Centered large white circular Play/Pause + right-aligned Share button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            Box(modifier = Modifier.align(Alignment.Center)) {
                StreamPlayPauseCircleButton(
                    isPlaying = isPlaying,
                    onClick = onTogglePlayPause,
                )
            }

            StreamPressIconButton(
                size = 44.dp,
                contentDescription = stringResource(R.string.share),
                onClick = {
                    val shareBody = buildString {
                        if (title.isNotBlank()) {
                            append(title)
                            if (artist.isNotBlank()) {
                                append(" — ")
                                append(artist)
                            }
                        }
                        val activeLine = if (parsed.isSynced && activeIndex in parsed.syncedEntries.indices) {
                            parsed.syncedEntries[activeIndex].text
                        } else {
                            null
                        }
                        if (!activeLine.isNullOrBlank()) {
                            if (isNotEmpty()) append("\n\n")
                            append("\"$activeLine\"")
                        }
                        if (songId.isNotBlank()) {
                            if (isNotEmpty()) append("\n\n")
                            append(ShareUtils.songUrl(songId))
                        }
                    }.ifBlank { return@StreamPressIconButton }

                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareBody)
                    }
                    context.startActivity(Intent.createChooser(intent, null))
                },
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                Icon(
                    painter = painterResource(R.drawable.share),
                    contentDescription = stringResource(R.string.share),
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun StreamSyncedLyricLine(
    text: String,
    translatedText: String?,
    isActive: Boolean,
    isPassed: Boolean,
    zoomScale: Float = 1f,
    onClick: () -> Unit,
) {
    val isRtl = remember(text) { StreamPlayerModel.isRtlText(text) }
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = animatedAlpha
                scaleX = animatedScale
                scaleY = animatedScale
                transformOrigin = if (isRtl) TransformOrigin(1f, 0.5f) else TransformOrigin(0f, 0.5f)
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = (23f * zoomScale).sp,
            fontWeight = FontWeight.Bold,
            lineHeight = (31f * zoomScale).sp,
            textAlign = if (isRtl) TextAlign.Right else TextAlign.Left,
            style = TextStyle(
                fontFamily = StreamPlayerFontFamily,
                textDirection = if (isRtl) TextDirection.Rtl else TextDirection.Ltr,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        if (!translatedText.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            val transRtl = remember(translatedText) { StreamPlayerModel.isRtlText(translatedText) }
            Text(
                text = translatedText,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = (15f * zoomScale).sp,
                fontWeight = FontWeight.Medium,
                lineHeight = (21f * zoomScale).sp,
                textAlign = if (transRtl) TextAlign.Right else TextAlign.Left,
                style = TextStyle(
                    fontFamily = StreamPlayerFontFamily,
                    textDirection = if (transRtl) TextDirection.Rtl else TextDirection.Ltr,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
