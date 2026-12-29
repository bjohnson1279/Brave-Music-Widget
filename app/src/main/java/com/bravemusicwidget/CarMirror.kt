package com.bravemusicwidget

import android.media.MediaMetadata
import android.media.session.PlaybackState
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.PlaybackStateCompat

/** Translates what Brave is playing into what the car screen shows. */
object CarMirror {
    private const val ALWAYS = PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or
        PlaybackStateCompat.ACTION_PLAY_PAUSE or PlaybackStateCompat.ACTION_PLAY_FROM_MEDIA_ID or
        PlaybackStateCompat.ACTION_PLAY_FROM_SEARCH

    fun metadata(state: PlayerState.Active, source: MediaMetadata?, unknownTitle: String): MediaMetadataCompat =
        MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, state.title ?: unknownTitle)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, state.artist)
            .putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, state.art)
            .putLong(
                MediaMetadataCompat.METADATA_KEY_DURATION,
                source?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.takeIf { it > 0 } ?: -1L,
            )
            .build()

    fun playback(state: PlayerState.Active, source: PlaybackState?): PlaybackStateCompat {
        var actions = ALWAYS
        if (state.canPrevious) actions = actions or PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS
        if (state.canNext) actions = actions or PlaybackStateCompat.ACTION_SKIP_TO_NEXT
        if ((source?.actions ?: 0L) and PlaybackState.ACTION_SEEK_TO != 0L) {
            actions = actions or PlaybackStateCompat.ACTION_SEEK_TO
        }
        val builder = PlaybackStateCompat.Builder().setActions(actions)
        val now = if (state.isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED
        val position = source?.position ?: PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN
        val speed = if (state.isPlaying) source?.playbackSpeed ?: 1f else 0f
        // Keep Brave's own timestamp, so the car's progress bar matches the page.
        val measuredAt = source?.lastPositionUpdateTime?.takeIf { it > 0 }
        return if (measuredAt == null) builder.setState(now, position, speed).build()
        else builder.setState(now, position, speed, measuredAt).build()
    }

    /** Nothing to control. The message is shown only after the driver asks for something. */
    fun stopped(message: String?): PlaybackStateCompat {
        val builder = PlaybackStateCompat.Builder().setActions(ALWAYS)
        if (message == null) return builder.setState(PlaybackStateCompat.STATE_NONE, 0L, 0f).build()
        return builder.setState(PlaybackStateCompat.STATE_ERROR, 0L, 0f)
            .setErrorMessage(PlaybackStateCompat.ERROR_CODE_APP_ERROR, message).build()
    }
}
