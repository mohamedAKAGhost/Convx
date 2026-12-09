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
}
