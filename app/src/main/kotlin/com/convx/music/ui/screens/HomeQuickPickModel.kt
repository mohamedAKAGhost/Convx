/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.screens

import java.util.Locale

const val MAX_QUICK_PICK_ITEMS = 8

/**
 * Compact tile model for the Home 2x4 Quick-Pick grid.
 * [sourceItem] carries the backing domain item (e.g. YTItem, Song, Album, Artist, Playlist) for click/menu handling.
 */
data class HomeQuickPickItem(
    val id: String,
    val title: String,
    val thumbnailUrl: String?,
    val isArtist: Boolean = false,
    val sourceItem: Any? = null,
)

/**
 * Pure helper that builds up to [maxItems] deduplicated items for the Home 2x4 Quick-Pick grid.
 * Priority order: [primary] (e.g. speed-dial) -> [secondary] (e.g. recent/local) -> [fallback] (e.g. quick-picks).
 * Blank IDs and blank titles are skipped, and items are deduplicated by exact ID and case-insensitive trimmed title.
 */
object HomeQuickPickModel {
    fun buildQuickPickItems(
        primary: List<HomeQuickPickItem>,
        secondary: List<HomeQuickPickItem> = emptyList(),
        fallback: List<HomeQuickPickItem> = emptyList(),
        maxItems: Int = MAX_QUICK_PICK_ITEMS,
    ): List<HomeQuickPickItem> {
        if (maxItems <= 0) return emptyList()

        val result = ArrayList<HomeQuickPickItem>(maxItems)
        val seenIds = HashSet<String>()
        val seenTitles = HashSet<String>()

        fun accept(items: List<HomeQuickPickItem>) {
            for (item in items) {
                if (result.size >= maxItems) return
                val id = item.id.trim()
                val title = item.title.trim()
                if (id.isEmpty() || title.isEmpty()) continue
                val normalizedTitle = title.lowercase(Locale.ROOT)
                if (!seenIds.add(id)) continue
                if (!seenTitles.add(normalizedTitle)) continue
                result.add(item.copy(id = id, title = title))
            }
        }

        accept(primary)
        if (result.size < maxItems) accept(secondary)
        if (result.size < maxItems) accept(fallback)

        return result
    }
}
