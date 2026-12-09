/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.convx.music.widget

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.convx.music.playback.MusicService

/**
 * Adaptive Quick Play home screen widget (4x1 compact playback bar, 4x2+ with recently played shelf).
 */
class QuickPlayWidgetReceiver : MusicWidgetReceiver() {

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        WidgetConfig.delete(context, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)

        if (intent.action == ACTION_PLAY_RECENT) {
            val songId = intent.getStringExtra(EXTRA_SONG_ID)
            if (!songId.isNullOrBlank()) {
                val serviceIntent = Intent(context, MusicService::class.java).apply {
                    action = ACTION_PLAY_RECENT
                    putExtra(EXTRA_SONG_ID, songId)
                }
                try {
                    ContextCompat.startForegroundService(context, serviceIntent)
                } catch (_: Exception) {
                    // Service might be restricted in background.
                }
            }
        }
    }

    companion object {
        const val ACTION_PLAY_RECENT = "com.convx.music.widget.QUICK_PLAY_RECENT"
        const val EXTRA_SONG_ID = "com.convx.music.widget.EXTRA_SONG_ID"
    }
}
