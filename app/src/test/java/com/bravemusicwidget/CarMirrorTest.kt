package com.bravemusicwidget

import android.media.MediaMetadata
import android.media.session.PlaybackState
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.PlaybackStateCompat
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CarMirrorTest {
    private fun brave(state: Int, actions: Long) =
        PlaybackState.Builder().setActions(actions).setState(state, 5_000, 1f, 1_234).build()

    private fun mirror(source: PlaybackState?) = CarMirror.playback(PlayerState.from(null, source), source)

    private fun has(state: PlaybackStateCompat, action: Long) = state.actions and action != 0L

    @Test fun `keeps Brave's position and the time it was measured`() {
        val car = mirror(brave(PlaybackState.STATE_PLAYING, 0))
        assertEquals(PlaybackStateCompat.STATE_PLAYING, car.state)
        assertEquals(5_000, car.position)
        assertEquals(1_234, car.lastPositionUpdateTime)
        assertEquals(1f, car.playbackSpeed)
    }

    @Test fun `a paused page does not advance`() {
        val car = mirror(brave(PlaybackState.STATE_PAUSED, 0))
        assertEquals(PlaybackStateCompat.STATE_PAUSED, car.state)
        assertEquals(0f, car.playbackSpeed)
    }

    @Test fun `offers only the skips the page offers`() {
        val car = mirror(brave(PlaybackState.STATE_PLAYING, PlaybackState.ACTION_SKIP_TO_NEXT))
        assertEquals(true, has(car, PlaybackStateCompat.ACTION_SKIP_TO_NEXT))
        assertEquals(false, has(car, PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS))
        assertEquals(false, has(car, PlaybackStateCompat.ACTION_SEEK_TO))
    }

    @Test fun `always offers what Android Auto requires`() {
        for (car in listOf(mirror(null), CarMirror.stopped(null), CarMirror.stopped("x"))) {
            assertEquals(true, has(car, PlaybackStateCompat.ACTION_PLAY))
            assertEquals(true, has(car, PlaybackStateCompat.ACTION_PLAY_FROM_MEDIA_ID))
            assertEquals(true, has(car, PlaybackStateCompat.ACTION_PLAY_FROM_SEARCH))
        }
    }

    @Test fun `copies the track, with a fallback title`() {
        val source = MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, "Song")
            .putString(MediaMetadata.METADATA_KEY_ARTIST, "Band").putLong(MediaMetadata.METADATA_KEY_DURATION, 9).build()
        val car = CarMirror.metadata(PlayerState.from(source, null), source, "?")
        assertEquals("Song", car.getString(MediaMetadataCompat.METADATA_KEY_TITLE))
        assertEquals("Band", car.getString(MediaMetadataCompat.METADATA_KEY_ARTIST))
        assertEquals(9, car.getLong(MediaMetadataCompat.METADATA_KEY_DURATION))
        assertEquals("?", CarMirror.metadata(PlayerState.from(null, null), null, "?").getString(MediaMetadataCompat.METADATA_KEY_TITLE))
    }
}
