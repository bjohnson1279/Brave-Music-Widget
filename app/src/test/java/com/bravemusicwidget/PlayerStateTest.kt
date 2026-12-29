package com.bravemusicwidget

import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PlayerStateTest {
    private fun playback(state: Int, actions: Long = 0) =
        PlaybackState.Builder().setState(state, 0, 1f).setActions(actions).build()

    @Test fun `reads track, artwork and supported actions`() {
        val art = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
        val metadata = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, "Song")
            .putString(MediaMetadata.METADATA_KEY_ARTIST, "Artist")
            .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art)
            .build()
        val state = PlayerState.from(metadata, playback(PlaybackState.STATE_PLAYING, PlaybackState.ACTION_SKIP_TO_NEXT))
        assertEquals("Song", state.title)
        assertEquals("Artist", state.artist)
        assertSame(art, state.art)
        assertTrue(state.isPlaying)
        assertTrue(state.canNext)
        assertFalse(state.canPrevious)
    }

    @Test fun `survives a session with nothing in it yet`() {
        val state = PlayerState.from(null, null)
        assertNull(state.title)
        assertNull(state.art)
        assertFalse(state.isPlaying)
        assertFalse(state.canNext)
    }

    @Test fun `blank text counts as missing`() {
        val metadata = MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, " ").build()
        assertNull(PlayerState.from(metadata, null).title)
    }

    @Test fun `buffering shows pause, paused shows play`() {
        assertTrue(playback(PlaybackState.STATE_BUFFERING).isPlaying())
        assertFalse(playback(PlaybackState.STATE_PAUSED).isPlaying())
    }
}
