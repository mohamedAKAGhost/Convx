/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import coil3.compose.AsyncImage
import com.convx.music.LocalPlayerConnection
import com.convx.music.R
import com.convx.music.core.AudioDeviceMenu
import com.convx.music.ui.ios.compat.Icon
import com.convx.music.ui.ios.compat.IconButton
import com.convx.music.ui.ios.compat.Text
import com.convx.music.ui.player.StreamPlayerModel
import com.convx.music.ui.player.StreamSaveToggleButton
import com.convx.music.ui.screens.Screens
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

val StreamTabletSidebarWidth = 248.dp

private val SidebarSurface = Color(0xFF181818)
private val SidebarPureBlack = Color(0xFF0A0A0A)
private val SidebarAccentGreen = Color(StreamPlayerModel.ACCENT_MINT_ARGB)
private val SidebarMuted = Color(0xFFB3B3B3)
private val SidebarDivider = Color(0xFF282828)

/**
 * Persistent left navigation rail + docked Now Playing sidebar card for tablets
 * (`screenWidthDp >= 600`). Replaces the phone bottom nav bar and floating mini-player.
 */
@Composable
fun StreamTabletSidebar(
    currentRoute: String?,
    pureBlack: Boolean,
    onSelectTab: (Screens) -> Unit,
    onCreateClick: () -> Unit,
    onExpandPlayer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val playerConnection = LocalPlayerConnection.current
    val mediaMetadata by playerConnection?.mediaMetadata?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(null) }
    val isPlaying by playerConnection?.isEffectivelyPlaying?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(false) }
    val currentSong by playerConnection?.currentSong?.collectAsStateWithLifecycle(initialValue = null)
        ?: remember { mutableStateOf(null) }
    val canSkipPrevious by playerConnection?.canSkipPrevious?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(true) }
    val canSkipNext by playerConnection?.canSkipNext?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(true) }
    val isLiked = currentSong?.song?.liked == true

    var positionMs by remember(mediaMetadata?.id) { mutableLongStateOf(0L) }
    var durationMs by remember(mediaMetadata?.id) { mutableLongStateOf(0L) }
    var showAudioDevices by remember { mutableStateOf(false) }

    LaunchedEffect(playerConnection, mediaMetadata?.id, isPlaying) {
        if (playerConnection == null) return@LaunchedEffect
        val player = playerConnection.player
        positionMs = player.currentPosition.coerceAtLeast(0L)
        durationMs = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
        if (!isPlaying) return@LaunchedEffect
        while (isActive) {
            delay(500L)
            positionMs = player.currentPosition.coerceAtLeast(0L)
            durationMs = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
        }
    }

    val navItems = listOf(
        Triple(Screens.Home, R.drawable.home_filled, R.string.home),
        Triple(Screens.Search, R.drawable.search, R.string.search),
        Triple(Screens.Library, R.drawable.library_music, R.string.nav_your_library),
    )

    Row(
        modifier = modifier
            .width(StreamTabletSidebarWidth)
            .fillMaxHeight()
            .background(if (pureBlack) SidebarPureBlack else SidebarSurface),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top navigation items
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                navItems.forEach { (screen, iconRes, labelRes) ->
                    val isSelected = currentRoute == screen.route ||
                        (screen == Screens.Search && currentRoute?.startsWith("search/") == true)
                    TabletNavRow(
                        iconRes = iconRes,
                        label = stringResource(labelRes),
                        isSelected = isSelected,
                        onClick = { onSelectTab(screen) },
                    )
                }
                TabletNavRow(
                    iconRes = R.drawable.add,
                    label = stringResource(R.string.create),
                    isSelected = false,
                    onClick = onCreateClick,
                )
            }

            // Bottom docked Now Playing sidebar card
            val meta = mediaMetadata
            if (meta != null && playerConnection != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Large square artwork — tap to expand full-screen Now Playing
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF282828))
                            .clickable(role = Role.Button, onClick = onExpandPlayer),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!meta.thumbnailUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = meta.thumbnailUrl,
                                contentDescription = meta.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.music_note),
                                contentDescription = null,
                                tint = SidebarMuted,
                                modifier = Modifier.size(44.dp),
                            )
                        }
                    }

                    // Track title + artist + Save button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(onClick = onExpandPlayer),
                        ) {
                            Text(
                                text = meta.title,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = meta.artists.joinToString(", ") { it.name },
                                color = SidebarMuted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        StreamSaveToggleButton(
                            isSaved = isLiked,
                            accentColor = SidebarAccentGreen,
                            onClick = playerConnection::toggleLike,
                            circleSize = 22.dp,
                            touchTargetSize = 36.dp,
                        )
                    }

                    // Slim progress bar + timestamps
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val fraction = if (durationMs > 0L) {
                            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp),
                        ) {
                            val barH = 3.dp.toPx()
                            val cy = size.height / 2f
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.24f),
                                topLeft = Offset(0f, cy - barH / 2f),
                                size = Size(size.width, barH),
                                cornerRadius = CornerRadius(barH / 2f, barH / 2f),
                            )
                            val fillW = size.width * fraction
                            drawRoundRect(
                                color = Color.White,
                                topLeft = Offset(0f, cy - barH / 2f),
                                size = Size(fillW, barH),
                                cornerRadius = CornerRadius(barH / 2f, barH / 2f),
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 4.5.dp.toPx(),
                                center = Offset(fillW.coerceIn(4.5.dp.toPx(), size.width - 4.5.dp.toPx()), cy),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = StreamPlayerModel.formatTimestamp(positionMs),
                                color = SidebarMuted,
                                fontSize = 10.sp,
                            )
                            Text(
                                text = StreamPlayerModel.formatTimestamp(durationMs),
                                color = SidebarMuted,
                                fontSize = 10.sp,
                            )
                        }
                    }

                    // Prev | White circular Play/Pause | Next
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        IconButton(
                            onClick = { playerConnection.seekToPrevious() },
                            enabled = canSkipPrevious,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_widget_skip_previous),
                                contentDescription = stringResource(R.string.previous),
                                tint = Color.White.copy(alpha = if (canSkipPrevious) 1f else 0.4f),
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable(role = Role.Button, onClick = playerConnection::togglePlayPause),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                                ),
                                contentDescription = stringResource(R.string.play_pause),
                                tint = Color(StreamPlayerModel.BASE_DARK_ARGB),
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        IconButton(
                            onClick = { playerConnection.seekToNext() },
                            enabled = canSkipNext,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_widget_skip_next),
                                contentDescription = stringResource(R.string.next),
                                tint = Color.White.copy(alpha = if (canSkipNext) 1f else 0.4f),
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }

                    // Audio output device button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(
                            onClick = { showAudioDevices = true },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.speaker_apple),
                                contentDescription = stringResource(R.string.stream_player_audio_output),
                                tint = SidebarMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Text(
                            text = stringResource(R.string.lyrics),
                            color = SidebarMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable(onClick = onExpandPlayer)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        // Subtle right divider separating sidebar from content pane
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(SidebarDivider),
        )
    }

    if (showAudioDevices) {
        AudioDeviceMenu(onDismiss = { showAudioDevices = false })
    }
}

@Composable
private fun TabletNavRow(
    iconRes: Int,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .semantics { selected = isSelected }
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(24.dp)
                .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                .background(if (isSelected) SidebarAccentGreen else Color.Transparent),
        )
        Spacer(Modifier.width(14.dp))
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = if (isSelected) Color.White else SidebarMuted,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            color = if (isSelected) Color.White else SidebarMuted,
            fontSize = 14.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
