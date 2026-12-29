package com.bravemusicwidget

import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Redraws the widget when Brave's playback changes. Android requires a notification
 * listener for access to media sessions; this one never reads what a notification says.
 *
 * Android 17 freezes listeners between notifications, and media session callbacks do not wake
 * them. Brave updates its media notification with every change, so that is what wakes this one.
 *
 * Android keeps a listener's notification filter for as long as the app is installed, whatever
 * later versions declare. Changing the filter in the manifest means renaming this class.
 */
class BraveListenerService : NotificationListenerService() {
    private val handler = Handler(Looper.getMainLooper())
    private val redraw = Runnable {
        MusicWidgetProvider.updateAll(this)
        CarMediaService.refresh()
    }
    private var lastLoggedTitle: String? = null
    private var lastLoggedState: Int? = null
    private var watched: List<MediaController> = emptyList()

    private val sessionsChanged =
        MediaSessionManager.OnActiveSessionsChangedListener {
            EventLog.add(this, "sessions changed: ${EventLog.describe(it.orEmpty())}")
            watch(it.orEmpty())
        }

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            if (state?.state != lastLoggedState) {
                lastLoggedState = state?.state
                EventLog.add(this@BraveListenerService, "playback: state=${state?.state}")
            }
            scheduleRedraw()
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            val title = metadata?.getText(MediaMetadata.METADATA_KEY_TITLE)?.toString()
            if (title != lastLoggedTitle) {
                lastLoggedTitle = title
                EventLog.add(this@BraveListenerService, "metadata: $title")
            }
            scheduleRedraw()
        }

        override fun onSessionDestroyed() {
            EventLog.add(this@BraveListenerService, "session destroyed")
            scheduleRedraw()
        }
    }

    override fun onListenerConnected() {
        EventLog.add(this, "listener connected")
        val manager = getSystemService(MediaSessionManager::class.java)
        val component = BraveMedia.listenerComponent(this)
        try {
            manager.removeOnActiveSessionsChangedListener(sessionsChanged)
            manager.addOnActiveSessionsChangedListener(sessionsChanged, component, handler)
            watch(manager.getActiveSessions(component))
        } catch (_: SecurityException) {
            scheduleRedraw() // Access was revoked while connecting.
        }
    }

    override fun onListenerDisconnected() {
        EventLog.add(this, "listener disconnected")
        stopWatching()
        scheduleRedraw()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = onNotification(sbn)

    override fun onNotificationRemoved(sbn: StatusBarNotification) = onNotification(sbn)

    private fun onNotification(sbn: StatusBarNotification) {
        if (sbn.packageName in BraveMedia.PACKAGES) scheduleRedraw()
    }

    override fun onDestroy() {
        stopWatching()
        handler.removeCallbacks(redraw)
        super.onDestroy()
    }

    private fun watch(sessions: List<MediaController>) {
        watched.forEach { it.unregisterCallback(callback) }
        watched = sessions.filter { it.packageName in BraveMedia.PACKAGES }
        watched.forEach { it.registerCallback(callback, handler) }
        scheduleRedraw()
    }

    private fun stopWatching() {
        getSystemService(MediaSessionManager::class.java).removeOnActiveSessionsChangedListener(sessionsChanged)
        watched.forEach { it.unregisterCallback(callback) }
        watched = emptyList()
    }

    /** A track change arrives as several callbacks at once; draw them together. */
    private fun scheduleRedraw() {
        handler.removeCallbacks(redraw)
        handler.postDelayed(redraw, 100)
    }
}
