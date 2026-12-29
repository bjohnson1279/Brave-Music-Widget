package com.bravemusicwidget

import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.PlaybackState

/** Everything the widget can display. */
sealed interface PlayerState {
    data object NeedsAccess : PlayerState
    data object BraveMissing : PlayerState
    data object Idle : PlayerState

    data class Active(
        val title: String?,
        val artist: String?,
        val art: Bitmap?,
        val isPlaying: Boolean,
        val canPrevious: Boolean,
        val canNext: Boolean,
    ) : PlayerState

    companion object {
        /** Both are null for a moment while a page starts playing. */
        fun from(metadata: MediaMetadata?, playback: PlaybackState?): Active {
            val actions = playback?.actions ?: 0L
            return Active(
                title = metadata.text(MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_TITLE),
                artist = metadata.text(MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE),
                art = ART_KEYS.firstNotNullOfOrNull { metadata?.getBitmap(it) },
                isPlaying = playback.isPlaying(),
                canPrevious = actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L,
                canNext = actions and PlaybackState.ACTION_SKIP_TO_NEXT != 0L,
            )
        }

        private val ART_KEYS = listOf(
            MediaMetadata.METADATA_KEY_ALBUM_ART,
            MediaMetadata.METADATA_KEY_ART,
            MediaMetadata.METADATA_KEY_DISPLAY_ICON,
        )

        private fun MediaMetadata?.text(vararg keys: String): String? =
            keys.firstNotNullOfOrNull { key -> this?.getText(key)?.toString()?.takeIf(String::isNotBlank) }
    }
}

fun PlaybackState?.isPlaying(): Boolean =
    this?.state == PlaybackState.STATE_PLAYING || this?.state == PlaybackState.STATE_BUFFERING
