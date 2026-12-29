package com.bravemusicwidget

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.session.MediaController
import android.media.session.MediaSessionManager

/** Finds Brave and its media session. */
object BraveMedia {
    private val picker = SessionPicker()

    val PACKAGES = listOf("com.brave.browser", "com.brave.browser_beta", "com.brave.browser_nightly")

    fun listenerComponent(context: Context) = ComponentName(context, MediaListenerService::class.java)

    fun hasAccess(context: Context): Boolean =
        context.getSystemService(NotificationManager::class.java)
            .isNotificationListenerAccessGranted(listenerComponent(context))

    fun controller(context: Context): MediaController? = pick(sessions(context))

    /** Every app's active sessions, in Android's order of priority. */
    fun sessions(context: Context): List<MediaController> {
        if (!hasAccess(context)) return emptyList()
        return try {
            context.getSystemService(MediaSessionManager::class.java).getActiveSessions(listenerComponent(context))
        } catch (_: SecurityException) {
            emptyList() // Access was revoked between the check and the call.
        }
    }

    /** The Brave tab to show and control. */
    fun pick(controllers: List<MediaController>): MediaController? {
        val brave = controllers.filter { it.packageName in PACKAGES }
        val key = picker.pick(
            brave.map {
                val state = PlayerState.from(it.metadata, it.playbackState)
                SessionPicker.Session(it.sessionToken, state.title, state.isPlaying)
            },
        )
        return brave.firstOrNull { it.sessionToken == key }
    }

    /** Pauses, and keeps the widget on this tab so that the next tap resumes it. */
    fun pause(controller: MediaController) {
        picker.pausedByUser(controller.sessionToken)
        controller.transportControls.pause()
    }

    fun launchIntent(context: Context): Intent? =
        PACKAGES.firstNotNullOfOrNull { context.packageManager.getLaunchIntentForPackage(it) }

    fun state(context: Context, controller: MediaController?): PlayerState = when {
        !hasAccess(context) -> PlayerState.NeedsAccess
        controller != null -> PlayerState.from(controller.metadata, controller.playbackState)
        launchIntent(context) == null -> PlayerState.BraveMissing
        else -> PlayerState.Idle
    }
}
