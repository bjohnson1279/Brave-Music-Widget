package com.bravemusicwidget

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.view.View
import android.view.ViewGroup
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

    @Test fun `everything shown stays inside the widget at every size`() {
        for (scale in listOf(1f, 1.15f, 1.3f, 2f)) {
            RuntimeEnvironment.setFontScale(scale)
            val long = playing.copy(title = "A long song title that needs two lines")
            for (state in listOf(playing, long, PlayerState.Idle, PlayerState.NeedsAccess, PlayerState.BraveMissing)) {
                for (width in listOf(110, 130, 152, 180, 250, 269, 270, 322, 420)) {
                    for (height in listOf(56, 80, 84, 89, 90, 94, 100, 106, 130, 169, 170, 207, 218, 224, 319, 342, 420)) {
                        val view = draw(state, width, height)
                        for (id in listOf(R.id.art, R.id.title, R.id.subtitle, R.id.previous, R.id.play_pause, R.id.next, R.id.message_action)) {
                            val child = view.findViewById<View>(id)
                            if (!child.isShownWithin(view)) continue
                            val name = app.resources.getResourceEntryName(id)
                            assertTrue("$state $width x $height at $scale: $name", child.fitsInside(view))
                        }
                    }
                }
            }
        }
    }

    private fun View.boundsIn(root: View) = Rect(0, 0, width, height).also { (root as ViewGroup).offsetDescendantRectToMyCoords(this, it) }

    @Test fun `4x1 docks the artwork left, with text above the buttons, also with larger text`() {
        for (scale in listOf(1f, 1.15f, 1.3f)) {
            RuntimeEnvironment.setFontScale(scale)
            val view = draw(playing, 322, 106)
            val art = view.findViewById<View>(R.id.art).boundsIn(view)
            assertEquals(Rect(0, 0, art.right, view.height), art)
            val subtitle = view.findViewById<View>(R.id.subtitle).boundsIn(view)
            val controls = view.findViewById<View>(R.id.controls).boundsIn(view)
            assertTrue(subtitle.left >= art.right && controls.left >= art.right)
            assertTrue("text in the top half at $scale", subtitle.bottom <= view.height / 2)
            assertTrue("buttons in the bottom half at $scale", controls.top >= view.height / 2)
        }
    }

    @Test fun `4x2 puts square artwork beside the text and spreads the buttons below`() {
        val view = draw(playing, 322, 224)
        val half = view.height / 2
        assertEquals(Rect(0, 0, half, half), view.findViewById<View>(R.id.art).boundsIn(view))
        val title = view.findViewById<View>(R.id.title).boundsIn(view)
        assertTrue(title.left >= half && title.bottom <= half)
        val (previous, play, next) = listOf(R.id.previous, R.id.play_pause, R.id.next).map { view.findViewById<View>(it).boundsIn(view) }
        assertTrue(previous.top >= half)
        assertEquals("play is centred", view.width / 2f, play.exactCenterX(), 1f)
        assertTrue("previous is in the left third", previous.centerX() < view.width / 3)
        assertTrue("next is in the right third", next.centerX() > view.width * 2 / 3)
    }

    @Test fun `2x2 keeps the artwork low and leaves room for a two-line title and wide controls`() {
        for (scale in listOf(1f, 1.15f)) for (height in listOf(212, 224)) {
            RuntimeEnvironment.setFontScale(scale)
            val view = draw(playing.copy(title = "A long song title that needs two lines"), 152, height)
            val art = view.findViewById<View>(R.id.art).boundsIn(view)
            assertEquals(0, art.top)
            assertEquals(view.width, art.width())
            assertTrue("artwork is under half", art.height() < view.height * 0.45)
            val title = view.findViewById<TextView>(R.id.title)
            assertEquals(2, title.lineCount)
            assertTrue(title.fitsInside(view) && title.boundsIn(view).top >= art.bottom)
            assertTrue(view.findViewById<View>(R.id.subtitle).fitsInside(view))
            assertTrue(view.findViewById<View>(R.id.controls).width > view.width * 0.8)
        }
    }

    @Test fun `4x2 leaves no lone word on a second line`() {
        RuntimeEnvironment.setFontScale(1.15f)
        fun title(text: String) = draw(playing.copy(title = text), 322, 224).findViewById<TextView>(R.id.title)
        assertEquals(1, title("You're Gonna Get It").lineCount)
        val long = title("You're Gonna Get It All Night Long")
        assertEquals(2, long.lineCount)
        val (first, second) = listOf(0, 1).map { long.layout.getLineWidth(it) }
        assertTrue("lines are balanced: $first, $second", second > first / 2)
        assertTrue(title("Song").textSize > title("You're Gonna Get It").textSize)
    }

    @Test fun `3x2 keeps the larger artwork above one line of title`() {
        RuntimeEnvironment.setFontScale(1.15f)
        val view = draw(playing.copy(title = "You're Gonna Get It"), 238, 224)
        assertTrue(view.findViewById<View>(R.id.art).height > view.height / 2)
        assertEquals(1, view.findViewById<TextView>(R.id.title).lineCount)
    }

    @Test fun `2x1 fits a middling title without cutting it off`() {
        RuntimeEnvironment.setQualifiers("+xxhdpi")
        RuntimeEnvironment.setFontScale(1.15f)
        val title = draw(playing.copy(title = "You're Gonna Get It"), 152, 106).findViewById<TextView>(R.id.title)
        assertEquals(0, title.layout.getEllipsisCount(0))
    }

    @Test fun `all three buttons and the title show at every usual size`() {
        RuntimeEnvironment.setFontScale(1.15f)
        for ((w, h) in listOf(322 to 224, 322 to 106, 238 to 224, 152 to 224, 152 to 106, 152 to 100)) {
            val view = draw(playing, w, h)
            for (id in listOf(R.id.title, R.id.previous, R.id.play_pause, R.id.next)) assertTrue("$w x $h", view.findViewById<View>(id).isShownWithin(view))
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

    @Test fun `artwork is cropped to shape and kept small`() {
        val source = Bitmap.createBitmap(2000, 1000, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val art = WidgetRenderer.crop(source, 500, 1000, WidgetRenderer.Edge.START, 100f)
        assertEquals(WidgetRenderer.MAX_ART_PX, art.height)
        assertEquals(WidgetRenderer.MAX_ART_PX / 2, art.width)
        assertEquals("rounded at the widget's edge", 0, art.getPixel(0, 0))
        assertEquals("square on the inside", Color.RED, art.getPixel(art.width - 1, 0))
        assertEquals(1, WidgetRenderer.crop(source, 1, 1, WidgetRenderer.Edge.TOP, 0f).width)
    }

    @Test fun `two artworks fit Android's limit on a small screen`() {
        val source = Bitmap.createBitmap(3000, 3000, Bitmap.Config.ARGB_8888)
        val art = WidgetRenderer.crop(source, 3000, 3000, WidgetRenderer.Edge.TOP, 24f)
        assertTrue(2 * art.byteCount <= 6 * 480 * 800)
    }

    /** Writes pictures to app/build/widget-previews for a person to look at. */
    @Test fun `draws previews`() {
        val art = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888)
        Canvas(art).drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, 300f, 300f, 0xFF3366CC.toInt(), 0xFFEE8855.toInt(), Shader.TileMode.CLAMP) })
        val track = playing.copy(title = "You're Gonna Get It", artist = "311", art = art)
        RuntimeEnvironment.setFontScale(1.15f)
        for (night in listOf("notnight", "night")) {
            RuntimeEnvironment.setQualifiers("+$night-xhdpi")
            for ((name, state) in mapOf("playing" to track, "idle" to PlayerState.Idle, "setup" to PlayerState.NeedsAccess)) {
                for ((w, h) in listOf(322 to 224, 322 to 106, 152 to 224, 152 to 106, 340 to 60, 180 to 60, 322 to 342, 238 to 224)) {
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
