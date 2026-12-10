/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeQuickPickModelTest {

    private fun item(
        id: String,
        title: String,
        thumb: String? = "https://example.com/$id.jpg",
        isArtist: Boolean = false,
        source: Any? = null,
    ) = HomeQuickPickItem(
        id = id,
        title = title,
        thumbnailUrl = thumb,
        isArtist = isArtist,
        sourceItem = source,
    )

    @Test
    fun emptyInputsReturnEmptyList() {
        val result = HomeQuickPickModel.buildQuickPickItems(
            primary = emptyList(),
            secondary = emptyList(),
            fallback = emptyList(),
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun fewerThanEightItemsReturnsAllValidItems() {
        val primary = listOf(item("1", "Album One"), item("2", "Artist Two", isArtist = true))
        val secondary = listOf(item("3", "Playlist Three"))
        val result = HomeQuickPickModel.buildQuickPickItems(primary = primary, secondary = secondary)

        assertEquals(3, result.size)
        assertEquals(listOf("1", "2", "3"), result.map { it.id })
        assertFalse(result[0].isArtist)
        assertTrue(result[1].isArtist)
    }

    @Test
    fun moreThanEightItemsIsCappedAtEight() {
        val primary = (1..12).map { item("id_$it", "Title $it") }
        val result = HomeQuickPickModel.buildQuickPickItems(primary = primary)

        assertEquals(MAX_QUICK_PICK_ITEMS, result.size)
        assertEquals((1..8).map { "id_$it" }, result.map { it.id })
    }

    @Test
    fun deduplicatesByIdAndCaseInsensitiveTitleAcrossTiers() {
        val primary = listOf(
            item("a1", "Midnight Rain"),
            item("a1", "Different Title Same Id"),
            item("a2", "  midnight rain  "),
        )
        val secondary = listOf(
            item("a3", "MIDNIGHT RAIN"),
            item("a4", "Lo-Fi Beats"),
        )
        val fallback = listOf(
            item("a4", "Lo-Fi Beats"),
            item("a5", "Chill Mix"),
        )

        val result = HomeQuickPickModel.buildQuickPickItems(
            primary = primary,
            secondary = secondary,
            fallback = fallback,
        )

        assertEquals(listOf("a1", "a4", "a5"), result.map { it.id })
        assertEquals(listOf("Midnight Rain", "Lo-Fi Beats", "Chill Mix"), result.map { it.title })
    }

    @Test
    fun preservesPriorityOrderPrimaryThenSecondaryThenFallback() {
        val primary = listOf(item("p1", "Primary 1"), item("p2", "Primary 2"))
        val secondary = listOf(item("s1", "Secondary 1"), item("s2", "Secondary 2"), item("s3", "Secondary 3"))
        val fallback = listOf(
            item("f1", "Fallback 1"),
            item("f2", "Fallback 2"),
            item("f3", "Fallback 3"),
            item("f4", "Fallback 4"),
        )

        val result = HomeQuickPickModel.buildQuickPickItems(primary, secondary, fallback)

        assertEquals(
            listOf("p1", "p2", "s1", "s2", "s3", "f1", "f2", "f3"),
            result.map { it.id },
        )
    }

    @Test
    fun filtersOutBlankIdsAndBlankTitles() {
        val primary = listOf(
            item("", "Valid Title"),
            item("   ", "Another Title"),
            item("ok1", ""),
            item("ok2", "   "),
            item(" ok3 ", "  Trimmed Title  "),
        )

        val result = HomeQuickPickModel.buildQuickPickItems(primary)

        assertEquals(1, result.size)
        assertEquals("ok3", result.first().id)
        assertEquals("Trimmed Title", result.first().title)
    }

    @Test
    fun zeroOrNegativeMaxItemsReturnsEmpty() {
        val primary = listOf(item("1", "Track 1"))
        assertTrue(HomeQuickPickModel.buildQuickPickItems(primary, maxItems = 0).isEmpty())
        assertTrue(HomeQuickPickModel.buildQuickPickItems(primary, maxItems = -3).isEmpty())
    }
}
