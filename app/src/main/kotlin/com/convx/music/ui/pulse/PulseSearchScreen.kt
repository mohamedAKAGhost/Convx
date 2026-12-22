/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.pulse

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class PulseGenreTile(val title: String, val query: String, val color: Color)

private val PULSE_GENRES = listOf(
    PulseGenreTile("Arabic", "arabic", Color(0xFFE13300)),
    PulseGenreTile("Hip-Hop", "hip hop", Color(0xFFBC5900)),
    PulseGenreTile("Electronic", "electronic", Color(0xFF006450)),
    PulseGenreTile("Chill / Lo-Fi", "lofi", Color(0xFF477D95)),
    PulseGenreTile("Indie", "indie", Color(0xFFE91429)),
    PulseGenreTile("Workout", "workout", Color(0xFF777777)),
    PulseGenreTile("Pop", "pop", Color(0xFF148A08)),
    PulseGenreTile("Focus", "ambient", Color(0xFF503750)),
)

@Composable
fun PulseSearchScreen(
    query: String,
    results: List<PulseTrack>,
    isLoading: Boolean,
    currentTrackId: String?,
    offlineMode: Boolean,
    onQueryChange: (String) -> Unit,
    onPlay: (PulseTrack, List<PulseTrack>) -> Unit,
    onLike: (PulseTrack) -> Unit,
    onDownload: (PulseTrack) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(PulseBlack),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 150.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Search", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White)
                    .padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = "What do you want to listen to?",
                            color = Color(0xFF535353),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = Color.Black,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        cursorBrush = SolidColor(Color.Black),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear",
                            tint = Color.Black,
                        )
                    }
                }
            }
        }

        if (query.isBlank()) {
            item {
                Text(
                    "Browse all",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            items(PULSE_GENRES.chunked(2)) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    pair.forEach { cat ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(92.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(cat.color)
                                .clickable { onQueryChange(cat.query) }
                                .padding(12.dp),
                        ) {
                            Text(cat.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .align(Alignment.BottomEnd)
                                    .offset(x = 16.dp, y = 12.dp)
                                    .rotate(24f)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.Black.copy(alpha = 0.28f)),
                            )
                        }
                    }
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Results (${results.size})",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (isLoading) {
                        CircularProgressIndicator(color = PulseGreen, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    }
                }
            }
            items(results, key = { "search_${it.id}" }) { track ->
                PulseTrackRow(
                    track = track,
                    isCurrent = currentTrackId == track.id,
                    offlineMode = offlineMode,
                    onPlay = { onPlay(track, results) },
                    onLike = { onLike(track) },
                    onDownload = { onDownload(track) },
                )
            }
        }
    }
}
