package com.bravemusicwidget

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.session.MediaController
import android.media.session.MediaSessionManager

/** Finds Brave and its media session. */
object BraveMedia {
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

    /** Brave's session, preferring one that is playing if several channels are installed. */
    fun pick(controllers: List<MediaController>): MediaController? {
        val brave = controllers.filter { it.packageName in PACKAGES }
        return brave.firstOrNull { it.playbackState.isPlaying() } ?: brave.firstOrNull()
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
