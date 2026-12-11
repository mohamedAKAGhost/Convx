/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.ui.screens.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import com.convx.music.constants.ChipSortTypeKey
import com.convx.music.constants.LibraryFilter
import com.convx.music.ui.screens.library.apple.AppleAlbumsPage
import com.convx.music.ui.screens.library.apple.AppleArtistsPage
import com.convx.music.ui.screens.library.apple.AppleLibraryDestination
import com.convx.music.ui.screens.library.apple.AppleLibraryScreen
import com.convx.music.ui.screens.library.apple.ApplePlaylistsPage
import com.convx.music.ui.screens.library.apple.AppleSongsPage
import com.convx.music.ui.screens.library.apple.AppleLocalSongsPage
import com.convx.music.utils.rememberEnumPreference

@Composable
fun LibraryScreen(navController: NavController) {
    StreamLibraryScreen(navController = navController)
}
