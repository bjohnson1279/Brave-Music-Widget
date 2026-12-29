package com.bravemusicwidget

import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class BraveMediaTest {
    private val app: Application = RuntimeEnvironment.getApplication()

    @Before fun grantAccess() = setAccess(true)

    private fun setAccess(granted: Boolean) =
        shadowOf(app.getSystemService(NotificationManager::class.java))
            .setNotificationListenerAccessGranted(BraveMedia.listenerComponent(app), granted)

    private fun controller(packageName: String, state: Int = PlaybackState.STATE_PAUSED): MediaController {
        val controller = MediaController(app, MediaSession(app, packageName).sessionToken)
        shadowOf(controller).setPackageName(packageName)
        shadowOf(controller).setPlaybackState(PlaybackState.Builder().setState(state, 0, 1f).build())
        return controller
    }

    @Test fun `ignores other players even when they are playing`() {
        val spotify = controller("com.spotify.music", PlaybackState.STATE_PLAYING)
        val brave = controller("com.brave.browser")
        assertSame(brave, BraveMedia.pick(listOf(spotify, brave)))
        assertNull(BraveMedia.pick(listOf(spotify)))
    }

    @Test fun `prefers the Brave channel that is playing`() {
        val stable = controller("com.brave.browser")
        val beta = controller("com.brave.browser_beta", PlaybackState.STATE_PLAYING)
        assertSame(beta, BraveMedia.pick(listOf(stable, beta)))
    }

    @Test fun `without access there is no controller and setup is asked for`() {
        shadowOf(app.getSystemService(MediaSessionManager::class.java)).addController(controller("com.brave.browser"))
        setAccess(false)
        assertNull(BraveMedia.controller(app))
        assertEquals(PlayerState.NeedsAccess, BraveMedia.state(app, null))
    }

    @Test fun `says when Brave is not installed`() {
        assertEquals(PlayerState.BraveMissing, BraveMedia.state(app, null))
    }

    @Test fun `idle when Brave is installed but silent`() {
        installBrave(app)
        assertEquals(PlayerState.Idle, BraveMedia.state(app, null))
    }
}

fun installBrave(app: Application) {
    val component = android.content.ComponentName("com.brave.browser", "Main")
    shadowOf(app.packageManager).apply {
        addActivityIfNotPresent(component)
        addIntentFilterForActivity(
            component,
            android.content.IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) },
        )
    }
}
