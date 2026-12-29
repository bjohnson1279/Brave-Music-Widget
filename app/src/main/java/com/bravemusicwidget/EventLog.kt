package com.bravemusicwidget

import android.annotation.SuppressLint
import android.content.Context
import android.media.session.MediaController
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A short history for troubleshooting. It stays on the phone unless the user copies it. */
object EventLog {
    const val MAX_EVENTS = 200
    private const val KEY = "events"

    private fun prefs(context: Context) = context.getSharedPreferences("event_log", Context.MODE_PRIVATE)

    /** Saved at once, so the last event survives a crash. */
    @SuppressLint("ApplySharedPref")
    @Synchronized
    fun add(context: Context, event: String) {
        val time = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
        val lines = read(context).lines().filter(String::isNotEmpty) + "$time ${event.replace('\n', ' ')}"
        prefs(context).edit().putString(KEY, lines.takeLast(MAX_EVENTS).joinToString("\n")).commit()
    }

    fun read(context: Context): String = prefs(context).getString(KEY, "").orEmpty()

    /** Track names are included for Brave only. */
    fun describe(controllers: List<MediaController>): String =
        if (controllers.isEmpty()) "none" else controllers.joinToString("; ") { controller ->
            val playback = controller.playbackState
            val id = Integer.toHexString(controller.sessionToken.hashCode())
            val base = "${controller.packageName}#$id state=${playback?.state}"
            if (controller.packageName !in BraveMedia.PACKAGES) base
            else {
                val art = PlayerState.from(controller.metadata, playback).art
                "$base actions=${playback?.actions} title=${PlayerState.from(controller.metadata, playback).title}" +
                    " art=${art?.let { "${it.width}x${it.height} ${it.config}" }}"
            }
        }
}
