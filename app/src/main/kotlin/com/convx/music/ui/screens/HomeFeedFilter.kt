/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.screens

import androidx.compose.ui.unit.dp
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.convx.music.R
import com.convx.music.ui.component.AccountAvatar
import com.convx.music.ui.component.ChipsRow
import com.convx.music.ui.ios.compat.Text
import com.convx.music.ui.player.StreamPlayerModel
import com.convx.music.ui.theme.rememberArtworkTint
import com.music.innertube.pages.HomePage

private val FilterChipActiveBg = Color(StreamPlayerModel.ACCENT_MINT_ARGB)
private val FilterChipInactiveBg = Color(0xFF2A2A2A)

/**
 * Compact inline Home header: circular profile avatar (opens left drawer) followed by
 * horizontally scrollable pill filter chips ("All" + YouTube Music chips).
 */
@Composable
internal fun HomeInlineHeaderRow(
    accountImageUrl: String?,
    accountName: String,
    onAvatarClick: () -> Unit,
    moodChips: List<HomePage.Chip>,
    selectedChip: HomePage.Chip?,
    onSelected: (HomePage.Chip?) -> Unit,
    scrollState: ScrollState,
    showAvatar: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val allLabel = stringResource(R.string.filter_all)
    val openProfileDesc = stringResource(R.string.drawer_open_profile)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showAvatar) {
            Spacer(Modifier.width(16.dp))
            AccountAvatar(
                imageUrl = accountImageUrl,
                name = accountName,
                size = 34.dp,
                description = openProfileDesc,
                modifier = Modifier.clickable(
                    role = Role.Button,
                    onClick = onAvatarClick,
                ),
            )
            Spacer(Modifier.width(10.dp))
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(scrollState)
                .padding(
                    start = if (showAvatar) 0.dp else 16.dp,
                    end = 16.dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HomeFilterPill(
                label = allLabel,
                isSelected = selectedChip == null,
                onClick = { if (selectedChip != null) onSelected(selectedChip) },
            )
            moodChips.forEach { chip ->
                HomeFilterPill(
                    label = chip.title,
                    isSelected = selectedChip == chip,
                    onClick = { onSelected(chip) },
                )
            }
        }
    }
}

@Composable
private fun HomeFilterPill(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(CircleShape)
            .background(if (isSelected) FilterChipActiveBg else FilterChipInactiveBg)
            .semantics { selected = isSelected }
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (isSelected) Color.Black else Color.White,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** "All" followed by YouTube Music's own chips; null is the unfiltered Home. */
@Composable
internal fun HomeFeedFilterRow(
    moodChips: List<HomePage.Chip>,
    selectedChip: HomePage.Chip?,
    onSelected: (HomePage.Chip?) -> Unit,
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
    sideInset: androidx.compose.ui.unit.Dp = 0.dp,
) {
    ChipsRow(
        chips = listOf<Pair<HomePage.Chip?, String>>(null to stringResource(R.string.filter_all)) +
            moodChips.map { it to it.title },
        currentValue = selectedChip,
        onValueUpdate = onSelected,
        modifier = modifier,
        scrollState = scrollState,
        sideInset = sideInset,
    )
}

/**
 * The image YouTube Music pairs with a chip, pinned to the top and fading through its own
 * tone into the page. [scrolledPx] fades it out and drifts it up as the feed scrolls.
 */
@Composable
internal fun HomeChipBackdrop(url: String?, fadeTo: Color, scrolledPx: () -> Float) {
    Crossfade(targetState = url, label = "homeChipBackdrop") { current ->
        if (current == null) return@Crossfade
        val artTone = rememberArtworkTint(current).firstOrNull() ?: fadeTo
        // Light pages keep dark text, so the veil leans toward the page colour to stay readable.
        val tone = if (fadeTo.luminance() < 0.5f) artTone else lerp(artTone, fadeTo, 0.6f)
        Box(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.7f)
                .graphicsLayer {
                    val scrolled = scrolledPx()
                    alpha = (1f - scrolled / size.height).coerceIn(0f, 1f)
                    translationY = -scrolled / 2f
                },
        ) {
            AsyncImage(
                model = current,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.matchParentSize(),
            )
            Box(
                Modifier.matchParentSize().background(
                    Brush.verticalGradient(
                        0f to tone.copy(alpha = 0.2f),
                        0.45f to tone.copy(alpha = 0.55f),
                        0.75f to tone,
                        1f to fadeTo,
                    ),
                ),
            )
        }
    }
}
