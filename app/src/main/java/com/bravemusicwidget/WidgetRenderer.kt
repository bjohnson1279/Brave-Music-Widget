package com.bravemusicwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import kotlin.math.max
import kotlin.math.min

/** Draws one [PlayerState]. [braveActivity] is Brave's own link to the playing tab, if it gives one. */
class WidgetRenderer(
    private val context: Context,
    private val state: PlayerState,
    private val braveActivity: PendingIntent? = null,
) {
    private val art: Bitmap? = (state as? PlayerState.Active)?.art
    private val density = context.resources.displayMetrics.density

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
        val sideArt = minOf(height, (width * SIDE_ART_SHARE).toInt(), width - MIN_SIDE_CONTENT)
        val layout = when {
            // Artwork on top is dropped when low, which leaves the text over the buttons.
            width < MIN_SIDE_WIDTH || height > width * 0.9f ->
                when {
                    height < 58 + 22 * textScale -> R.layout.widget_strip
                    // Two columns: tall enough for a two-line title, not so tall that it leaves a hole.
                    width < MAX_STACK_WIDTH && height < 320 && height * (1 - STACK_ART_SHARE) >= 58 + 62 * textScale ->
                        R.layout.widget_stack
                    else -> R.layout.widget_tall
                }
            // Two halves, one for the buttons and one for two lines of text.
            height < max(90f, 81 * textScale) -> R.layout.widget_strip
            height >= 170 * textScale -> R.layout.widget_split
            else -> R.layout.widget_side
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
        when (layout) {
            R.layout.widget_strip -> {
                bindArt(views, if (width - height < 220 * textScale) 0 else height, height, Edge.START)
                hideIf(views, R.id.previous, width < 230)
                hideIf(views, R.id.next, width < 170)
                hideIf(views, R.id.message_action, width < 230)
            }
            R.layout.widget_stack -> {
                bindArt(views, width, (height * STACK_ART_SHARE).toInt(), Edge.TOP)
                hideIf(views, R.id.previous, width < 140)
            }
            R.layout.widget_tall -> {
                // Low and narrow, such as 2x1: the title and all the buttons matter more than the artist.
                hideIf(views, R.id.subtitle, height < 58 + 41 * textScale)
                fitTitle(views, width - 24, 16 downTo 12)
                bindArt(views, width, (height - 58 - 42 * textScale).toInt(), Edge.TOP)
                hideIf(views, R.id.previous, width < 140)
            }
            R.layout.widget_split -> {
                bindArt(views, height / 2, height / 2, Edge.TOP_START)
                views.setInt(R.id.art, "setMaxWidth", (height / 2 * density).toInt())
                fitTitle(views, width - height / 2 - 32, 20 downTo 16)
            }
            else -> {
                bindArt(views, sideArt, height, Edge.START)
                views.setInt(R.id.art, "setMaxWidth", (sideArt * density).toInt())
            }
        }
        return views
    }

    /** Shrinks a title that almost fits on one line, so that no single word is cut off or left on a second. */
    private fun fitTitle(views: RemoteViews, width: Int, sizes: IntProgression) {
        val title = when (state) {
            is PlayerState.Active -> state.title ?: context.getString(R.string.unknown_title)
            PlayerState.Idle -> context.getString(R.string.idle_title)
            PlayerState.NeedsAccess -> context.getString(R.string.access_title)
            PlayerState.BraveMissing -> context.getString(R.string.missing_title)
        }
        val paint = Paint().apply { typeface = Typeface.DEFAULT_BOLD }
        val size = sizes.firstOrNull { sp ->
            paint.textSize =
                TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp.toFloat(), context.resources.displayMetrics)
            paint.measureText(title) <= (width - 2) * density
        }
        views.setTextViewTextSize(R.id.title, TypedValue.COMPLEX_UNIT_SP, (size ?: sizes.first).toFloat())
    }

    private fun hideIf(views: RemoteViews, id: Int, hide: Boolean) {
        if (hide) views.setViewVisibility(id, View.GONE)
    }

    /** Artwork touches the widget's edge, so it carries the widget's rounded corners there. */
    private fun bindArt(views: RemoteViews, width: Int, height: Int, edge: Edge) {
        val visible = width >= MIN_ART && height >= MIN_ART
        views.setViewVisibility(R.id.art, if (visible) View.VISIBLE else View.GONE)
        if (!visible) return
        val rtl = context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val corners = if (rtl) edge.mirrored() else edge
        val radius = context.resources.getDimension(R.dimen.widget_radius)
        val source = art ?: placeholder()
        views.setImageViewBitmap(
            R.id.art, crop(source, (width * density).toInt(), (height * density).toInt(), corners, radius),
        )
    }

    private fun placeholder(): Bitmap {
        val size = (160 * density).toInt()
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(context.getColor(R.color.widget_art_background))
        context.getDrawable(R.drawable.art_note)!!.run {
            val inset = size / 3
            setBounds(inset, inset, size - inset, size - inset)
            draw(canvas)
        }
        return bitmap
    }

    /** Where artwork touches the widget's outline, and so which of its corners are round. */
    enum class Edge(val topLeft: Boolean, val topRight: Boolean, val bottomRight: Boolean, val bottomLeft: Boolean) {
        START(true, false, false, true),
        END(false, true, true, false),
        TOP(true, true, false, false),
        TOP_START(true, false, false, false),
        TOP_END(false, true, false, false);

        fun mirrored() = when (this) {
            START -> END
            END -> START
            TOP -> TOP
            TOP_START -> TOP_END
            TOP_END -> TOP_START
        }
    }

    private fun bindActive(views: RemoteViews, state: PlayerState.Active) {
        views.setTextViewText(R.id.title, state.title ?: context.getString(R.string.unknown_title))
        views.setTextViewText(R.id.subtitle, state.artist ?: context.getString(R.string.brave))
        views.setViewVisibility(R.id.controls, View.VISIBLE)
        views.setViewVisibility(R.id.message_action, View.GONE)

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
        /**
         * Android refuses a widget whose pictures take more than 6 bytes per screen pixel, and an
         * update holds two: portrait and landscape. This fits a 480 x 800 screen.
         */
        const val MAX_ART_PX = 500
        private const val SIDE_ART_SHARE = 0.44f
        /** Matches the weights in widget_stack.xml. */
        private const val STACK_ART_SHARE = 0.38f
        private const val MAX_STACK_WIDTH = 200
        private const val MIN_SIDE_WIDTH = 270
        private const val MIN_SIDE_CONTENT = 160
        private const val MIN_ART = 48
        private const val DISABLED_ALPHA = 80
        private const val DEFAULT_WIDTH = 250
        private const val DEFAULT_HEIGHT = 110
        private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        /**
         * The middle of [source] in the shape [width] x [height], rounded where it meets the
         * widget's corners, and small enough that Android accepts it in a widget update.
         */
        fun crop(source: Bitmap, width: Int, height: Int, edge: Edge, radius: Float): Bitmap {
            val limit = min(1f, MAX_ART_PX / max(width, height).toFloat())
            val w = max(1, (width * limit).toInt())
            val h = max(1, (height * limit).toInt())
            val fill = max(w / source.width.toFloat(), h / source.height.toFloat())
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                    setLocalMatrix(
                        Matrix().apply {
                            setScale(fill, fill)
                            postTranslate((w - source.width * fill) / 2, (h - source.height * fill) / 2)
                        },
                    )
                }
            }
            val r = radius * limit
            fun corner(rounded: Boolean) = if (rounded) r else 0f
            val topLeft = corner(edge.topLeft)
            val topRight = corner(edge.topRight)
            val bottomRight = corner(edge.bottomRight)
            val bottomLeft = corner(edge.bottomLeft)
            val shape = Path().apply {
                addRoundRect(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    floatArrayOf(
                        topLeft, topLeft, topRight, topRight, bottomRight, bottomRight, bottomLeft, bottomLeft,
                    ),
                    Path.Direction.CW,
                )
            }
            return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { Canvas(it).drawPath(shape, paint) }
        }
    }
}
