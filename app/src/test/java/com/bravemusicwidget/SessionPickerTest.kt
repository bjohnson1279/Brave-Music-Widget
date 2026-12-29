package com.bravemusicwidget

import com.bravemusicwidget.SessionPicker.Session
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Lists are in the order Android gives them. */
class SessionPickerTest {
    private val picker = SessionPicker()
    private fun spotify(playing: Boolean, title: String? = "S1") = Session("spotify", title, playing)
    private fun youtube(playing: Boolean, title: String? = "Y1") = Session("youtube", title, playing)
    private fun pick(vararg sessions: Session) = picker.pick(sessions.toList())

    @Test fun `nothing to pick`() = assertNull(pick())

    @Test fun `a new track wins over a tab that still claims to be playing`() {
        assertEquals("spotify", pick(spotify(true)))
        assertEquals("youtube", pick(youtube(true), spotify(true)))
        assertEquals("youtube", pick(youtube(true), spotify(false)))
        assertEquals("youtube", pick(spotify(true), youtube(true)))
    }

    @Test fun `after pausing from the widget it stays on that tab`() {
        pick(spotify(true))
        pick(youtube(true), spotify(true))
        picker.pausedByUser("youtube")
        assertEquals("youtube", pick(spotify(true), youtube(false)))
        assertEquals("youtube", pick(spotify(true), youtube(true)))
    }

    @Test fun `after a pause, another tab takes over when it really starts`() {
        pick(spotify(false), youtube(true))
        picker.pausedByUser("youtube")
        assertEquals("youtube", pick(spotify(false), youtube(false)))
        assertEquals("spotify", pick(spotify(true), youtube(false)))
    }

    @Test fun `after a pause, a new track in another tab takes over`() {
        pick(spotify(true))
        pick(youtube(true), spotify(true))
        picker.pausedByUser("youtube")
        pick(spotify(true), youtube(false))
        assertEquals("spotify", pick(spotify(true, "S2"), youtube(false)))
    }

    @Test fun `going back to the first tab follows it, and pausing there stays there`() {
        pick(spotify(true))
        pick(youtube(true), spotify(false))
        assertEquals("spotify", pick(spotify(true), youtube(false)))
        assertEquals("spotify", pick(youtube(false), spotify(false)))
    }

    @Test fun `a closed tab is forgotten`() {
        pick(youtube(true))
        picker.pausedByUser("youtube")
        assertEquals("spotify", pick(spotify(false)))
    }

    @Test fun `with no history it trusts Android's order`() {
        assertEquals("youtube", pick(youtube(true), spotify(true)))
        assertEquals("spotify", SessionPicker().pick(listOf(spotify(false), youtube(false))))
    }

    @Test fun `a track with no title yet does not count as new`() {
        pick(spotify(true))
        assertEquals("spotify", pick(spotify(true), youtube(true, null)))
        assertEquals("youtube", pick(spotify(true), youtube(true)))
    }
}
