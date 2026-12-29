package com.bravemusicwidget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle

class MusicWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_PLAY_PAUSE, ACTION_PREVIOUS, ACTION_NEXT -> control(context, intent.action!!)
            else -> super.onReceive(context, intent)
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = update(context, manager, ids)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        update(context, manager, intArrayOf(id))

    private fun control(context: Context, action: String) {
        val controller = BraveMedia.controller(context)
        EventLog.add(context, "tap: ${action.substringAfterLast('.')}")
        if (controller == null) {
            updateAll(context) // Brave stopped since the last draw.
            return
        }
        val transport = controller.transportControls
        when (action) {
            ACTION_PREVIOUS -> transport.skipToPrevious()
            ACTION_NEXT -> transport.skipToNext()
            else -> if (controller.playbackState.isPlaying()) BraveMedia.pause(controller) else transport.play()
        }
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "com.bravemusicwidget.PLAY_PAUSE"
        const val ACTION_PREVIOUS = "com.bravemusicwidget.PREVIOUS"
        const val ACTION_NEXT = "com.bravemusicwidget.NEXT"

        private var lastDrew: String? = null

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            update(context, manager, manager.getAppWidgetIds(ComponentName(context, MusicWidgetProvider::class.java)))
        }

        private fun update(context: Context, manager: AppWidgetManager, ids: IntArray) {
            if (ids.isEmpty()) return
            val controller = BraveMedia.controller(context)
            try {
                val state = BraveMedia.state(context, controller)
                val renderer = WidgetRenderer(context, state, controller?.sessionActivity)
                ids.forEach { manager.updateAppWidget(it, renderer.render(manager.getAppWidgetOptions(it))) }
                val drew = (state as? PlayerState.Active)?.let { "${it.title} playing=${it.isPlaying}" } ?: "$state"
                if (drew != lastDrew) {
                    lastDrew = drew
                    EventLog.add(context, "drew: $drew")
                }
            } catch (e: RuntimeException) {
                EventLog.add(context, "draw failed: $e at ${e.stackTrace.firstOrNull()}")
                throw e
            }
        }
    }
}
