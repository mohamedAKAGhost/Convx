/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.pulse

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val PulseBlack = Color(0xFF121212)
val PulseSurface = Color(0xFF181818)
val PulseCard = Color(0xFF282828)
val PulseElevated = Color(0xFF2A2A2A)
val PulseGreen = Color(0xFF1DB954)
val PulseSubtext = Color(0xFFB3B3B3)
val PulseMuted = Color(0xFF727272)
val PulseOfflineBlue = Color(0xFF2E77D0)

val PulseLikedGradient = listOf(Color(0xFF450AF5), Color(0xFF8E8EE5), Color(0xFFC4EFD9))
val PulseOfflineGradient = listOf(Color(0xFF0B5E31), PulseGreen)

private val PulseDarkScheme = darkColorScheme(
    primary = PulseGreen,
    onPrimary = Color.Black,
    background = PulseBlack,
    onBackground = Color.White,
    surface = PulseSurface,
    onSurface = Color.White,
    surfaceVariant = PulseElevated,
    onSurfaceVariant = PulseSubtext,
)

@Composable
fun PulseTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = PulseDarkScheme, content = content)
}
