package com.bravemusicwidget

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetRendererTest {
    private val app: Application = RuntimeEnvironment.getApplication()
    private val playing = PlayerState.Active("Song", "Artist", null, true, canPrevious = false, canNext = true)

    @Before fun setUp() = installBrave(app)

    private fun draw(state: PlayerState, width: Int = 320, height: Int = 130): View {
        val density = app.resources.displayMetrics.density
        val view = WidgetRenderer(app, state).render(width, height).apply(app, FrameLayout(app))
        val w = (width * density).toInt()
        val h = (height * density).toInt()
        view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, w, h)
        return view
    }

    private fun View.text(id: Int) = findViewById<TextView>(id).text.toString()
    private fun View.shown(id: Int) = findViewById<View>(id).visibility == View.VISIBLE

    @Test fun `shows the track and disables what the site lacks`() {
        val view = draw(playing)
        assertEquals("Song", view.text(R.id.title))
        assertEquals("Artist", view.text(R.id.subtitle))
        assertEquals("Pause", view.findViewById<View>(R.id.play_pause).contentDescription)
        assertFalse(view.findViewById<View>(R.id.previous).isEnabled)
        assertTrue(view.findViewById<View>(R.id.next).isEnabled)
        assertFalse(view.shown(R.id.message_action))
    }

    @Test fun `paused offers play, missing text has a fallback`() {
        val view = draw(PlayerState.Active(null, null, null, false, true, true))
        assertEquals("Play", view.findViewById<View>(R.id.play_pause).contentDescription)
        assertEquals("Playing in Brave", view.text(R.id.title))
    }

    @Test fun `tapping play sends the command to the widget`() {
        draw(playing).findViewById<View>(R.id.play_pause).performClick()
        assertEquals(MusicWidgetProvider.ACTION_PLAY_PAUSE, shadowOf(app).broadcastIntents.last().action)
    }

    @Test fun `idle hides the controls and opens Brave`() {
        val view = draw(PlayerState.Idle)
        assertFalse(view.shown(R.id.controls))
        view.findViewById<View>(R.id.message_action).performClick()
        assertEquals("com.brave.browser", shadowOf(app).nextStartedActivity.component?.packageName)
    }

    @Test fun `missing access opens setup`() {
        draw(PlayerState.NeedsAccess).findViewById<View>(R.id.message_action).performClick()
        assertEquals(Intent(app, SetupActivity::class.java).component, shadowOf(app).nextStartedActivity.component)
    }

    @Test fun `play and next stay inside the widget at every size`() {
        for (state in listOf(playing, PlayerState.Idle, PlayerState.NeedsAccess)) {
            for (width in listOf(180, 250, 320, 420)) for (height in listOf(56, 110, 119, 120, 219, 220, 420)) {
                val view = draw(state, width, height)
                for (id in listOf(R.id.play_pause, R.id.next, R.id.title, R.id.message_action)) {
                    val child = view.findViewById<View>(id)
                    if (!child.isShownWithin(view)) continue
                    assertTrue("$state $width x $height ${app.resources.getResourceEntryName(id)}", child.fitsInside(view))
                }
            }
        }
    }

    /** Checks every parent, since each one clips its children to its padding. */
    private fun View.fitsInside(root: View): Boolean {
        var v = this
        while (v !== root) {
            val p = v.parent as View
            if (v.width <= 0 || v.height <= 0 || v.left < p.paddingLeft || v.top < p.paddingTop ||
                v.right > p.width - p.paddingRight || v.bottom > p.height - p.paddingBottom
            ) return false
            v = p
        }
        return true
    }

    private fun View.isShownWithin(root: View): Boolean {
        var v: View = this
        while (v !== root) {
            if (v.visibility != View.VISIBLE) return false
            v = v.parent as View
        }
        return true
    }

    @Test fun `artwork becomes a small square`() {
        val wide = WidgetRenderer.thumbnail(Bitmap.createBitmap(2000, 1000, Bitmap.Config.ARGB_8888))
        assertEquals(WidgetRenderer.MAX_ART_PX, wide.width)
        assertEquals(WidgetRenderer.MAX_ART_PX, wide.height)
        assertEquals(1, WidgetRenderer.thumbnail(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)).width)
    }

    /** Writes pictures to app/build/widget-previews for a person to look at. */
    @Test fun `draws previews`() {
        val art = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888)
        Canvas(art).drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, 300f, 300f, 0xFF3366CC.toInt(), 0xFFEE8855.toInt(), Shader.TileMode.CLAMP) })
        val track = playing.copy(title = "A fairly long song title here", artist = "Some Artist", art = art)
        for (night in listOf("notnight", "night")) {
            RuntimeEnvironment.setQualifiers("+$night-xhdpi")
            for ((name, state) in mapOf("playing" to track, "idle" to PlayerState.Idle, "setup" to PlayerState.NeedsAccess)) {
                for ((w, h) in listOf(180 to 60, 340 to 60, 340 to 130, 250 to 130, 340 to 300)) {
                    val view = draw(state, w, h)
                    val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                    view.draw(Canvas(image))
                    val file = File("build/widget-previews/$night-$name-${w}x$h.png").apply { parentFile!!.mkdirs() }
                    file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    assertTrue(file.length() > 0)
                }
            }
        }
    }
}
