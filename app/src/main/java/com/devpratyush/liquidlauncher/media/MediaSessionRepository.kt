package com.devpratyush.liquidlauncher.media

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Immutable
data class MediaPlaybackState(
    val title: String = "Winter",
    val artist: String = "Jaime Córdoba",
    val albumArt: ImageBitmap? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 48_000L,
    val durationMs: Long = 152_000L,
    val hasActiveSession: Boolean = false,
    val hasPermission: Boolean = false
)

class MediaSessionRepository(private val context: Context) {
    private val _state = MutableStateFlow(MediaPlaybackState())
    val state: StateFlow<MediaPlaybackState> = _state.asStateFlow()

    private var activeController: MediaController? = null

    fun refresh() {
        val granted = MediaNotificationListener.isPermissionGranted(context)
        if (!granted) {
            activeController = null
            _state.value = MediaPlaybackState(hasPermission = false, hasActiveSession = false)
            return
        }

        runCatching {
            val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val component = ComponentName(context, MediaNotificationListener::class.java)
            val controllers = manager.getActiveSessions(component)
            val chosen = controllers.firstOrNull {
                it.playbackState?.state == PlaybackState.STATE_PLAYING
            } ?: controllers.firstOrNull()

            activeController = chosen
            if (chosen == null) {
                _state.value = MediaPlaybackState(hasPermission = true, hasActiveSession = false)
            } else {
                val meta = chosen.metadata
                val pb = chosen.playbackState
                val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                    ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                _state.value = MediaPlaybackState(
                    title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Now Playing",
                    artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: chosen.packageName,
                    albumArt = art?.asImageBitmap(),
                    isPlaying = pb?.state == PlaybackState.STATE_PLAYING,
                    positionMs = (pb?.position ?: 0L).coerceAtLeast(0L),
                    durationMs = (meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(1L),
                    hasActiveSession = true,
                    hasPermission = true
                )
            }
        }
    }

    fun playPause() {
        val ctrl = activeController ?: return
        val playing = ctrl.playbackState?.state == PlaybackState.STATE_PLAYING
        if (playing) ctrl.transportControls.pause() else ctrl.transportControls.play()
        refresh()
    }

    fun skipNext() {
        activeController?.transportControls?.skipToNext()
        refresh()
    }

    fun skipPrevious() {
        activeController?.transportControls?.skipToPrevious()
        refresh()
    }
}
