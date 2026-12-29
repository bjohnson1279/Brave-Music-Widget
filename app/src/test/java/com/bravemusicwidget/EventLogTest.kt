package com.bravemusicwidget

import android.app.Application
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class EventLogTest {
    private val app: Application = RuntimeEnvironment.getApplication()

    @Test fun `keeps the newest events in order`() {
        repeat(EventLog.MAX_EVENTS + 5) { EventLog.add(app, "event $it") }
        val lines = EventLog.read(app).lines()
        assertEquals(EventLog.MAX_EVENTS, lines.size)
        assertTrue(lines.first().endsWith("event 5"))
        assertTrue(lines.last().endsWith("event ${EventLog.MAX_EVENTS + 4}"))
    }

    @Test fun `an event is always one line`() {
        EventLog.add(app, "a\nb")
        assertTrue(EventLog.read(app).endsWith("a b"))
    }

    @Test fun `names other players without saying what they play`() {
        val controller = MediaController(app, MediaSession(app, "x").sessionToken)
        shadowOf(controller).setPackageName("com.other.player")
        shadowOf(controller).setMetadata(
            android.media.MediaMetadata.Builder().putString(android.media.MediaMetadata.METADATA_KEY_TITLE, "Secret").build(),
        )
        shadowOf(controller).setPlaybackState(PlaybackState.Builder().setState(PlaybackState.STATE_PLAYING, 0, 1f).build())
        val text = EventLog.describe(listOf(controller))
        assertTrue(text.contains("com.other.player"))
        assertFalse(text.contains("Secret"))
    }
}
