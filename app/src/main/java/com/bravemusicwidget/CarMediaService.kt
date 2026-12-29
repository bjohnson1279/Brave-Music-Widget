package com.bravemusicwidget

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.media.session.MediaController
import android.os.Bundle
import android.support.v4.media.MediaBrowserCompat.MediaItem
import android.support.v4.media.MediaDescriptionCompat
import android.support.v4.media.session.MediaSessionCompat
import androidx.media.MediaBrowserServiceCompat

/**
 * Lets Android Auto show and control what Brave is playing. It plays nothing itself: Brave keeps
 * making the sound. It exists only while a car or assistant is connected.
 */
class CarMediaService : MediaBrowserServiceCompat() {
    private lateinit var session: MediaSessionCompat
    private var shownItem: Pair<String, String>? = null

    override fun onCreate() {
        super.onCreate()
        session = MediaSessionCompat(this, "BraveMirror").apply {
            setCallback(Commands())
            isActive = true
        }
        sessionToken = session.sessionToken
        running = this
        refresh()
    }

    override fun onDestroy() {
        running = null
        session.isActive = false
        session.release()
        super.onDestroy()
    }

    override fun onGetRoot(clientPackageName: String, clientUid: Int, rootHints: Bundle?): BrowserRoot? {
        val trusted = isTrusted(this, clientPackageName, clientUid)
        EventLog.add(this, "car: $clientPackageName ${if (trusted) "connected" else "refused"}")
        return if (trusted) BrowserRoot(ROOT, null) else null
    }

    override fun onLoadChildren(parentId: String, result: Result<MutableList<MediaItem>>) {
        if (parentId != ROOT) return result.sendResult(mutableListOf())
        val (title, subtitle) = item()
        val description = MediaDescriptionCompat.Builder().setMediaId(NOW).setTitle(title).setSubtitle(subtitle).build()
        result.sendResult(mutableListOf(MediaItem(description, MediaItem.FLAG_PLAYABLE)))
    }

    private fun item(): Pair<String, String> =
        when (val state = BraveMedia.state(this, BraveMedia.controller(this))) {
            is PlayerState.Active ->
                (state.title ?: getString(R.string.unknown_title)) to (state.artist ?: getString(R.string.brave))
            PlayerState.NeedsAccess -> getString(R.string.access_title) to getString(R.string.car_access)
            else -> getString(R.string.idle_title) to getString(R.string.car_idle)
        }

    private fun refresh() {
        val controller = BraveMedia.controller(this)
        val state = BraveMedia.state(this, controller)
        if (state is PlayerState.Active) {
            session.setMetadata(CarMirror.metadata(state, controller?.metadata, getString(R.string.unknown_title)))
            session.setPlaybackState(CarMirror.playback(state, controller?.playbackState))
        } else {
            session.setMetadata(null)
            session.setPlaybackState(CarMirror.stopped(null))
        }
        val item = item()
        if (item != shownItem) {
            shownItem = item
            notifyChildrenChanged(ROOT)
        }
    }

    private inner class Commands : MediaSessionCompat.Callback() {
        override fun onPlay() = send("play") { it.transportControls.play() }
        override fun onPause() = send("pause") { BraveMedia.pause(it) }
        override fun onStop() = send("stop") { BraveMedia.pause(it) }
        override fun onSkipToNext() = send("next") { it.transportControls.skipToNext() }
        override fun onSkipToPrevious() = send("previous") { it.transportControls.skipToPrevious() }
        override fun onSeekTo(pos: Long) = send("seek") { it.transportControls.seekTo(pos) }

        // Brave offers no way to pick a song, so every request to play something resumes the page.
        override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) = onPlay()
        override fun onPlayFromSearch(query: String?, extras: Bundle?) = onPlay()

        private fun send(name: String, command: (MediaController) -> Unit) {
            val controller = BraveMedia.controller(this@CarMediaService)
            EventLog.add(this@CarMediaService, "car: $name${if (controller == null) ", but Brave has no player" else ""}")
            if (controller != null) return command(controller)
            session.setPlaybackState(CarMirror.stopped(item().second))
        }
    }

    companion object {
        private const val ROOT = "root"
        private const val NOW = "now"

        /** Android Auto and the assistants it uses. */
        private val CLIENTS = setOf(
            "com.google.android.projection.gearhead",
            "com.google.android.googlequicksearchbox",
            "com.google.android.carassistant",
        )

        private var running: CarMediaService? = null

        /** Call on the main thread when Brave's playback changes. */
        fun refresh() {
            running?.refresh()
        }

        /** Other apps must not learn what is playing, or control it, through this service. */
        fun isTrusted(context: Context, packageName: String, uid: Int): Boolean {
            val packages = context.packageManager
            if (packageName !in CLIENTS) return false
            return try {
                val app = packages.getApplicationInfo(packageName, 0)
                app.uid == uid && app.flags and ApplicationInfo.FLAG_SYSTEM != 0
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
        }
    }
}
