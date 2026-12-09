/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.widget

/** Layout variant for the adaptive Quick Play widget. */
enum class QuickPlayForm(val minWidthDp: Float, val minHeightDp: Float) {
    COMPACT(250f, 40f),
    EXPANDED(250f, 110f),
}

/** Lightweight track summary rendered in the Quick Play recent shelf. */
data class QuickPlayRecentTrack(
    val songId: String,
    val title: String,
    val artist: String,
    val artworkUri: String?,
)

/** Resolved queue items and starting position for launching playback from the shelf. */
data class RecentQueueSelection<T>(
    val items: List<T>,
    val startIndex: Int,
)

object QuickPlayWidgetModel {
    const val MAX_RECENT_TRACKS = 5
    const val EXPANDED_MIN_HEIGHT_DP = 110
    const val RECENT_QUERY_LIMIT = 40
    const val MAX_RECENT_QUEUE_SIZE = 25

    /** Default per-instance configuration for Quick Play widgets. */
    fun defaultConfig(): WidgetConfig = WidgetConfig(showLike = true)

    /** Picks compact (4x1) vs expanded (4x2+) layout from reported widget height in dp. */
    fun selectForm(minHeightDp: Int): QuickPlayForm =
        if (minHeightDp >= EXPANDED_MIN_HEIGHT_DP) QuickPlayForm.EXPANDED else QuickPlayForm.COMPACT

    /**
     * Deduplicates listening-history entries by song ID while preserving most-recent-first order.
     * Blank song IDs are skipped and the output is capped to [limit] entries.
     */
    fun deduplicateRecentTracks(
        tracks: List<QuickPlayRecentTrack>,
        limit: Int = MAX_RECENT_TRACKS,
    ): List<QuickPlayRecentTrack> {
        if (limit <= 0 || tracks.isEmpty()) return emptyList()
        val seen = LinkedHashSet<String>()
        val result = ArrayList<QuickPlayRecentTrack>(minOf(limit, tracks.size))
        for (track in tracks) {
            val id = track.songId.trim()
            if (id.isEmpty() || !seen.add(id)) continue
            result.add(track)
            if (result.size == limit) break
        }
        return result
    }

    /**
     * Builds a deduplicated recent-tracks playback queue starting at [selectedSongId].
     *
     * If [selectedSongId] is not within the capped recent list (for example, history changed after
     * the widget rendered), the matching entry from [recentItems] or [fallbackSelected] is
     * prepended at index 0. Returns null when [selectedSongId] is blank or cannot be resolved.
     */
    fun <T> buildRecentQueue(
        recentItems: List<T>,
        selectedSongId: String,
        songIdOf: (T) -> String,
        fallbackSelected: T? = null,
        maxQueueSize: Int = MAX_RECENT_QUEUE_SIZE,
    ): RecentQueueSelection<T>? {
        val targetId = selectedSongId.trim()
        if (targetId.isEmpty() || maxQueueSize <= 0) return null

        val seen = LinkedHashSet<String>()
        val deduplicated = ArrayList<T>(minOf(maxQueueSize, recentItems.size))
        for (item in recentItems) {
            val id = songIdOf(item).trim()
            if (id.isEmpty() || !seen.add(id)) continue
            deduplicated.add(item)
            if (deduplicated.size == maxQueueSize) break
        }

        val existingIndex = deduplicated.indexOfFirst { songIdOf(it).trim() == targetId }
        if (existingIndex >= 0) {
            return RecentQueueSelection(items = deduplicated, startIndex = existingIndex)
        }

        val fallback = recentItems.firstOrNull { songIdOf(it).trim() == targetId }
            ?: fallbackSelected
            ?: return null
        val fallbackId = songIdOf(fallback).trim()
        if (fallbackId.isEmpty()) return null

        val combined = buildList {
            add(fallback)
            for (item in deduplicated) {
                if (size >= maxQueueSize) break
                if (songIdOf(item).trim() != fallbackId) {
                    add(item)
                }
            }
        }
        return RecentQueueSelection(items = combined, startIndex = 0)
    }
}
