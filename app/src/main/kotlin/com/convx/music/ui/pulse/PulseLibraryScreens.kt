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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

@Composable
fun PulseLibraryScreen(
    library: PulseLibrary,
    initialFilter: String,
    currentTrackId: String?,
    offlineMode: Boolean,
    isScanning: Boolean,
    selectedLocalFolder: String?,
    onRequestScan: () -> Unit,
    onPickFolder: () -> Unit,
    onClearFolderFilter: () -> Unit,
    onToggleOffline: () -> Unit,
    onOpenSettings: () -> Unit,
    onPlay: (PulseTrack, List<PulseTrack>) -> Unit,
    onLike: (PulseTrack) -> Unit,
    onDownload: (PulseTrack) -> Unit,
) {
    var filter by remember(initialFilter) { mutableStateOf(initialFilter) }
    val filters = listOf("All", "Liked Songs", "Downloaded", "Local")

    val offlineList = remember(library) { (library.downloaded + library.local).distinctBy { it.id } }
    val filtered = remember(library, filter) {
        when (filter) {
            "Liked Songs" -> library.liked
            "Downloaded" -> offlineList
            "Local" -> library.local
            else -> library.feed
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(PulseBlack),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 150.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                PulseAvatar(onClick = onOpenSettings)
                Spacer(Modifier.width(12.dp))
                Text(
                    "Your Library",
                    color = Color.White,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (isScanning) {
                    CircularProgressIndicator(color = PulseGreen, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                } else {
                    IconButton(onClick = onPickFolder) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = "Choose Local Folder", tint = Color.White)
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                filters.forEach { label ->
                    PulsePill(label = label, selected = filter == label) { filter = label }
                }
            }
        }

        if (selectedLocalFolder != null) {
            item {
                val folderName = selectedLocalFolder.substringAfterLast('/').ifBlank { selectedLocalFolder }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(PulseCard)
                        .clickable(onClick = onClearFolderFilter)
                        .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = PulseGreen, modifier = Modifier.size(16.dp))
                    Text("Folder: $folderName", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    Icon(Icons.Filled.Close, contentDescription = "Show all folders", tint = PulseSubtext, modifier = Modifier.size(16.dp))
                }
            }
        }

        // Pinned Liked Songs row.
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { filter = "Liked Songs" }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Brush.linearGradient(PulseLikedGradient)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Liked Songs", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text("Playlist · ${library.liked.size} songs", color = PulseSubtext, fontSize = 12.5.sp)
                }
                TextButton(onClick = onToggleOffline) {
                    Text(
                        if (offlineMode) "Offline ON" else "Go Offline",
                        color = if (offlineMode) PulseOfflineBlue else PulseGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Pinned Downloaded & Local row.
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { filter = "Downloaded" }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Brush.linearGradient(PulseOfflineGradient)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.DownloadDone, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Downloaded & Local", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text("Offline Ready · ${offlineList.size} songs", color = PulseSubtext, fontSize = 12.5.sp)
                }
            }
        }

        items(filtered, key = { "lib_${it.id}" }) { track ->
            PulseTrackRow(
                track = track,
                isCurrent = currentTrackId == track.id,
                offlineMode = offlineMode,
                onPlay = { onPlay(track, filtered) },
                onLike = { onLike(track) },
                onDownload = { onDownload(track) },
            )
        }
    }
}

@Composable
fun PulseDownloadsScreen(
    library: PulseLibrary,
    currentTrackId: String?,
    offlineMode: Boolean,
    isScanning: Boolean,
    selectedLocalFolder: String?,
    onToggleOffline: () -> Unit,
    onClearCache: () -> Unit,
    onRequestScan: () -> Unit,
    onPickFolder: () -> Unit,
    onClearFolderFilter: () -> Unit,
    onPlay: (PulseTrack, List<PulseTrack>) -> Unit,
    onLike: (PulseTrack) -> Unit,
    onDownload: (PulseTrack) -> Unit,
) {
    val offlineTracks = remember(library) { (library.downloaded + library.local).distinctBy { it.id } }
    val sizeMb = library.downloadBytes / (1024.0 * 1024.0)

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(PulseBlack),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 150.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Offline Mode & Storage", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(PulseSurface)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Offline Audio Cache", color = PulseSubtext, fontSize = 12.sp)
                Text(
                    text = String.format(Locale.US, "%.2f MB saved on device", sizeMb),
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onToggleOffline,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (offlineMode) PulseOfflineBlue else PulseGreen,
                            contentColor = if (offlineMode) Color.White else Color.Black,
                        ),
                    ) {
                        Text(if (offlineMode) "Exit Offline Mode" else "Enable Offline Mode", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = onClearCache, shape = CircleShape) {
                        Text("Clear Cache", color = Color.White)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onPickFolder, enabled = !isScanning) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = PulseGreen, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Choose Local Folder", color = PulseGreen, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = onRequestScan, enabled = !isScanning) {
                        Text(
                            if (isScanning) "Scanning…" else "Scan All",
                            color = PulseSubtext,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                if (selectedLocalFolder != null) {
                    val folderName = selectedLocalFolder.substringAfterLast('/').ifBlank { selectedLocalFolder }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(PulseCard)
                            .clickable(onClick = onClearFolderFilter)
                            .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Only: $folderName", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Icon(Icons.Filled.Close, contentDescription = "Show all folders", tint = PulseSubtext, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }

        items(offlineTracks, key = { "dl_${it.id}" }) { track ->
            PulseTrackRow(
                track = track,
                isCurrent = currentTrackId == track.id,
                offlineMode = offlineMode,
                onPlay = { onPlay(track, offlineTracks) },
                onLike = { onLike(track) },
                onDownload = { onDownload(track) },
            )
        }
    }
}
