/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickPlayWidgetModelTest {

    @Test
    fun defaultConfigEnablesLikeAndCoreControls() {
        val config = QuickPlayWidgetModel.defaultConfig()

        assertEquals(WidgetBackground.ALBUM_TINT, config.background)
        assertTrue(config.showArtwork)
        assertTrue(config.showPrevNext)
        assertTrue(config.showLike)
    }

    @Test
    fun selectFormSwitchesAtExpandedThreshold() {
        assertEquals(QuickPlayForm.COMPACT, QuickPlayWidgetModel.selectForm(40))
        assertEquals(QuickPlayForm.COMPACT, QuickPlayWidgetModel.selectForm(109))
        assertEquals(QuickPlayForm.EXPANDED, QuickPlayWidgetModel.selectForm(110))
        assertEquals(QuickPlayForm.EXPANDED, QuickPlayWidgetModel.selectForm(220))
    }

    @Test
    fun deduplicateRecentTracksPreservesOrderAndCapsAtFive() {
        val history = listOf(
            track("a"),
            track("b"),
            track("a"),
            track("c"),
            track("b"),
            track("d"),
            track("e"),
            track("f"),
        )

        val result = QuickPlayWidgetModel.deduplicateRecentTracks(history)

        assertEquals(listOf("a", "b", "c", "d", "e"), result.map { it.songId })
    }

    @Test
    fun deduplicateRecentTracksSkipsBlankIdsAndHandlesShortOrEmptyInput() {
        assertTrue(QuickPlayWidgetModel.deduplicateRecentTracks(emptyList()).isEmpty())
        assertTrue(QuickPlayWidgetModel.deduplicateRecentTracks(listOf(track("a")), limit = 0).isEmpty())

        val history = listOf(
            track(""),
            track("   "),
            track("first"),
            track(" first "),
            track("second"),
        )

        val result = QuickPlayWidgetModel.deduplicateRecentTracks(history)

        assertEquals(listOf("first", "second"), result.map { it.songId })
    }

    @Test
    fun buildRecentQueueDeduplicatesAndStartsAtSelectedTrack() {
        val recent = listOf(
            track("t1"),
            track("t2"),
            track("t1"),
            track("t3"),
            track("t2"),
            track("t4"),
        )

        val selection = QuickPlayWidgetModel.buildRecentQueue(
            recentItems = recent,
            selectedSongId = "t3",
            songIdOf = { it.songId },
        )

        assertEquals(listOf("t1", "t2", "t3", "t4"), selection?.items?.map { it.songId })
        assertEquals(2, selection?.startIndex)
    }

    @Test
    fun buildRecentQueuePrependsFallbackWhenSelectedTrackMissingFromRecentWindow() {
        val recent = listOf(track("t1"), track("t2"), track("t3"))
        val fallback = track("older-track")

        val selection = QuickPlayWidgetModel.buildRecentQueue(
            recentItems = recent,
            selectedSongId = "older-track",
            songIdOf = { it.songId },
            fallbackSelected = fallback,
            maxQueueSize = 3,
        )

        assertEquals(listOf("older-track", "t1", "t2"), selection?.items?.map { it.songId })
        assertEquals(0, selection?.startIndex)
    }

    @Test
    fun buildRecentQueueResolvesTrackBeyondMaxQueueSizeCap() {
        val recent = listOf(track("t1"), track("t2"), track("t3"), track("t4"))

        val selection = QuickPlayWidgetModel.buildRecentQueue(
            recentItems = recent,
            selectedSongId = "t4",
            songIdOf = { it.songId },
            maxQueueSize = 2,
        )

        assertEquals(listOf("t4", "t1"), selection?.items?.map { it.songId })
        assertEquals(0, selection?.startIndex)
    }

    @Test
    fun buildRecentQueueReturnsNullForBlankOrUnresolvableSelection() {
        val recent = listOf(track("t1"), track("t2"))

        assertNull(
            QuickPlayWidgetModel.buildRecentQueue(
                recentItems = recent,
                selectedSongId = "   ",
                songIdOf = { it.songId },
            ),
        )
        assertNull(
            QuickPlayWidgetModel.buildRecentQueue(
                recentItems = recent,
                selectedSongId = "missing",
                songIdOf = { it.songId },
            ),
        )
        assertNull(
            QuickPlayWidgetModel.buildRecentQueue(
                recentItems = recent,
                selectedSongId = "t1",
                songIdOf = { it.songId },
                maxQueueSize = 0,
            ),
        )
    }

    private fun track(id: String) = QuickPlayRecentTrack(
        songId = id,
        title = "Title $id",
        artist = "Artist $id",
        artworkUri = "https://example.invalid/$id.jpg",
    )
}
