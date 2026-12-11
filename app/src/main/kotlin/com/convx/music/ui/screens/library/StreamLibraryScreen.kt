/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.exoplayer.offline.Download
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.convx.music.LocalDatabase
import com.convx.music.LocalDownloadUtil
import com.convx.music.LocalOpenProfileDrawer
import com.convx.music.LocalPlayerAwareWindowInsets
import com.convx.music.LocalPlayerConnection
import com.convx.music.R
import com.convx.music.constants.AccountNameKey
import com.convx.music.constants.SpotifySessionKey
import com.convx.music.db.entities.Album
import com.convx.music.db.entities.Artist
import com.convx.music.db.entities.Playlist
import com.convx.music.db.entities.Song
import com.convx.music.extensions.toMediaItem
import com.convx.music.playback.queues.ListQueue
import com.convx.music.ui.component.AccountAvatar
import com.convx.music.ui.component.CreatePlaylistDialog
import com.convx.music.ui.ios.compat.Icon
import com.convx.music.ui.ios.compat.IconButton
import com.convx.music.ui.ios.compat.Text
import com.convx.music.ui.ios.foundation.IosTheme
import com.convx.music.ui.player.StreamPlayerModel
import com.convx.music.ui.screens.Screens
import com.convx.music.ui.utils.albumRoute
import com.convx.music.ui.utils.artistRoute
import com.convx.music.ui.utils.localPlaylistRoute
import com.convx.music.utils.rememberPreference
import com.convx.music.viewmodels.AccountImageState
import com.convx.music.viewmodels.SpotifySession
import kotlinx.serialization.json.Json

private enum class StreamLibraryChip {
    PLAYLISTS,
    ALBUMS,
    ARTISTS,
    DOWNLOADED,
    SONGS,
}

private enum class StreamLibrarySort {
    RECENTS,
    ALPHABETICAL,
}

private sealed interface StreamLibraryEntry {
    val stableKey: String
    val title: String
    val subtitle: String
    val imageUrl: String?
    val isCircular: Boolean

    data class PlaylistEntry(val playlist: Playlist) : StreamLibraryEntry {
        override val stableKey: String get() = "pl_${playlist.id}"
        override val title: String get() = playlist.playlist.name
        override val subtitle: String get() = "Playlist • ${playlist.songCount} songs"
        override val imageUrl: String? get() = playlist.playlist.thumbnailUrl ?: playlist.thumbnails.firstOrNull()
        override val isCircular: Boolean get() = false
    }

    data class AlbumEntry(val album: Album) : StreamLibraryEntry {
        override val stableKey: String get() = "al_${album.id}"
        override val title: String get() = album.album.title
        override val subtitle: String
            get() = buildString {
                append("Album")
                val artistNames = album.artists.joinToString(", ") { it.name }
                if (artistNames.isNotBlank()) {
                    append(" • ")
                    append(artistNames)
                }
            }
        override val imageUrl: String? get() = album.album.thumbnailUrl
        override val isCircular: Boolean get() = false
    }

    data class ArtistEntry(val artist: Artist) : StreamLibraryEntry {
        override val stableKey: String get() = "ar_${artist.id}"
        override val title: String get() = artist.artist.name
        override val subtitle: String get() = "Artist"
        override val imageUrl: String? get() = artist.artist.thumbnailUrl
        override val isCircular: Boolean get() = true
    }

    data class SongEntry(val song: Song) : StreamLibraryEntry {
        override val stableKey: String get() = "so_${song.id}"
        override val title: String get() = song.song.title
        override val subtitle: String
            get() = buildString {
                append("Song")
                val artistNames = song.artists.joinToString(", ") { it.name }
                if (artistNames.isNotBlank()) {
                    append(" • ")
                    append(artistNames)
                }
            }
        override val imageUrl: String? get() = song.song.thumbnailUrl
        override val isCircular: Boolean get() = false
    }
}

private val AccentGreen = Color(StreamPlayerModel.ACCENT_MINT_ARGB)
private val ChipInactiveBg = Color(0xFF282828)
private val MutedText = Color(0xFFB3B3B3)
private val ArtFallbackBg = Color(0xFF282828)

@Composable
fun StreamLibraryScreen(
    navController: NavController,
) {
    val database = LocalDatabase.current.get()
    val downloadUtil = LocalDownloadUtil.current.get()
    val playerConnection = LocalPlayerConnection.current
    val openProfileDrawer = LocalOpenProfileDrawer.current
    val colors = IosTheme.colors

    val rawAccountUrl by AccountImageState.url.collectAsStateWithLifecycle()
    val (rawAccountName) = rememberPreference(AccountNameKey, "")
    val (spotifySessionJson) = rememberPreference(SpotifySessionKey, "")
    val spotifySession = remember(spotifySessionJson) {
        if (spotifySessionJson.isBlank()) null
        else runCatching {
            Json { ignoreUnknownKeys = true }.decodeFromString<SpotifySession>(spotifySessionJson)
        }.getOrNull()
    }
    val accountUrl = spotifySession?.accountAvatarUrl?.takeIf { it.isNotBlank() } ?: rawAccountUrl
    val accountName = spotifySession?.accountName?.takeIf { it.isNotBlank() } ?: rawAccountName

    val likedCount by remember(database) { database.likedSongsCount() }
        .collectAsStateWithLifecycle(initialValue = 0)
    val playlists by remember(database) { database.playlistsByCreateDateAsc() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val albums by remember(database) { database.albumsByCreateDateAsc() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val artists by remember(database) { database.artistsBookmarkedByCreateDateAsc() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val allSongs by remember(database) { database.allSongs() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val downloads by downloadUtil.downloads.collectAsStateWithLifecycle()
    val downloadedCount = remember(downloads) {
        downloads.values.count { it.state == Download.STATE_COMPLETED }
    }

    var selectedChip by rememberSaveable { mutableStateOf<StreamLibraryChip?>(null) }
    var sortMode by rememberSaveable { mutableStateOf(StreamLibrarySort.RECENTS) }
    var isGridView by rememberSaveable { mutableStateOf(false) }
    var showCreatePlaylistDialog by rememberSaveable { mutableStateOf(false) }

    val entries = remember(selectedChip, sortMode, playlists, albums, artists, allSongs) {
        val raw: List<StreamLibraryEntry> = when (selectedChip) {
            StreamLibraryChip.PLAYLISTS -> playlists.map { StreamLibraryEntry.PlaylistEntry(it) }
            StreamLibraryChip.ALBUMS -> albums.map { StreamLibraryEntry.AlbumEntry(it) }
            StreamLibraryChip.ARTISTS -> artists.map { StreamLibraryEntry.ArtistEntry(it) }
            StreamLibraryChip.DOWNLOADED -> emptyList()
            StreamLibraryChip.SONGS -> allSongs.map { StreamLibraryEntry.SongEntry(it) }
            null -> {
                playlists.map { StreamLibraryEntry.PlaylistEntry(it) } +
                    albums.map { StreamLibraryEntry.AlbumEntry(it) } +
                    artists.map { StreamLibraryEntry.ArtistEntry(it) }
            }
        }
        when (sortMode) {
            StreamLibrarySort.RECENTS -> raw.reversed()
            StreamLibrarySort.ALPHABETICAL -> raw.sortedBy { it.title.lowercase() }
        }
    }

    val openEntry: (StreamLibraryEntry) -> Unit = { entry ->
        when (entry) {
            is StreamLibraryEntry.PlaylistEntry -> {
                navController.navigate(
                    localPlaylistRoute(entry.playlist.id, entry.imageUrl),
                )
            }
            is StreamLibraryEntry.AlbumEntry -> {
                navController.navigate(albumRoute(entry.album.id, entry.imageUrl))
            }
            is StreamLibraryEntry.ArtistEntry -> {
                navController.navigate(artistRoute(entry.artist.id, entry.imageUrl))
            }
            is StreamLibraryEntry.SongEntry -> {
                val startIndex = allSongs.indexOfFirst { it.id == entry.song.id }.coerceAtLeast(0)
                playerConnection?.playQueue(
                    ListQueue(
                        title = "Your Library",
                        items = allSongs.map { it.toMediaItem() },
                        startIndex = startIndex,
                    ),
                )
            }
        }
    }

    val pageInsets = LocalPlayerAwareWindowInsets.current.asPaddingValues()
    val layoutDirection = LocalLayoutDirection.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.systemBackground)
            .statusBarsPadding(),
    ) {
        // Header: Avatar + "Your Library" on left; Search & Create (+) on right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AccountAvatar(
                imageUrl = accountUrl,
                name = accountName,
                size = 34.dp,
                description = stringResource(R.string.drawer_open_profile),
                modifier = Modifier.clickable(role = Role.Button, onClick = openProfileDrawer),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.nav_your_library),
                color = colors.label,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { navController.navigate(Screens.Search.route) }) {
                Icon(
                    painter = painterResource(R.drawable.search),
                    contentDescription = stringResource(R.string.search),
                    tint = colors.label,
                    modifier = Modifier.size(24.dp),
                )
            }
            IconButton(onClick = { showCreatePlaylistDialog = true }) {
                Icon(
                    painter = painterResource(R.drawable.add),
                    contentDescription = stringResource(R.string.create_playlist),
                    tint = colors.label,
                    modifier = Modifier.size(26.dp),
                )
            }
        }

        // Filter pills row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val chips = listOf(
                StreamLibraryChip.PLAYLISTS to stringResource(R.string.filter_playlists),
                StreamLibraryChip.ALBUMS to stringResource(R.string.filter_albums),
                StreamLibraryChip.ARTISTS to stringResource(R.string.filter_artists),
                StreamLibraryChip.DOWNLOADED to stringResource(R.string.filter_downloaded),
                StreamLibraryChip.SONGS to stringResource(R.string.filter_songs),
            )
            chips.forEach { (chip, label) ->
                val isSelected = selectedChip == chip
                Box(
                    modifier = Modifier
                        .height(32.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) AccentGreen else ChipInactiveBg)
                        .clickable(role = Role.Tab) {
                            selectedChip = if (isSelected) null else chip
                        }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) Color.Black else Color.White,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }

        // Main library content
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(
                start = pageInsets.calculateStartPadding(layoutDirection) + 16.dp,
                end = pageInsets.calculateEndPadding(layoutDirection) + 16.dp,
                top = 6.dp,
                bottom = pageInsets.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Sort & View toggle row
            item(key = "library_sort_row", contentType = "sort_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                sortMode = when (sortMode) {
                                    StreamLibrarySort.RECENTS -> StreamLibrarySort.ALPHABETICAL
                                    StreamLibrarySort.ALPHABETICAL -> StreamLibrarySort.RECENTS
                                }
                            }
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (sortMode == StreamLibrarySort.RECENTS) "↕ Recents" else "↕ A–Z",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    IconButton(
                        onClick = { isGridView = !isGridView },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            painter = painterResource(if (isGridView) R.drawable.list else R.drawable.grid_view),
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // Pinned: Liked Songs
            if (selectedChip == null || selectedChip == StreamLibraryChip.PLAYLISTS) {
                item(key = "pinned_liked", contentType = "pinned_row") {
                    PinnedLibraryRow(
                        title = stringResource(R.string.liked_songs),
                        subtitle = "Playlist • " + pluralStringResource(R.plurals.n_song, likedCount, likedCount),
                        iconRes = R.drawable.favorite,
                        iconTint = Color.White,
                        artBrush = Brush.linearGradient(
                            colors = listOf(Color(0xFF450AF5), Color(0xFF8E8EE5), Color(0xFFC4EFD9)),
                        ),
                        onClick = { navController.navigate("auto_playlist/liked") },
                    )
                }
            }

            // Pinned: Downloaded
            if (selectedChip == null || selectedChip == StreamLibraryChip.PLAYLISTS || selectedChip == StreamLibraryChip.DOWNLOADED) {
                item(key = "pinned_downloaded", contentType = "pinned_row") {
                    PinnedLibraryRow(
                        title = stringResource(R.string.filter_downloaded),
                        subtitle = "Playlist • " + pluralStringResource(R.plurals.n_song, downloadedCount, downloadedCount),
                        iconRes = R.drawable.download,
                        iconTint = AccentGreen,
                        artBrush = Brush.linearGradient(
                            colors = listOf(Color(0xFF006450), Color(0xFF004C3D)),
                        ),
                        onClick = { navController.navigate("auto_playlist/downloaded") },
                    )
                }
            }

            // User library items (list or 2-column grid)
            if (isGridView) {
                items(
                    items = entries.chunked(2),
                    key = { pair -> "grid_${pair.first().stableKey}" },
                    contentType = { "grid_row" },
                ) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        pair.forEach { entry ->
                            StreamLibraryGridCard(
                                entry = entry,
                                onClick = { openEntry(entry) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(
                    items = entries,
                    key = { it.stableKey },
                    contentType = { "list_row" },
                ) { entry ->
                    StreamLibraryListRow(
                        entry = entry,
                        onClick = { openEntry(entry) },
                    )
                }
            }

            // Quick Spotify import helper when no playlists exist yet
            if (playlists.isEmpty() && selectedChip == null) {
                item(key = "spotify_import_prompt", contentType = "import_prompt") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF1F1F1F))
                            .clickable { navController.navigate("settings/spotify") }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(AccentGreen.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.spotify),
                                contentDescription = null,
                                tint = AccentGreen,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.drawer_spotify_import),
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.home_sign_in_card_body),
                                color = MutedText,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylistDialog = false },
        )
    }
}

@Composable
private fun PinnedLibraryRow(
    title: String,
    subtitle: String,
    iconRes: Int,
    iconTint: Color,
    artBrush: Brush,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(artBrush),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(26.dp),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_push_pin),
                    contentDescription = null,
                    tint = AccentGreen,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = subtitle,
                    color = MutedText,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StreamLibraryListRow(
    entry: StreamLibraryEntry,
    onClick: () -> Unit,
) {
    val artShape = if (entry.isCircular) CircleShape else RoundedCornerShape(4.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(artShape)
                .background(ArtFallbackBg),
            contentAlignment = Alignment.Center,
        ) {
            if (!entry.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = entry.imageUrl,
                    contentDescription = entry.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.music_note),
                    contentDescription = null,
                    tint = MutedText,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = entry.title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = entry.subtitle,
                color = MutedText,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StreamLibraryGridCard(
    entry: StreamLibraryEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val artShape = if (entry.isCircular) CircleShape else RoundedCornerShape(6.dp)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(artShape)
                .background(ArtFallbackBg),
            contentAlignment = Alignment.Center,
        ) {
            if (!entry.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = entry.imageUrl,
                    contentDescription = entry.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.music_note),
                    contentDescription = null,
                    tint = MutedText,
                    modifier = Modifier.size(36.dp),
                )
            }
        }
        Text(
            text = entry.title,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = entry.subtitle,
            color = MutedText,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
