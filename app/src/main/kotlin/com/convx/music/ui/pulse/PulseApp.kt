/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.pulse

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.exoplayer.offline.Download
import com.convx.music.playback.PlayerConnection
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun PulseApp(
    playerConnection: PlayerConnection?,
    onOpenSettings: () -> Unit,
    viewModel: PulseViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val tab by viewModel.tab.collectAsStateWithLifecycle()
    val library by viewModel.library.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val searchLoading by viewModel.searchLoading.collectAsStateWithLifecycle()
    val offlineMode by viewModel.offlineMode.collectAsStateWithLifecycle()
    val scanning by viewModel.scanning.collectAsStateWithLifecycle()
    val waveformMode by viewModel.waveformMode.collectAsStateWithLifecycle()
    val lyricsZoom by viewModel.lyricsZoom.collectAsStateWithLifecycle()
    val selectedLocalFolder by viewModel.selectedLocalFolder.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()

    var playerExpanded by remember { mutableStateOf(false) }
    var libraryFilter by remember { mutableStateOf("All") }
    var pendingPickFolder by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        uri?.let { viewModel.selectLocalFolder(it) }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            if (pendingPickFolder) {
                pendingPickFolder = false
                folderPickerLauncher.launch(null)
            } else {
                viewModel.scanLocalAudio()
            }
        } else {
            pendingPickFolder = false
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* optional notification permission */ }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val requestLocalScan: () -> Unit = {
        pendingPickFolder = false
        if (ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED) {
            viewModel.scanLocalAudio()
        } else {
            audioPermissionLauncher.launch(audioPermission)
        }
    }

    val requestPickFolder: () -> Unit = {
        if (ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED) {
            folderPickerLauncher.launch(null)
        } else {
            pendingPickFolder = true
            audioPermissionLauncher.launch(audioPermission)
        }
    }

    LaunchedEffect(status) {
        status?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatus()
        }
    }

    // Back collapses the full player first, then returns to Home tab.
    BackHandler(enabled = playerExpanded || tab != PulseTab.HOME) {
        if (playerExpanded) {
            playerExpanded = false
        } else {
            viewModel.setTab(PulseTab.HOME)
        }
    }

    // Collect live playback state from the existing PlayerConnection.
    val currentMetadata by (playerConnection?.mediaMetadata ?: remember { kotlinx.coroutines.flow.MutableStateFlow(null) })
        .collectAsStateWithLifecycle()
    val isPlaying by (playerConnection?.isPlaying ?: remember { kotlinx.coroutines.flow.MutableStateFlow(false) })
        .collectAsStateWithLifecycle()
    val playbackState by (playerConnection?.playbackState ?: remember { kotlinx.coroutines.flow.MutableStateFlow(Player.STATE_IDLE) })
        .collectAsStateWithLifecycle()
    val shuffleEnabled by (playerConnection?.shuffleModeEnabled ?: remember { kotlinx.coroutines.flow.MutableStateFlow(false) })
        .collectAsStateWithLifecycle()
    val repeatMode by (playerConnection?.repeatMode ?: remember { kotlinx.coroutines.flow.MutableStateFlow(Player.REPEAT_MODE_OFF) })
        .collectAsStateWithLifecycle()

    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(1L) }

    LaunchedEffect(playerConnection) {
        while (isActive) {
            val player = try { playerConnection?.player } catch (_: Exception) { null }
            if (player != null) {
                positionMs = player.currentPosition.coerceAtLeast(0L)
                durationMs = player.duration.coerceAtLeast(1L)
            }
            delay(500L)
        }
    }

    val currentTrack: PulseTrack? = remember(currentMetadata, library.liked, downloads) {
        currentMetadata?.let { meta ->
            val likedIds = library.liked.mapTo(HashSet()) { it.id }
            val dlState = downloads[meta.id]?.state
            PulseTrack(
                metadata = meta,
                source = if (meta.isLocalFile) PulseSource.LOCAL else PulseSource.ONLINE,
                isLiked = meta.id in likedIds || meta.liked,
                isDownloaded = dlState == Download.STATE_COMPLETED,
                isDownloading = dlState == Download.STATE_DOWNLOADING || dlState == Download.STATE_QUEUED,
            )
        }
    }

    val lyricsLines by remember(currentTrack?.id) { viewModel.lyricsLines(currentTrack?.id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val isBuffering = playbackState == Player.STATE_BUFFERING

    PulseTheme {
        Box(modifier = Modifier.fillMaxSize().background(PulseBlack)) {
            Scaffold(
                containerColor = PulseBlack,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    Column(modifier = Modifier.background(PulseBlack)) {
                        currentTrack?.let { current ->
                            PulseMiniPlayer(
                                track = current,
                                isPlaying = isPlaying,
                                isBuffering = isBuffering,
                                progress = positionMs.toFloat() / durationMs.coerceAtLeast(1L).toFloat(),
                                onExpand = { playerExpanded = true },
                                onTogglePlay = { playerConnection?.togglePlayPause() },
                                onToggleLike = { viewModel.toggleLike(current) },
                            )
                        }
                        NavigationBar(containerColor = PulseBlack) {
                            NavigationBarItem(
                                selected = tab == PulseTab.HOME,
                                onClick = { viewModel.setTab(PulseTab.HOME) },
                                icon = { Icon(Icons.Filled.Home, contentDescription = "Home") },
                                label = { Text("Home") },
                                colors = pulseNavColors(),
                            )
                            NavigationBarItem(
                                selected = tab == PulseTab.SEARCH,
                                onClick = { viewModel.setTab(PulseTab.SEARCH) },
                                icon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                                label = { Text("Search") },
                                colors = pulseNavColors(),
                            )
                            NavigationBarItem(
                                selected = tab == PulseTab.LIBRARY,
                                onClick = { viewModel.setTab(PulseTab.LIBRARY) },
                                icon = { Icon(Icons.Filled.LibraryMusic, contentDescription = "Library") },
                                label = { Text("Library") },
                                colors = pulseNavColors(),
                            )
                            NavigationBarItem(
                                selected = tab == PulseTab.DOWNLOADS,
                                onClick = { viewModel.setTab(PulseTab.DOWNLOADS) },
                                icon = { Icon(Icons.Filled.Download, contentDescription = "Offline") },
                                label = { Text("Offline") },
                                colors = pulseNavColors(),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    if (offlineMode) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(PulseOfflineBlue)
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "Offline Mode — Playing downloaded & local tracks",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }

                    when (tab) {
                        PulseTab.HOME -> PulseHomeScreen(
                            library = library,
                            currentTrackId = currentTrack?.id,
                            offlineMode = offlineMode,
                            onPlay = { track, queue -> viewModel.play(playerConnection, track, queue, "Pulse") },
                            onLike = viewModel::toggleLike,
                            onDownload = viewModel::toggleDownload,
                            onOpenLiked = {
                                libraryFilter = "Liked Songs"
                                viewModel.setTab(PulseTab.LIBRARY)
                            },
                            onOpenSearch = { viewModel.setTab(PulseTab.SEARCH) },
                            onOpenSettings = onOpenSettings,
                        )
                        PulseTab.SEARCH -> PulseSearchScreen(
                            query = query,
                            results = searchResults,
                            isLoading = searchLoading,
                            currentTrackId = currentTrack?.id,
                            offlineMode = offlineMode,
                            onQueryChange = viewModel::onQueryChange,
                            onPlay = { track, queue -> viewModel.play(playerConnection, track, queue, "Search") },
                            onLike = viewModel::toggleLike,
                            onDownload = viewModel::toggleDownload,
                        )
                        PulseTab.LIBRARY -> PulseLibraryScreen(
                            library = library,
                            initialFilter = libraryFilter,
                            currentTrackId = currentTrack?.id,
                            offlineMode = offlineMode,
                            isScanning = scanning,
                            selectedLocalFolder = selectedLocalFolder,
                            onRequestScan = requestLocalScan,
                            onPickFolder = requestPickFolder,
                            onClearFolderFilter = viewModel::clearLocalFolderFilter,
                            onToggleOffline = viewModel::toggleOfflineMode,
                            onOpenSettings = onOpenSettings,
                            onPlay = { track, queue -> viewModel.play(playerConnection, track, queue, "Your Library") },
                            onLike = viewModel::toggleLike,
                            onDownload = viewModel::toggleDownload,
                        )
                        PulseTab.DOWNLOADS -> PulseDownloadsScreen(
                            library = library,
                            currentTrackId = currentTrack?.id,
                            offlineMode = offlineMode,
                            isScanning = scanning,
                            selectedLocalFolder = selectedLocalFolder,
                            onToggleOffline = viewModel::toggleOfflineMode,
                            onClearCache = viewModel::clearDownloads,
                            onRequestScan = requestLocalScan,
                            onPickFolder = requestPickFolder,
                            onClearFolderFilter = viewModel::clearLocalFolderFilter,
                            onPlay = { track, queue -> viewModel.play(playerConnection, track, queue, "Offline") },
                            onLike = viewModel::toggleLike,
                            onDownload = viewModel::toggleDownload,
                        )
                    }
                }
            }

            if (playerExpanded && currentTrack != null) {
                PulseNowPlayingSheet(
                    track = currentTrack,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    shuffleEnabled = shuffleEnabled,
                    repeatEnabled = repeatMode != Player.REPEAT_MODE_OFF,
                    waveformMode = waveformMode,
                    lyricsLines = lyricsLines,
                    lyricsZoom = lyricsZoom,
                    onLyricsZoomChange = viewModel::setLyricsZoom,
                    onCollapse = { playerExpanded = false },
                    onTogglePlay = { playerConnection?.togglePlayPause() },
                    onNext = { playerConnection?.seekToNext() },
                    onPrev = { playerConnection?.seekToPrevious() },
                    onSeek = { playerConnection?.seekTo(it) },
                    onToggleShuffle = {
                        playerConnection?.player?.let { p -> p.shuffleModeEnabled = !p.shuffleModeEnabled }
                    },
                    onToggleRepeat = {
                        playerConnection?.player?.let { p ->
                            p.repeatMode = if (p.repeatMode == Player.REPEAT_MODE_OFF) {
                                Player.REPEAT_MODE_ONE
                            } else {
                                Player.REPEAT_MODE_OFF
                            }
                        }
                    },
                    onToggleWaveform = viewModel::toggleWaveformMode,
                    onToggleLike = { viewModel.toggleLike(currentTrack) },
                    onToggleDownload = { viewModel.toggleDownload(currentTrack) },
                )
            }
        }
    }
}

@Composable
private fun pulseNavColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = PulseGreen,
    selectedTextColor = Color.White,
    unselectedIconColor = PulseSubtext,
    unselectedTextColor = PulseSubtext,
    indicatorColor = Color.Transparent,
)
