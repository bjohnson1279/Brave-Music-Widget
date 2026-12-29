package com.bravemusicwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import kotlin.math.min

/** Draws one [PlayerState]. [braveActivity] is Brave's own link to the playing tab, if it gives one. */
class WidgetRenderer(
    private val context: Context,
    private val state: PlayerState,
    private val braveActivity: PendingIntent? = null,
) {
    private val art: Bitmap? = (state as? PlayerState.Active)?.art?.let(::thumbnail)

    /** Launchers report portrait as min width x max height, and landscape the other way round. */
    fun render(options: Bundle): RemoteViews {
        val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, DEFAULT_WIDTH)
        val maxWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, minWidth)
        val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, DEFAULT_HEIGHT)
        val maxHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, minHeight)
        return RemoteViews(render(maxWidth, minHeight), render(minWidth, maxHeight))
    }

    /** Sizes in dp. */
    fun render(width: Int, height: Int): RemoteViews {
        val textScale = context.resources.configuration.fontScale.coerceAtLeast(1f)
        val layout = when {
            height < 120 * textScale -> R.layout.widget_compact
            height < 220 -> R.layout.widget_standard
            else -> R.layout.widget_large
        }
        val views = RemoteViews(context.packageName, layout)
        when (state) {
            is PlayerState.Active -> bindActive(views, state)
            PlayerState.Idle -> bindMessage(
                views, R.string.idle_title, R.string.idle_text, R.string.open_brave, openBrave(),
            )
            PlayerState.NeedsAccess -> bindMessage(
                views, R.string.access_title, R.string.access_text, R.string.set_up, openSetup(),
            )
            PlayerState.BraveMissing -> bindMessage(
                views, R.string.missing_title, R.string.missing_text, null, openSetup(),
            )
        }
        // Narrow widgets give up artwork first, then the previous button.
        if (layout != R.layout.widget_large) {
            views.setViewVisibility(R.id.art, if (width < 280) View.GONE else View.VISIBLE)
        }
        if (layout == R.layout.widget_compact) {
            views.setViewVisibility(R.id.previous, if (width < 230) View.GONE else View.VISIBLE)
        }
        return views
    }

    private fun bindActive(views: RemoteViews, state: PlayerState.Active) {
        views.setTextViewText(R.id.title, state.title ?: context.getString(R.string.unknown_title))
        views.setTextViewText(R.id.subtitle, state.artist ?: context.getString(R.string.brave))
        views.setViewVisibility(R.id.controls, View.VISIBLE)
        views.setViewVisibility(R.id.message_action, View.GONE)

        if (art != null) views.setImageViewBitmap(R.id.art, art)
        else views.setImageViewResource(R.id.art, R.drawable.art_placeholder)

        views.setImageViewResource(R.id.play_pause, if (state.isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
        views.setContentDescription(
            R.id.play_pause, context.getString(if (state.isPlaying) R.string.pause else R.string.play),
        )
        views.setOnClickPendingIntent(R.id.play_pause, broadcast(MusicWidgetProvider.ACTION_PLAY_PAUSE))
        bindSkip(views, R.id.previous, state.canPrevious, MusicWidgetProvider.ACTION_PREVIOUS)
        bindSkip(views, R.id.next, state.canNext, MusicWidgetProvider.ACTION_NEXT)
        bindOpen(views, openBrave())
    }

    private fun bindSkip(views: RemoteViews, id: Int, enabled: Boolean, action: String) {
        views.setBoolean(id, "setEnabled", enabled)
        views.setInt(id, "setImageAlpha", if (enabled) 255 else DISABLED_ALPHA)
        views.setOnClickPendingIntent(id, broadcast(action))
    }

    private fun bindMessage(views: RemoteViews, title: Int, text: Int, button: Int?, intent: PendingIntent) {
        views.setTextViewText(R.id.title, context.getString(title))
        views.setTextViewText(R.id.subtitle, context.getString(text))
        views.setImageViewResource(R.id.art, R.drawable.art_placeholder)
        views.setViewVisibility(R.id.controls, View.GONE)
        views.setViewVisibility(R.id.message_action, if (button == null) View.GONE else View.VISIBLE)
        if (button != null) views.setTextViewText(R.id.message_action, context.getString(button))
        views.setOnClickPendingIntent(R.id.message_action, intent)
        bindOpen(views, intent)
    }

    private fun bindOpen(views: RemoteViews, intent: PendingIntent) {
        views.setOnClickPendingIntent(R.id.art, intent)
        views.setOnClickPendingIntent(R.id.text, intent)
    }

    private fun openBrave(): PendingIntent =
        braveActivity ?: BraveMedia.launchIntent(context)?.let { activity(1, it) } ?: openSetup()

    private fun openSetup() = activity(0, Intent(context, SetupActivity::class.java))

    private fun activity(requestCode: Int, intent: Intent) =
        PendingIntent.getActivity(context, requestCode, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), FLAGS)

    private fun broadcast(action: String) =
        PendingIntent.getBroadcast(context, 0, Intent(context, MusicWidgetProvider::class.java).setAction(action), FLAGS)

    companion object {
        const val MAX_ART_PX = 400
        private const val DISABLED_ALPHA = 80
        private const val DEFAULT_WIDTH = 250
        private const val DEFAULT_HEIGHT = 110
        private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        /** A rounded square, small enough that Android accepts it in a widget update. */
        fun thumbnail(source: Bitmap): Bitmap {
            val side = min(source.width, source.height)
            val size = min(side, MAX_ART_PX)
            val left = (source.width - side) / 2
            val top = (source.height - side) / 2
            val square = Bitmap.createBitmap(source, left, top, side, side)
            val scaled = Bitmap.createScaledBitmap(square, size, size, true)
            val result = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            }
            val radius = size / 8f
            Canvas(result).drawRoundRect(0f, 0f, size.toFloat(), size.toFloat(), radius, radius, paint)
            return result
        }
    }
}
