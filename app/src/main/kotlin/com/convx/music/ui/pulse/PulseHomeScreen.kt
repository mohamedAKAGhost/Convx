/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.pulse

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PulseHomeScreen(
    library: PulseLibrary,
    currentTrackId: String?,
    offlineMode: Boolean,
    onPlay: (PulseTrack, List<PulseTrack>) -> Unit,
    onLike: (PulseTrack) -> Unit,
    onDownload: (PulseTrack) -> Unit,
    onOpenLiked: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var selectedFilter by remember { mutableStateOf("All") }
    val filters = listOf("All", "Music", "Online", "Local")

    val tracks = remember(library, selectedFilter) {
        when (selectedFilter) {
            "Online" -> library.feed.filter { it.source == PulseSource.ONLINE }
            "Local" -> library.local
            else -> library.feed
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF1E3228), PulseBlack, PulseBlack),
                    endY = 520f,
                ),
            ),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 150.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PulseAvatar(onClick = onOpenSettings)
                    filters.forEach { label ->
                        PulsePill(label = label, selected = selectedFilter == label) {
                            selectedFilter = label
                        }
                    }
                }
            }

            if (tracks.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = if (selectedFilter == "Local") "No local audio files yet" else "Start listening",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (selectedFilter == "Local") {
                                "Open Library and tap the folder icon to scan audio files on this device."
                            } else {
                                "Search for songs, artists, or playlists to build your home feed."
                            },
                            color = PulseSubtext,
                            fontSize = 13.5.sp,
                        )
                        Button(
                            onClick = onOpenSearch,
                            colors = ButtonDefaults.buttonColors(containerColor = PulseGreen, contentColor = Color.Black),
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Search Music", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                // 2x3 compact quick-picks grid with Liked Songs as the first purple-gradient card.
                item {
                    val gridItems: List<PulseTrack?> = buildList {
                        add(null) // Liked Songs card
                        addAll(tracks.take(5))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        gridItems.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                pair.forEach { item ->
                                    if (item == null) {
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(56.dp)
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(PulseCard)
                                                .clickable(onClick = onOpenLiked),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(56.dp)
                                                    .background(Brush.linearGradient(PulseLikedGradient)),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    Icons.Filled.Favorite,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(22.dp),
                                                )
                                            }
                                            Text(
                                                text = "Liked Songs",
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 2,
                                                lineHeight = 15.sp,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 8.dp),
                                            )
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(56.dp)
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(PulseCard)
                                                .clickable { onPlay(item, tracks) },
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            PulseArtwork(
                                                url = item.artworkUrl,
                                                contentDescription = item.title,
                                                modifier = Modifier.size(56.dp),
                                            )
                                            Text(
                                                text = item.title,
                                                color = if (currentTrackId == item.id) PulseGreen else Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 2,
                                                lineHeight = 15.sp,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 8.dp),
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                // Made For You horizontal square carousel.
                item {
                    val carousel = remember(library, tracks) {
                        (library.quickPicks + tracks).distinctBy { it.id }.take(12)
                    }
                    Text(
                        text = "Made For You",
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(carousel, key = { "mfy_${it.id}" }) { track ->
                            Column(
                                modifier = Modifier
                                    .width(148.dp)
                                    .clickable { onPlay(track, carousel) },
                            ) {
                                PulseArtwork(
                                    url = track.artworkUrl,
                                    contentDescription = track.title,
                                    modifier = Modifier.size(148.dp).clip(RoundedCornerShape(4.dp)),
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = track.title,
                                    color = if (currentTrackId == track.id) PulseGreen else Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${track.artist} · ${track.source.label}",
                                    color = PulseSubtext,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // Jump back in list with one-tap offline download icons.
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Jump back in",
                            color = Color.White,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Tap ↓ for offline",
                            color = PulseGreen,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                items(tracks, key = { "home_${it.id}" }) { track ->
                    PulseTrackRow(
                        track = track,
                        isCurrent = currentTrackId == track.id,
                        offlineMode = offlineMode,
                        onPlay = { onPlay(track, tracks) },
                        onLike = { onLike(track) },
                        onDownload = { onDownload(track) },
                    )
                }
            }
        }
    }
}
