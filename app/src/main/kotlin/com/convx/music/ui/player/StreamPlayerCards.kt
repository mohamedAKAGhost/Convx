/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player

import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.convx.music.LocalDatabase
import com.convx.music.R
import com.convx.music.core.AudioDeviceType
import com.convx.music.db.entities.ArtistEntity
import com.convx.music.models.MediaMetadata
import com.convx.music.ui.ios.compat.Icon
import com.convx.music.ui.ios.compat.Text
import com.music.innertube.YouTube
import com.music.innertube.pages.ArtistPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val StreamCardSurfaceColor = Color(0xFF1F1F1F)

@DrawableRes
internal fun audioOutputIconRes(deviceType: AudioDeviceType?): Int = when (deviceType) {
    AudioDeviceType.BLUETOOTH,
    AudioDeviceType.WIRED_HEADPHONES,
    AudioDeviceType.USB_HEADSET,
    -> R.drawable.headset_applemusic
    else -> R.drawable.speaker_apple
}

/**
 * Shared save/like toggle used across Mini-Player, Now Playing, and Sticky Header:
 * circular `+` white outline when unsaved; solid green filled circle with dark checkmark when saved.
 */
@Composable
fun StreamSaveToggleButton(
    isSaved: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    circleSize: Dp = 26.dp,
    touchTargetSize: Dp = 40.dp,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "streamSaveToggleScale",
    )
    val fillColor by animateColorAsState(
        targetValue = if (isSaved) accentColor else Color.Transparent,
        animationSpec = tween(durationMillis = 180),
        label = "streamSaveToggleFill",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSaved) accentColor else Color.White.copy(alpha = 0.88f),
        animationSpec = tween(durationMillis = 180),
        label = "streamSaveToggleBorder",
    )
    val description = stringResource(
        if (isSaved) R.string.stream_player_saved_to_library else R.string.stream_player_save_to_library,
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(touchTargetSize)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClickLabel = description,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(circleSize)
                .clip(CircleShape)
                .background(fillColor)
                .border(width = 1.75.dp, color = borderColor, shape = CircleShape),
        ) {
            Crossfade(
                targetState = isSaved,
                animationSpec = tween(durationMillis = 160),
                label = "streamSaveToggleIcon",
            ) { saved ->
                Icon(
                    painter = painterResource(if (saved) R.drawable.check else R.drawable.add),
                    contentDescription = description,
                    tint = if (saved) Color(StreamPlayerModel.BASE_DARK_ARGB) else Color.White,
                    modifier = Modifier.size(circleSize * 0.62f),
                )
            }
        }
    }
}

private data class CachedArtistAbout(
    val page: ArtistPage?,
)

private val artistAboutCache = LruCache<String, CachedArtistAbout>(48)

/**
 * Dark rounded "About the artist" card rendered below the Lyrics preview card in Now Playing.
 * Caches remote [YouTube.artist] responses (including negative lookups) in memory to avoid
 * repeated fetches on scroll or infinite spinners for local/unlinked artists.
 */
@Composable
fun StreamAboutArtistCard(
    artistId: String?,
    artistName: String,
    fallbackArtworkUrl: String?,
    isLocalTrack: Boolean,
    onArtistClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (artistName.isBlank()) return
    val context = LocalContext.current
    val database = LocalDatabase.current.get()

    val validArtistId = artistId?.takeIf { it.isNotBlank() && !isLocalTrack }
    var cached by remember(validArtistId) {
        mutableStateOf(validArtistId?.let { artistAboutCache.get(it) })
    }

    LaunchedEffect(validArtistId) {
        if (validArtistId == null) {
            cached = CachedArtistAbout(page = null)
            return@LaunchedEffect
        }
        artistAboutCache.get(validArtistId)?.let { hit ->
            cached = hit
            return@LaunchedEffect
        }
        val fetchedPage = withContext(Dispatchers.IO) {
            try {
                YouTube.artist(validArtistId).getOrNull()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                null
            }
        }
        val entry = CachedArtistAbout(page = fetchedPage)
        artistAboutCache.put(validArtistId, entry)
        cached = entry
    }

    val artistPage = cached?.page
    val bannerUrl = artistPage?.artist?.thumbnail?.takeIf { it.isNotBlank() } ?: fallbackArtworkUrl
    val statsLine = artistPage?.monthlyListenerCount?.takeIf { it.isNotBlank() }
        ?: artistPage?.subscriberCountText?.takeIf { it.isNotBlank() }
    val bio = artistPage?.description?.trim()?.takeIf { it.isNotBlank() }

    val libraryArtist by remember(validArtistId) {
        if (validArtistId != null) database.artist(validArtistId) else kotlinx.coroutines.flow.flowOf(null)
    }.collectAsState(initial = null)
    val isFollowing = libraryArtist?.artist?.bookmarkedAt != null

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(StreamCardSurfaceColor)
            .then(
                if (validArtistId != null) {
                    Modifier.clickable { onArtistClick(validArtistId) }
                } else {
                    Modifier
                },
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(196.dp)
                .background(Color.White.copy(alpha = 0.06f)),
        ) {
            if (!bannerUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(bannerUrl)
                        .build(),
                    contentDescription = artistName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.58f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
            Text(
                text = stringResource(R.string.stream_player_about_the_artist),
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(16.dp),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = artistPage?.artist?.title?.takeIf { it.isNotBlank() } ?: artistName,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!statsLine.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = statsLine,
                            color = Color.White.copy(alpha = 0.68f),
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (validArtistId != null) {
                    Spacer(Modifier.width(12.dp))
                    StreamFollowPillButton(
                        isFollowing = isFollowing,
                        onClick = {
                            val current = libraryArtist
                            database.query {
                                if (current != null) {
                                    update(current.artist.toggleLike())
                                } else {
                                    insert(
                                        ArtistEntity(
                                            id = validArtistId,
                                            name = artistPage?.artist?.title?.takeIf { it.isNotBlank() } ?: artistName,
                                            channelId = artistPage?.artist?.channelId,
                                            thumbnailUrl = bannerUrl,
                                        ).toggleLike(),
                                    )
                                }
                            }
                        },
                    )
                }
            }

            if (!bio.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = bio,
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Dark rounded "Credits" card showing participating artists with Follow pills
 * and a green "Show all" trigger opening full media details.
 */
@Composable
fun StreamCreditsCard(
    mediaId: String?,
    artists: List<MediaMetadata.Artist>,
    accentColor: Color,
    onShowAll: () -> Unit,
    onArtistClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (artists.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(StreamCardSurfaceColor)
            .padding(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.stream_player_credits),
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (!mediaId.isNullOrBlank()) {
                Text(
                    text = stringResource(R.string.stream_player_show_all),
                    color = accentColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onShowAll)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            artists.forEachIndexed { index, artist ->
                StreamCreditArtistRow(
                    artist = artist,
                    role = stringResource(
                        if (index == 0) R.string.stream_player_main_artist else R.string.stream_player_featured_artist,
                    ),
                    onArtistClick = onArtistClick,
                )
            }
        }
    }
}

@Composable
private fun StreamCreditArtistRow(
    artist: MediaMetadata.Artist,
    role: String,
    onArtistClick: (String) -> Unit,
) {
    val database = LocalDatabase.current.get()
    val artistId = artist.id?.takeIf { it.isNotBlank() }
    val libraryArtist by remember(artistId) {
        if (artistId != null) database.artist(artistId) else kotlinx.coroutines.flow.flowOf(null)
    }.collectAsState(initial = null)
    val isFollowing = libraryArtist?.artist?.bookmarkedAt != null

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (artistId != null) {
                    Modifier.clickable { onArtistClick(artistId) }
                } else {
                    Modifier
                },
            ),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artist.name,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = role,
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (artistId != null) {
            Spacer(Modifier.width(12.dp))
            StreamFollowPillButton(
                isFollowing = isFollowing,
                onClick = {
                    val current = libraryArtist
                    database.query {
                        if (current != null) {
                            update(current.artist.toggleLike())
                        } else {
                            insert(
                                ArtistEntity(
                                    id = artistId,
                                    name = artist.name,
                                ).toggleLike(),
                            )
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun StreamFollowPillButton(
    isFollowing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "streamFollowPillScale",
    )
    val borderColor = if (isFollowing) Color.White else Color.White.copy(alpha = 0.45f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .border(width = 1.dp, color = borderColor, shape = CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(horizontal = 16.dp, vertical = 7.dp),
    ) {
        Text(
            text = stringResource(
                if (isFollowing) R.string.stream_player_following else R.string.stream_player_follow,
            ),
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
