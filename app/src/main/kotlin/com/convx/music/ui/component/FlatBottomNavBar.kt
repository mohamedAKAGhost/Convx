/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.component

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.convx.music.R
import com.convx.music.ui.ios.compat.Icon
import com.convx.music.ui.ios.compat.Text
import com.convx.music.ui.screens.Screens

val FlatBottomNavBarHeight = 60.dp
val FlatBottomNavDataSaverStripHeight = 20.dp
val StreamMiniPlayerDockHeight = 66.dp

private val NavBarSurfaceColor = Color(0xFF121212)
private val NavBarInactiveColor = Color(0xFFB3B3B3)

/**
 * Clean flat dark 4-tab bottom navigation bar: Home, Search, Your Library, and Create.
 * Optionally renders a subtle Data Saver indicator strip beneath the tabs.
 */
@Composable
fun FlatBottomNavBar(
    currentRoute: String?,
    onTabClick: (Screens) -> Unit,
    onCreateClick: () -> Unit,
    dataSaverEnabled: Boolean = false,
    pureBlack: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val surfaceColor = if (pureBlack) Color.Black else NavBarSurfaceColor
    val isHomeActive = currentRoute == Screens.Home.route
    val isSearchActive = currentRoute == Screens.Search.route || currentRoute?.startsWith("search/") == true
    val isLibraryActive = currentRoute == Screens.Library.route

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to surfaceColor.copy(alpha = 0.94f),
                    0.25f to surfaceColor,
                    1f to surfaceColor,
                ),
            )
            .navigationBarsPadding(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(Color.White.copy(alpha = 0.08f)),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(FlatBottomNavBarHeight)
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FlatBottomNavItem(
                labelRes = R.string.home,
                iconRes = if (isHomeActive) R.drawable.home_filled else R.drawable.home_outlined,
                selected = isHomeActive,
                onClick = { onTabClick(Screens.Home) },
                modifier = Modifier.weight(1f),
            )
            FlatBottomNavItem(
                labelRes = R.string.search,
                iconRes = R.drawable.search,
                selected = isSearchActive,
                onClick = { onTabClick(Screens.Search) },
                modifier = Modifier.weight(1f),
            )
            FlatBottomNavItem(
                labelRes = R.string.nav_your_library,
                iconRes = if (isLibraryActive) R.drawable.library_music_filled else R.drawable.library_music_outlined,
                selected = isLibraryActive,
                onClick = { onTabClick(Screens.Library) },
                modifier = Modifier.weight(1f),
            )
            FlatBottomNavItem(
                labelRes = R.string.create,
                iconRes = R.drawable.add,
                selected = false,
                onClick = onCreateClick,
                modifier = Modifier.weight(1f),
            )
        }

        if (dataSaverEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FlatBottomNavDataSaverStripHeight),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.nav_data_saver_mode),
                    color = NavBarInactiveColor,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun FlatBottomNavItem(
    @StringRes labelRes: Int,
    @DrawableRes iconRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(labelRes)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
        label = "flatNavItemScale",
    )
    val contentColor = if (selected) Color.White else NavBarInactiveColor

    Column(
        modifier = modifier
            .fillMaxHeight()
            .semantics { this.selected = selected }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(24.dp),
        )
        Text(
            text = label,
            color = contentColor,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp),
        )
    }
}
