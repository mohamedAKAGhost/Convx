/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamPlayerModelTest {

    @Test
    fun derivePaletteClampsBrightSeedForDarkThemeReadability() {
        val palette = StreamPlayerModel.derivePalette(0xFFFFFFFF.toInt())

        assertEquals(StreamPlayerModel.BASE_DARK_ARGB, palette.bottomColorArgb)
        assertNotEquals(0xFFFFFFFF.toInt(), palette.topColorArgb)
        assertNotEquals(0xFFFFFFFF.toInt(), palette.lyricsCardArgb)
        assertNotEquals(0xFFFFFFFF.toInt(), palette.miniPlayerArgb)
    }

    @Test
    fun derivePaletteHandlesNullSeedWithFallback() {
        val fromNull = StreamPlayerModel.derivePalette(null)
        val fromDefault = StreamPlayerModel.derivePalette(StreamPlayerModel.DEFAULT_SEED_ARGB)

        assertEquals(fromDefault, fromNull)
    }

    @Test
    fun formatTimestampFormatsMinutesHoursAndClampsNegative() {
        assertEquals("0:00", StreamPlayerModel.formatTimestamp(-5000L))
        assertEquals("0:00", StreamPlayerModel.formatTimestamp(0L))
        assertEquals("0:09", StreamPlayerModel.formatTimestamp(9_400L))
        assertEquals("3:45", StreamPlayerModel.formatTimestamp(225_000L))
        assertEquals("1:02:05", StreamPlayerModel.formatTimestamp(3_725_000L))
    }

    @Test
    fun scrubFractionToPositionMsClampsBounds() {
        assertEquals(0L, StreamPlayerModel.scrubFractionToPositionMs(0.5f, 0L))
        assertEquals(0L, StreamPlayerModel.scrubFractionToPositionMs(-0.2f, 200_000L))
        assertEquals(100_000L, StreamPlayerModel.scrubFractionToPositionMs(0.5f, 200_000L))
        assertEquals(200_000L, StreamPlayerModel.scrubFractionToPositionMs(1.5f, 200_000L))
    }

    @Test
    fun buildLyricsPreviewSelectsActiveSyncedLineAndUpcoming() {
        val lrc = """
            [00:05.00]First line
            [00:10.00]Second line
            [00:15.00]Third line
            [00:20.00]Fourth line
            [00:25.00]Fifth line
        """.trimIndent()

        val preview = StreamPlayerModel.buildLyricsPreview(lrc, positionMs = 12_000L, maxUpcoming = 2)

        assertTrue(preview?.isSynced == true)
        assertEquals("Second line", preview?.currentLine)
        assertEquals(listOf("Third line", "Fourth line"), preview?.upcomingLines)
    }

    @Test
    fun buildLyricsPreviewFallsBackToPlainTextAndHandlesBlankInput() {
        assertNull(StreamPlayerModel.buildLyricsPreview(null, 0L))
        assertNull(StreamPlayerModel.buildLyricsPreview("   \n  ", 0L))

        val plain = "Line one\n\nLine two\nLine three"
        val preview = StreamPlayerModel.buildLyricsPreview(plain, positionMs = 0L, maxUpcoming = 2)

        assertFalse(preview?.isSynced ?: true)
        assertEquals("Line one", preview?.currentLine)
        assertEquals(listOf("Line two", "Line three"), preview?.upcomingLines)
    }

    @Test
    fun isRtlTextDetectsArabicHebrewMixedAndLtrCleanly() {
        assertTrue(StreamPlayerModel.isRtlText("مرحبا بالعالم"))
        assertTrue(StreamPlayerModel.isRtlText("שלום עולם"))
        assertTrue(StreamPlayerModel.isRtlText("(أووه، 2026!)"))
        assertTrue(StreamPlayerModel.isRtlText("123 - عايش في العالم"))
        assertTrue(StreamPlayerModel.isRtlText("Red Bull | عايش في العالم"))

        assertFalse(StreamPlayerModel.isRtlText("Hello world"))
        assertFalse(StreamPlayerModel.isRtlText("Track 01 (Remix) - 2026"))
        assertFalse(StreamPlayerModel.isRtlText(""))
        assertFalse(StreamPlayerModel.isRtlText("   \t\n  "))
        assertFalse(StreamPlayerModel.isRtlText("12345 !@#"))
    }

    @Test
    fun formatSleepTimerRemainingHandlesEndOfTrackCountdownAndInactive() {
        assertEquals(
            "End of track",
            StreamPlayerModel.formatSleepTimerRemaining(
                triggerTimeMs = -1L,
                nowMs = 1_000L,
                pauseWhenSongEnd = true,
            ),
        )
        assertNull(
            StreamPlayerModel.formatSleepTimerRemaining(
                triggerTimeMs = -1L,
                nowMs = 1_000L,
                pauseWhenSongEnd = false,
            ),
        )
        assertNull(
            StreamPlayerModel.formatSleepTimerRemaining(
                triggerTimeMs = 10_000L,
                nowMs = 10_000L,
                pauseWhenSongEnd = false,
            ),
        )
        assertNull(
            StreamPlayerModel.formatSleepTimerRemaining(
                triggerTimeMs = 5_000L,
                nowMs = 10_000L,
                pauseWhenSongEnd = false,
            ),
        )
        assertEquals(
            "14:59",
            StreamPlayerModel.formatSleepTimerRemaining(
                triggerTimeMs = 1_000_000L,
                nowMs = 101_000L,
                pauseWhenSongEnd = false,
            ),
        )
        assertEquals(
            "1:00:00",
            StreamPlayerModel.formatSleepTimerRemaining(
                triggerTimeMs = 3_600_000L,
                nowMs = 0L,
                pauseWhenSongEnd = false,
            ),
        )
    }

    @Test
    fun upcomingQueueIndicesHandlesEmptySingleMiddleLastAndNegative() {
        assertTrue(StreamPlayerModel.upcomingQueueIndices(totalSize = 0, currentIndex = 0).isEmpty())
        assertTrue(StreamPlayerModel.upcomingQueueIndices(totalSize = 1, currentIndex = 0).isEmpty())
        assertTrue(StreamPlayerModel.upcomingQueueIndices(totalSize = 5, currentIndex = 4).isEmpty())
        assertTrue(StreamPlayerModel.upcomingQueueIndices(totalSize = 5, currentIndex = Int.MAX_VALUE).isEmpty())
        assertTrue(StreamPlayerModel.upcomingQueueIndices(totalSize = Int.MAX_VALUE, currentIndex = Int.MAX_VALUE).isEmpty())
        assertEquals(1..4, StreamPlayerModel.upcomingQueueIndices(totalSize = 5, currentIndex = 0))
        assertEquals(3..4, StreamPlayerModel.upcomingQueueIndices(totalSize = 5, currentIndex = 2))
        assertEquals(0..2, StreamPlayerModel.upcomingQueueIndices(totalSize = 3, currentIndex = -1))
    }

    @Test
    fun mapUpcomingDragIndexOffsetsByCurrentWindowIndex() {
        assertEquals(1, StreamPlayerModel.mapUpcomingDragIndex(upcomingIndex = 0, currentIndex = 0))
        assertEquals(6, StreamPlayerModel.mapUpcomingDragIndex(upcomingIndex = 2, currentIndex = 3))
        assertEquals(0, StreamPlayerModel.mapUpcomingDragIndex(upcomingIndex = 0, currentIndex = -1))
        assertEquals(4, StreamPlayerModel.mapUpcomingDragIndex(upcomingIndex = -2, currentIndex = 3))
    }

    @Test
    fun formatPlayingFromContextPrioritizesQueueThenAlbumThenFallback() {
        assertEquals(
            "Playing from" to "Chill Mix",
            StreamPlayerModel.formatPlayingFromContext(queueTitle = "  Chill Mix  ", albumTitle = "Some Album"),
        )
        assertEquals(
            "Playing from Album" to "Midnight Horizon",
            StreamPlayerModel.formatPlayingFromContext(queueTitle = "   ", albumTitle = "Midnight Horizon"),
        )
        assertEquals(
            "Playing from Album" to "Midnight Horizon",
            StreamPlayerModel.formatPlayingFromContext(queueTitle = null, albumTitle = " Midnight Horizon "),
        )
        assertEquals(
            "Playing from" to "",
            StreamPlayerModel.formatPlayingFromContext(queueTitle = null, albumTitle = ""),
        )
    }
}
