/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.pulse

import com.convx.music.db.entities.Song
import com.convx.music.models.MediaMetadata
import com.convx.music.models.toMediaMetadata
import com.music.innertube.models.SongItem

enum class PulseSource(val label: String) {
    ONLINE("Online"),
    LOCAL("Device"),
}

/** UI-facing track backed by the app's own [MediaMetadata], so playback/downloads reuse the existing engine. */
data class PulseTrack(
    val metadata: MediaMetadata,
    val source: PulseSource,
    val isLiked: Boolean = false,
    val isDownloaded: Boolean = false,
    val isDownloading: Boolean = false,
) {
    val id: String get() = metadata.id
    val title: String get() = metadata.title
    val artist: String get() = metadata.artists.joinToString(", ") { it.name }
    val album: String get() = metadata.album?.title.orEmpty()
    val artworkUrl: String? get() = metadata.thumbnailUrl
    val durationSec: Int get() = metadata.duration
    val availableOffline: Boolean get() = source == PulseSource.LOCAL || isDownloaded
}

fun Song.toPulseTrack(): PulseTrack = PulseTrack(
    metadata = toMediaMetadata(),
    source = if (song.isLocal) PulseSource.LOCAL else PulseSource.ONLINE,
    isLiked = song.liked,
)

fun SongItem.toPulseTrack(): PulseTrack = PulseTrack(
    metadata = toMediaMetadata(),
    source = PulseSource.ONLINE,
)

/** A single lyric line; [timeMs] is non-null when parsed from synced LRC timestamps. */
data class PulseLyricLine(
    val timeMs: Long?,
    val text: String,
)
