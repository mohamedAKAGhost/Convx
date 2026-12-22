/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.pulse

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.annotation.OptIn
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import com.convx.music.constants.LocalExcludedFoldersKey
import com.convx.music.constants.LocalOnlyModeKey
import com.convx.music.db.MusicDatabase
import com.convx.music.db.entities.LyricsEntity
import com.convx.music.extensions.toMediaItem
import com.convx.music.playback.DownloadTarget
import com.convx.music.playback.DownloadUtil
import com.convx.music.playback.PlayerConnection
import com.convx.music.playback.cancelDownloads
import com.convx.music.playback.downloadSongs
import com.convx.music.playback.queues.ListQueue
import com.convx.music.playback.queues.YouTubeQueue
import com.convx.music.playback.removeDownloads
import com.convx.music.utils.LocalAudioScanner
import com.convx.music.utils.LocalFolderIndex
import com.convx.music.utils.SyncUtils
import com.convx.music.utils.dataStore
import com.convx.music.utils.encodeExcludedFolders
import com.music.innertube.SearchFilter
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

enum class PulseTab { HOME, SEARCH, LIBRARY, DOWNLOADS }

/** Library content, already merged with like + download state. */
data class PulseLibrary(
    val liked: List<PulseTrack> = emptyList(),
    val downloaded: List<PulseTrack> = emptyList(),
    val local: List<PulseTrack> = emptyList(),
    val quickPicks: List<PulseTrack> = emptyList(),
    val recent: List<PulseTrack> = emptyList(),
    val downloadBytes: Long = 0L,
) {
    /** Everything the home feed can show, newest/most relevant first, de-duplicated. */
    val feed: List<PulseTrack>
        get() = (recent + quickPicks + liked + downloaded + local).distinctBy { it.id }
}

@OptIn(UnstableApi::class)
@HiltViewModel
class PulseViewModel
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val database: MusicDatabase,
    private val downloadUtil: DownloadUtil,
    private val syncUtils: SyncUtils,
) : ViewModel() {

    private val _tab = MutableStateFlow(PulseTab.HOME)
    val tab: StateFlow<PulseTab> = _tab.asStateFlow()

    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val _waveformMode = MutableStateFlow(false)
    val waveformMode: StateFlow<Boolean> = _waveformMode.asStateFlow()

    private val _lyricsZoom = MutableStateFlow(1f)
    val lyricsZoom: StateFlow<Float> = _lyricsZoom.asStateFlow()

    private val _selectedLocalFolder = MutableStateFlow<String?>(null)
    val selectedLocalFolder: StateFlow<String?> = _selectedLocalFolder.asStateFlow()

    val offlineMode: StateFlow<Boolean> = context.dataStore.data
        .map { it[LocalOnlyModeKey] ?: false }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val downloads: StateFlow<Map<String, Download>> = downloadUtil.downloads

    private fun Flow<List<com.convx.music.db.entities.Song>>.tracks() = map { list -> list.map { it.toPulseTrack() } }

    val library: StateFlow<PulseLibrary> = combine(
        combine(
            database.likedSongsByCreateDateAsc().tracks(),
            database.downloadedSongsByCreateDateAsc().tracks(),
            database.localSongsByCreateDateAsc().tracks(),
        ) { liked, downloaded, local -> Triple(liked.reversed(), downloaded.reversed(), local.reversed()) },
        database.quickPicks().tracks(),
        database.events().map { events -> events.map { it.song.toPulseTrack() }.distinctBy { it.id }.take(40) },
        downloads,
    ) { (liked, downloaded, local), quickPicks, recent, dl ->
        val likedIds = liked.mapTo(HashSet()) { it.id }
        fun PulseTrack.decorate() = decorate(likedIds, dl)
        PulseLibrary(
            liked = liked.map { it.decorate() },
            downloaded = downloaded.map { it.decorate() },
            local = local.map { it.decorate() },
            quickPicks = quickPicks.map { it.decorate() },
            recent = recent.map { it.decorate() },
            downloadBytes = dl.values.filter { it.state == Download.STATE_COMPLETED }.sumOf { it.bytesDownloaded },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PulseLibrary())

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _searchLoading = MutableStateFlow(false)
    val searchLoading: StateFlow<Boolean> = _searchLoading.asStateFlow()

    @kotlin.OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    val searchResults: StateFlow<List<PulseTrack>> = combine(_query.debounce(350), offlineMode) { q, offline -> q.trim() to offline }
        .distinctUntilChanged()
        .flatMapLatest { (q, offline) ->
            if (q.isEmpty()) {
                flowOf(emptyList())
            } else {
                val local = database.searchSongs(q, 20, offline).tracks()
                val remote: Flow<List<PulseTrack>> = if (offline || q.length < 2) {
                    flowOf(emptyList())
                } else {
                    flow {
                        emit(emptyList())
                        _searchLoading.value = true
                        val items = withContext(Dispatchers.IO) {
                            YouTube.search(q, SearchFilter.FILTER_SONG).getOrNull()
                                ?.items?.filterIsInstance<SongItem>().orEmpty()
                        }
                        _searchLoading.value = false
                        emit(items.map { it.toPulseTrack() })
                    }
                }
                combine(local, remote, library, downloads) { l, r, lib, dl ->
                    val likedIds = lib.liked.mapTo(HashSet()) { it.id }
                    (l + r).distinctBy { it.id }.map { it.decorate(likedIds, dl) }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun PulseTrack.decorate(likedIds: Set<String>, dl: Map<String, Download>): PulseTrack {
        val state = dl[id]?.state
        return copy(
            isLiked = id in likedIds,
            isDownloaded = state == Download.STATE_COMPLETED,
            isDownloading = state == Download.STATE_DOWNLOADING || state == Download.STATE_QUEUED,
        )
    }

    fun lyricsLines(id: String?): Flow<List<PulseLyricLine>> = database.lyrics(id).map { entity ->
        val raw = entity?.lyrics
            ?.takeUnless { it == LyricsEntity.LYRICS_NOT_FOUND || it.isBlank() }
            ?: return@map emptyList()
        parseLrcLines(raw)
    }

    fun setLyricsZoom(zoom: Float) {
        _lyricsZoom.value = zoom.coerceIn(0.75f, 1.85f)
    }

    private fun parseLrcLines(raw: String): List<PulseLyricLine> {
        val tagRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
        val synced = mutableListOf<PulseLyricLine>()
        val plain = mutableListOf<PulseLyricLine>()
        raw.lineSequence().forEach { line ->
            val matches = tagRegex.findAll(line).toList()
            val text = line.replace(tagRegex, "").trim()
            if (text.isEmpty()) return@forEach
            if (matches.isNotEmpty()) {
                matches.forEach { m ->
                    val min = m.groupValues[1].toLongOrNull() ?: 0L
                    val sec = m.groupValues[2].toLongOrNull() ?: 0L
                    val fracStr = m.groupValues[3]
                    val ms = when (fracStr.length) {
                        1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                        2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                        3 -> fracStr.toLongOrNull() ?: 0L
                        else -> 0L
                    }
                    synced.add(PulseLyricLine(timeMs = (min * 60_000L) + (sec * 1_000L) + ms, text = text))
                }
            } else {
                plain.add(PulseLyricLine(timeMs = null, text = text))
            }
        }
        return if (synced.isNotEmpty()) synced.sortedBy { it.timeMs } else plain
    }

    fun setTab(tab: PulseTab) { _tab.value = tab }

    fun onQueryChange(value: String) { _query.value = value }

    fun toggleWaveformMode() { _waveformMode.value = !_waveformMode.value }

    fun clearStatus() { _status.value = null }

    fun toggleOfflineMode() {
        viewModelScope.launch {
            val next = !offlineMode.value
            context.dataStore.edit { it[LocalOnlyModeKey] = next }
            _status.value = if (next) "Offline Mode enabled" else "Online streaming restored"
        }
    }

    /**
     * Plays [track] using the existing playback engine. Lists start a fixed queue; a single online
     * result starts a radio so playback continues like the rest of the app.
     */
    fun play(connection: PlayerConnection?, track: PulseTrack, queue: List<PulseTrack>, title: String? = null) {
        val player = connection ?: run { _status.value = "Player is still starting…"; return }
        val offline = offlineMode.value
        if (offline && !track.availableOffline) {
            _status.value = "Offline Mode: download this track first"
            return
        }
        val playable = (if (offline) queue.filter { it.availableOffline } else queue).ifEmpty { listOf(track) }
        if (playable.size <= 1 && track.source == PulseSource.ONLINE && !offline) {
            player.playQueue(YouTubeQueue.radio(track.metadata))
            return
        }
        val start = playable.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        player.playQueue(ListQueue(title = title, items = playable.map { it.metadata.toMediaItem() }, startIndex = start))
    }

    fun toggleLike(track: PulseTrack) {
        viewModelScope.launch(Dispatchers.IO) {
            database.transaction {
                if (getSongByIdBlocking(track.id) == null) insert(track.metadata)
                val song = getSongByIdBlocking(track.id)?.song?.toggleLike() ?: return@transaction
                update(song)
                syncUtils.likeSong(song)
            }
        }
    }

    fun toggleDownload(track: PulseTrack) {
        if (track.source == PulseSource.LOCAL) {
            _status.value = "Already saved on your device"
            return
        }
        val dl = downloads.value
        when {
            track.isDownloading -> {
                cancelDownloads(context, listOf(track.id), dl)
                _status.value = "Download cancelled"
            }
            track.isDownloaded -> {
                removeDownloads(context, listOf(track.id))
                _status.value = "Removed from offline storage"
            }
            offlineMode.value -> _status.value = "Go online to download tracks"
            else -> viewModelScope.launch(Dispatchers.IO) {
                database.transaction {
                    if (getSongByIdBlocking(track.id) == null) insert(track.metadata)
                }
                downloadSongs(
                    context,
                    listOf(DownloadTarget(track.id, track.title, track.artist, track.durationSec)),
                    dl,
                )
                _status.value = "Downloading ${track.title}…"
            }
        }
    }

    fun clearDownloads() {
        val ids = downloads.value.filterValues { it.state == Download.STATE_COMPLETED }.keys.toList()
        removeDownloads(context, ids)
        _status.value = "Removed ${ids.size} offline track(s)"
    }

    fun scanLocalAudio() {
        if (_scanning.value) return
        viewModelScope.launch(Dispatchers.IO) {
            _scanning.value = true
            _status.value = try {
                val result = LocalAudioScanner.scanAndInsert(context, database)
                "Found ${result.totalFound} local audio file(s), ${result.newSongs} new"
            } catch (e: Exception) {
                "Couldn't scan device audio"
            } finally {
                _scanning.value = false
            }
        }
    }

    /** Restricts local playback to the picked folder (and subfolders) and rescans immediately. */
    fun selectLocalFolder(uri: Uri) {
        val keep = treeUriToScannerPath(uri)
        if (keep == null) {
            _status.value = "Couldn't read the selected folder"
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _scanning.value = true
            _status.value = try {
                val allFolders = LocalFolderIndex.load(context)
                val excluded = allFolders
                    .map { it.path }
                    .filterNot { it == keep || it.startsWith("$keep/") }
                    .toSet()
                context.dataStore.edit { it[LocalExcludedFoldersKey] = encodeExcludedFolders(excluded) }
                _selectedLocalFolder.value = keep
                val result = LocalAudioScanner.scanAndInsert(context, database)
                "Playing from ${keep.substringAfterLast('/')} (${result.newSongs} new, ${result.totalFound} total)"
            } catch (e: Exception) {
                "Couldn't scan the selected folder"
            } finally {
                _scanning.value = false
            }
        }
    }

    /** Clears the single-folder filter so all device audio folders are included again. */
    fun clearLocalFolderFilter() {
        viewModelScope.launch(Dispatchers.IO) {
            _scanning.value = true
            _status.value = try {
                context.dataStore.edit { it[LocalExcludedFoldersKey] = "" }
                _selectedLocalFolder.value = null
                val result = LocalAudioScanner.scanAndInsert(context, database)
                "Showing all folders (${result.newSongs} new, ${result.totalFound} total)"
            } catch (e: Exception) {
                "Couldn't rescan device audio"
            } finally {
                _scanning.value = false
            }
        }
    }

    private fun treeUriToScannerPath(uri: Uri): String? = runCatching {
        val docId = DocumentsContract.getTreeDocumentId(uri) ?: return null
        val volume = docId.substringBefore(':')
        val relative = docId.substringAfter(':', "").trim('/')
        if (relative.isEmpty()) return null
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> relative
            volume == "primary" -> "/storage/emulated/0/$relative"
            else -> "/storage/$volume/$relative"
        }
    }.getOrNull()
}
