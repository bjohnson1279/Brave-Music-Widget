package com.bravemusicwidget

import android.app.Notification
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Looper
import android.os.Process
import android.service.notification.StatusBarNotification
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
class BraveListenerServiceTest {
    private val app = RuntimeEnvironment.getApplication()

    private fun redrawsAfterNotificationFrom(pkg: String): Boolean {
        val manager = AppWidgetManager.getInstance(app)
        val id = shadowOf(manager).createWidget(MusicWidgetProvider::class.java, R.layout.widget_standard)
        fun title() = shadowOf(manager).getViewFor(id).findViewById<TextView>(R.id.title)
        title().text = "stale"
        val service = Robolectric.buildService(BraveListenerService::class.java).create().get()
        @Suppress("DEPRECATION")
        service.onNotificationPosted(
            StatusBarNotification(pkg, pkg, 1, null, 1, 0, 0, Notification(), Process.myUserHandle(), 0L),
        )
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200))
        return title().text != "stale"
    }

    @Test fun `a Brave notification redraws the widget`() =
        assertEquals(true, redrawsAfterNotificationFrom("com.brave.browser"))

    @Test fun `other apps' notifications are ignored`() =
        assertEquals(false, redrawsAfterNotificationFrom("com.example.chat"))

    @Test fun `silent and ongoing notifications are let through to wake the listener`() {
        val info = app.packageManager.getServiceInfo(
            ComponentName(app, BraveListenerService::class.java), PackageManager.GET_META_DATA,
        )
        assertEquals("conversations|alerting", info.metaData.getString("android.service.notification.disabled_filter_types"))
    }
}
