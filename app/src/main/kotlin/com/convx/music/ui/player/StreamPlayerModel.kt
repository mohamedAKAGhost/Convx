/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.player

import com.convx.music.lyrics.LyricsEntry
import com.convx.music.lyrics.LyricsUtils
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Derived color tokens for the Stream player and matching mini-player. */
data class StreamPlayerPalette(
    val topColorArgb: Int,
    val midColorArgb: Int,
    val bottomColorArgb: Int,
    val lyricsCardArgb: Int,
    val miniPlayerArgb: Int,
    val accentColorArgb: Int,
)

/** Snapshot of lines shown inside the scrollable lyrics preview card. */
data class StreamLyricsPreview(
    val currentLine: String,
    val upcomingLines: List<String>,
    val isSynced: Boolean,
)

object StreamPlayerModel {
    const val BASE_DARK_ARGB: Int = 0xFF121212.toInt()
    const val DEFAULT_SEED_ARGB: Int = 0xFF334155.toInt()
    const val ACCENT_MINT_ARGB: Int = 0xFF22D37A.toInt()

    /**
     * Builds a cohesive dark-gradient palette from an artwork's dominant ARGB color.
     * Lightness and saturation are clamped so white foreground typography always keeps strong contrast.
     */
    fun derivePalette(dominantArgb: Int?): StreamPlayerPalette {
        val seed = dominantArgb ?: DEFAULT_SEED_ARGB
        val hsl = rgbToHsl(seed)
        val hue = hsl[0]
        val isAchromatic = hsl[1] < 0.08f

        val topSat = if (isAchromatic) 0.06f else hsl[1].coerceIn(0.28f, 0.68f)
        val topLight = if (isAchromatic) 0.24f else hsl[2].coerceIn(0.26f, 0.42f)
        val topArgb = hslToRgb(hue, topSat, topLight)

        val midArgb = blendArgb(BASE_DARK_ARGB, topArgb, 0.30f)

        val cardSat = if (isAchromatic) 0.08f else hsl[1].coerceIn(0.38f, 0.74f)
        val cardLight = if (isAchromatic) 0.28f else hsl[2].coerceIn(0.32f, 0.44f)
        val lyricsCardArgb = hslToRgb(hue, cardSat, cardLight)

        val miniSat = if (isAchromatic) 0.06f else hsl[1].coerceIn(0.26f, 0.56f)
        val miniLight = if (isAchromatic) 0.18f else hsl[2].coerceIn(0.18f, 0.27f)
        val miniPlayerArgb = hslToRgb(hue, miniSat, miniLight)

        return StreamPlayerPalette(
            topColorArgb = topArgb,
            midColorArgb = midArgb,
            bottomColorArgb = BASE_DARK_ARGB,
            lyricsCardArgb = lyricsCardArgb,
            miniPlayerArgb = miniPlayerArgb,
            accentColorArgb = ACCENT_MINT_ARGB,
        )
    }

    /** Formats milliseconds as `m:ss` or `h:mm:ss`, clamping negative values to `0:00`. */
    fun formatTimestamp(timeMs: Long): String {
        val totalSeconds = (timeMs.coerceAtLeast(0L) / 1000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%d:%02d".format(minutes, seconds)
        }
    }

    /** Maps a normalized scrubber fraction (`0f..1f`) to a clamped millisecond position. */
    fun scrubFractionToPositionMs(fraction: Float, durationMs: Long): Long {
        if (durationMs <= 0L) return 0L
        val clamped = fraction.coerceIn(0f, 1f)
        return (clamped * durationMs).toLong().coerceIn(0L, durationMs)
    }

    /** Pre-parsed lyrics lines cached once per track to avoid reparsing on every playback tick. */
    data class ParsedLyrics(
        val syncedEntries: List<LyricsEntry>,
        val plainLines: List<String>,
    ) {
        val isEmpty: Boolean get() = syncedEntries.isEmpty() && plainLines.isEmpty()
        val isSynced: Boolean get() = syncedEntries.isNotEmpty()
    }

    fun parseLyrics(rawLyrics: String?): ParsedLyrics {
        if (rawLyrics.isNullOrBlank()) return ParsedLyrics(emptyList(), emptyList())
        val syncedEntries = runCatching { LyricsUtils.parseLyrics(rawLyrics) }
            .getOrDefault(emptyList())
            .filter { it.text.isNotBlank() }
        if (syncedEntries.isNotEmpty()) {
            return ParsedLyrics(syncedEntries = syncedEntries, plainLines = emptyList())
        }
        val plainLines = rawLyrics.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        return ParsedLyrics(syncedEntries = emptyList(), plainLines = plainLines)
    }

    fun findActiveLineIndex(parsed: ParsedLyrics, positionMs: Long): Int {
        if (parsed.syncedEntries.isEmpty()) return -1
        return LyricsUtils.findCurrentLineIndex(parsed.syncedEntries, positionMs)
            .coerceIn(0, parsed.syncedEntries.lastIndex)
    }

    fun buildLyricsPreview(
        parsed: ParsedLyrics,
        positionMs: Long,
        maxUpcoming: Int = 3,
    ): StreamLyricsPreview? {
        if (parsed.isEmpty) return null
        if (parsed.isSynced) {
            val activeIndex = findActiveLineIndex(parsed, positionMs)
            val upcoming = parsed.syncedEntries
                .drop(activeIndex + 1)
                .take(maxUpcoming.coerceAtLeast(0))
                .map(LyricsEntry::text)
            return StreamLyricsPreview(
                currentLine = parsed.syncedEntries[activeIndex].text,
                upcomingLines = upcoming,
                isSynced = true,
            )
        }
        return StreamLyricsPreview(
            currentLine = parsed.plainLines.first(),
            upcomingLines = parsed.plainLines.drop(1).take(maxUpcoming.coerceAtLeast(0)),
            isSynced = false,
        )
    }

    /**
     * Extracts the active synced lyric line and upcoming lines for the preview card,
     * falling back to plain-text lines when lyrics are unsynced.
     */
    fun buildLyricsPreview(
        rawLyrics: String?,
        positionMs: Long,
        maxUpcoming: Int = 3,
    ): StreamLyricsPreview? = buildLyricsPreview(parseLyrics(rawLyrics), positionMs, maxUpcoming)

    private fun rgbToHsl(argb: Int): FloatArray {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f

        val maxChannel = max(r, max(g, b))
        val minChannel = min(r, min(g, b))
        val delta = maxChannel - minChannel
        val l = (maxChannel + minChannel) / 2f

        val s = if (delta == 0f) {
            0f
        } else {
            delta / (1f - abs(2f * l - 1f))
        }

        val h = when {
            delta == 0f -> 0f
            maxChannel == r -> 60f * (((g - b) / delta) % 6f)
            maxChannel == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

        return floatArrayOf(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
    }

    private fun hslToRgb(h: Float, s: Float, l: Float): Int {
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs(((h / 60f) % 2f) - 1f))
        val m = l - c / 2f

        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }

        val r = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255)
        val g = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255)
        val b = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun blendArgb(base: Int, overlay: Int, ratio: Float): Int {
        val t = ratio.coerceIn(0f, 1f)
        val inv = 1f - t
        val r = (((base shr 16) and 0xFF) * inv + ((overlay shr 16) and 0xFF) * t).roundToInt().coerceIn(0, 255)
        val g = (((base shr 8) and 0xFF) * inv + ((overlay shr 8) and 0xFF) * t).roundToInt().coerceIn(0, 255)
        val b = ((base and 0xFF) * inv + (overlay and 0xFF) * t).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}
