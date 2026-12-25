package com.au12.graphti

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.au12.graphti.core.CalcKey
import com.au12.graphti.core.GraphArea
import com.au12.graphti.core.GraphView
import com.au12.graphti.core.GraphWindow
import com.au12.graphti.core.LcdFrame
import com.au12.graphti.core.LcdSource
import com.au12.graphti.core.LcdStyle
import com.au12.graphti.core.NativeCore
import com.au12.graphti.theme.OneHanded
import com.au12.graphti.theme.Theme
import com.au12.graphti.theme.ThemeJson
import com.au12.graphti.ui.CalculatorLayout
import com.au12.graphti.ui.Faceplate
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

/** A calculator whose graph is nothing but its axes, redrawn when the test says so. */
class AxesScreen(val area: GraphArea = GraphArea.FULL, start: GraphWindow = GraphWindow(-10.0, 10.0, -10.0, 10.0)) : LcdSource {
    var window = start; private set
    var tickets = 0L; private set
    val asks = ArrayList<Pair<GraphWindow, Boolean>>()
    override val frame = MutableStateFlow(picture(0))
    override fun showGraph(window: GraphWindow, final: Boolean): Long { asks += window to final; return ++tickets }

    /** The calculator finishes drawing the last thing it was asked for. */
    fun redraw() { asks.lastOrNull()?.let { window = it.first }; frame.value = picture(tickets) }
    fun openMenu() { frame.value = LcdFrame(ByteArray(NativeCore.LCD_W * NativeCore.LCD_H) { if (it / 96 % 8 == 3) 208.toByte() else 0 }, answered = tickets) }

    private fun picture(answered: Long): LcdFrame {
        val dots = ByteArray(NativeCore.LCD_W * NativeCore.LCD_H)
        val col = (window.dotX(0.0, area) - 0.5).roundToInt(); val row = (window.dotY(0.0, area) - 0.5).roundToInt()
        for (y in area.top until area.top + area.height) for (x in area.left until area.left + area.width) if (x == col || y == row) dots[y * NativeCore.LCD_W + x] = 208.toByte()
        return LcdFrame(dots, graph = GraphView(window, area), answered = answered)
    }
}

/** One phone, tablet or window: its size in dp, its density, and what the system keeps for itself (in dp: left, top, right, bottom). */
data class Screen(val name: String, val w: Int, val h: Int, val dpi: Int, val insets: List<Int> = listOf(0, 0, 0, 0), val hand: OneHanded = OneHanded.OFF)

/**
 * Graph touch on every shape of screen, through the app's own layout and with real touch events. Where the graph is
 * comes from the pixels that were drawn, not from the code that drew them, so this can't agree with itself by mistake.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = android.app.Application::class)
class AnyScreenTest {
    @get:Rule val rule = createEmptyComposeRule()

    /** Two whole-pixel roundings (where the dots are, how far the picture moved) and the measuring: a tenth of a millimetre. */
    private val PIXELS = 1.6f
    private val GLASS = 0xB7 + 0xC2 + 0xA8

    private val bars = listOf(0, 32, 0, 24); private val buttons = listOf(0, 24, 0, 48)
    private val screens = listOf(
        // Phones upright, small and old to large and new, at the densities they come with.
        Screen("3.2 inch, 2010", 320, 480, 160, listOf(0, 25, 0, 0)), Screen("4 inch hdpi", 320, 533, 240, buttons), Screen("4.7 inch 720p", 360, 640, 320, buttons),
        Screen("5 inch 1080p", 360, 640, 480, buttons), Screen("5.5 inch 1440p", 360, 640, 640, buttons), Screen("Galaxy A 720p", 360, 800, 320, buttons),
        Screen("Galaxy S 1080p", 360, 780, 480, bars), Screen("Pixel 1080p", 411, 914, 420, bars), Screen("Pixel Pro 1344p", 448, 997, 480, bars),
        Screen("Galaxy S24 Ultra 1080p", 384, 832, 450, bars), Screen("Galaxy S24 Ultra 1440p", 384, 832, 600, bars), Screen("the same, larger display size", 320, 693, 540, bars),
        Screen("the same, smaller display size", 432, 936, 400, bars), Screen("Xperia 21:9", 411, 960, 420, bars), Screen("Xperia 4K", 411, 960, 640, bars),
        Screen("Xiaomi 1220p", 393, 873, 497, bars), Screen("odd density 1", 387, 859, 356, bars), Screen("odd density 2", 401, 877, 523, bars), Screen("tvdpi", 400, 753, 213, bars),
        Screen("phone with a chin", 360, 740, 480, listOf(0, 48, 0, 96)),
        // Folding phones.
        Screen("Fold, outside", 344, 882, 420, bars), Screen("Fold, inside", 690, 829, 420, bars), Screen("Flip, outside", 384, 340, 420, listOf(0, 0, 64, 0)), Screen("Pixel Fold, inside", 852, 883, 390, bars),
        // On its side, with the camera at one end or the other.
        Screen("sideways S24 Ultra", 832, 384, 450, listOf(37, 0, 24, 0)), Screen("sideways, camera right", 832, 384, 450, listOf(0, 0, 37, 21)), Screen("sideways 720p", 640, 360, 320, listOf(0, 24, 48, 0)),
        Screen("sideways 21:9", 960, 411, 420, listOf(40, 0, 40, 21)), Screen("sideways, small", 480, 320, 160, listOf(0, 25, 0, 0)),
        // Part of a screen.
        Screen("split screen, top half", 384, 400, 450, listOf(0, 32, 0, 0)), Screen("split screen, a third", 384, 270, 450), Screen("split screen, sideways", 400, 384, 450), Screen("pop-up window", 250, 420, 450), Screen("sliver", 220, 700, 420), Screen("tiny", 220, 220, 320),
        // One-handed.
        Screen("one-handed, left", 384, 832, 450, bars, OneHanded.LEFT), Screen("one-handed, right", 411, 914, 420, bars, OneHanded.RIGHT),
        // Tablets.
        Screen("7 inch", 600, 960, 213, bars), Screen("10 inch upright", 800, 1280, 240, bars), Screen("10 inch sideways", 1280, 800, 240, bars), Screen("Galaxy Tab Ultra", 1480, 924, 280, bars),
    )

    // ---------- helpers

    private fun theme(id: String) = ThemeJson.decode(ApplicationProvider.getApplicationContext<android.app.Application>().assets.open("themes/$id.json").bufferedReader().use { it.readText() })

    private inner class Phone(val scenario: ActivityScenario<ComponentActivity>, val lcd: AxesScreen) {
        /** The glass of the calculator's screen, as last seen by [crossing]. */
        var glass = android.graphics.Rect()
        val pressed = ArrayList<CalcKey>(); val released = ArrayList<CalcKey>(); var doubleTaps = 0; var layout = ""
        val root get() = rule.onRoot()
        val density get() = RuntimeEnvironment.getApplication().resources.displayMetrics.density
        fun touch(block: TouchInjectionScope.() -> Unit) { root.performTouchInput(block); rule.waitForIdle() }

        fun picture(): Bitmap {
            rule.waitForIdle(); var out: Bitmap? = null
            scenario.onActivity { a -> val v = a.window.decorView; out = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { v.draw(Canvas(it)) } }
            return out!!
        }

        /** The middle of the crossing of the axes, in the phone's pixels, or null for a line that isn't on the screen. */
        fun crossing(): Pair<Float?, Float?> {
            val b = picture(); val px = IntArray(b.width * b.height); b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
            fun near(c: Int, r: Int, g: Int, bl: Int, by: Int) = abs((c shr 16 and 255) - r) <= by && abs((c shr 8 and 255) - g) <= by && abs((c and 255) - bl) <= by
            // The glass by its colour, then the darkest line across it each way.
            var x0 = b.width; var x1 = -1; var y0 = b.height; var y1 = -1
            for (y in 0 until b.height) for (x in 0 until b.width) if (near(px[y * b.width + x], 0xB7, 0xC2, 0xA8, 3)) { if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y }
            check(x1 > x0 && y1 > y0) { "no calculator screen in the picture" }
            glass = android.graphics.Rect(x0, y0, x1 + 1, y1 + 1)
            // How much darker than the glass each column and row is; a shadow is a fifth as dark as a line.
            fun ink(x: Int, y: Int): Int { val c = px[y * b.width + x]; return (GLASS - (c shr 16 and 255) - (c shr 8 and 255) - (c and 255)).coerceAtLeast(0) }
            val cols = IntArray(x1 - x0 + 1); val rows = IntArray(y1 - y0 + 1)
            for (y in y0..y1) for (x in x0..x1) { val d = ink(x, y); cols[x - x0] += d; rows[y - y0] += d }
            fun line(n: IntArray, from: Int, length: Int): Float? {
                val usual = n.sorted()[n.size / 2]; val most = n.max() - usual
                if (most < length * 0.04 * GLASS) return null
                val at = n.indices.filter { n[it] - usual > most * 0.55 }; return from + (at.first() + at.last() + 1) / 2f
            }
            return line(cols, x0, y1 - y0) to line(rows, y0, x1 - x0)
        }

        fun at(): Offset { val (x, y) = crossing(); assertNotNull("the y axis is on the screen", x); assertNotNull("the x axis is on the screen", y); return Offset(x!!, y!!) }
    }

    private fun on(s: Screen, themeId: String = "classic-five", lcd: AxesScreen = AxesScreen(), edit: (Theme) -> Theme = { it }, style: LcdStyle = LcdStyle.REFLECTIVE, test: Phone.() -> Unit) {
        RuntimeEnvironment.setQualifiers("w${s.w}dp-h${s.h}dp-${s.dpi}dpi")
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            val phone = Phone(scenario, lcd); val theme = edit(theme(themeId))
            scenario.onActivity { a ->
                a.setContent {
                    CalculatorLayout(theme, s.hand, deskOpen = false, onCloseDesk = {}, desk = {}, faceplate = { slot ->
                        Faceplate(slot.theme, lcd, style, haptics = false, onPress = { phone.pressed += it }, onRelease = { phone.released += it }, onLcdDoubleTap = { phone.doubleTaps++ },
                            modifier = slot.modifier, biasX = slot.biasX, biasY = slot.biasY, graphGestures = true, onLaidOut = { phone.layout = it })
                    })
                }
            }
            rule.waitForIdle()
            scenario.onActivity { a ->
                val d = a.resources.displayMetrics.density; val (l, t, r, b) = s.insets.map { (it * d).roundToInt() }
                val insets = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.systemBars(), Insets.of(l, t, r, b)).setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.of(l, t, 0, 0)).build()
                ViewCompat.dispatchApplyWindowInsets(a.window.decorView, insets)
            }
            rule.waitForIdle()
            try { phone.test() } catch (e: Throwable) { System.getProperty("java.io.tmpdir").let { phone.picture().compress(Bitmap.CompressFormat.PNG, 100, java.io.File(it, "graphti-any-screen.png").outputStream()) }; throw AssertionError("on ${s.name} (${s.w}x${s.h}dp at ${s.dpi}dpi, $themeId): ${e.message}", e) }
        }
    }

    private fun near(what: String, want: Offset, got: Offset, by: Float) = assertTrue("$what: finger at %.1f,%.1f but the graph point is at %.1f,%.1f (%.1f px off)".format(want.x, want.y, got.x, got.y, hypot(got.x - want.x, got.y - want.y)),
        abs(want.x - got.x) <= by && abs(want.y - got.y) <= by)

    /** One dot, from the glass: 96 of them and a rim of a few pixels. Close enough to say how far off is too far. */
    private val Phone.dot get() = glass.width() / 96f
    private fun Phone.somewhere(r: Random, margin: Float = 0.2f) = Offset(glass.left + glass.width() * (margin + r.nextFloat() * (1 - 2 * margin)), glass.top + glass.height() * (margin + r.nextFloat() * (1 - 2 * margin)))

    // ---------- tests

    @Test fun theGraphFollowsOneFingerOnEveryScreen() {
        for ((i, s) in screens.withIndex()) on(s, themeId = listOf("classic-five", "menu-row", "big-pad")[i % 3]) {
            val r = Random(i); val a = at(); val to = somewhere(r)
            touch { down(0, a) }
            // Followed exactly all the way, with nothing drawn by the calculator yet.
            for (n in 1..4) { val p = a + (to - a) * (n / 4f); touch { advanceEventTime(90); moveTo(0, p) }; if (n % 2 == 0) near("dragging", p, at(), PIXELS) }
            touch { advanceEventTime(30); up(0) }
            val left = at(); near("just after lifting", to, left, 0.5f * dot + PIXELS)       // settles on the nearest dot
            lcd.redraw()
            near("once redrawn", left, at(), PIXELS)                                         // and the real thing is drawn right there
            // The next touch, somewhere else entirely, carries on from there: 0.7.1 jumped here.
            val from = somewhere(r); val by = somewhere(r) - from; val b = at()
            val rim = glass.width() * 0.06f                                                  // keep the crossing where it can be seen
            val c = Offset((b.x + by.x).coerceIn(glass.left + rim, glass.right - rim), (b.y + by.y).coerceIn(glass.top + rim, glass.bottom - rim)) - b
            touch { advanceEventTime(700); down(0, from); advanceEventTime(200); moveTo(0, from + c * 0.5f); advanceEventTime(200); moveTo(0, from + c); advanceEventTime(30); up(0) }
            near("the second drag", b + c, at(), 0.5f * dot + PIXELS)
            assertTrue("no key was pressed", pressed.isEmpty())
        }
    }

    @Test fun aPinchKeepsTheMiddleStillOnEveryScreen() {
        for ((i, s) in screens.withIndex()) on(s, themeId = listOf("menu-row", "big-pad", "classic-five")[i % 3]) {
            val r = Random(100 + i); val mid = at()                                          // both fingers around the crossing
            val reach = glass.height() * 0.42f; val angle = r.nextDouble(0.0, 3.14)
            val dir = Offset(kotlin.math.cos(angle).toFloat(), kotlin.math.sin(angle).toFloat())
            val (from, to) = if (r.nextBoolean()) 0.35f to 1f else 1f to 0.4f
            touch { down(0, mid - dir * (reach * from)); advanceEventTime(16); down(1, mid + dir * (reach * from)) }
            near("two fingers down", mid, at(), PIXELS)
            for (n in 1..3) { val k = reach * (from + (to - from) * n / 3f); touch { advanceEventTime(40); updatePointerTo(0, mid - dir * k); updatePointerTo(1, mid + dir * k); move() } }
            // The fingers are round the crossing to within a pixel or so, and zooming in magnifies that too.
            val close = PIXELS * maxOf(1f, to / from)
            near("pinching", mid, at(), close)
            touch { advanceEventTime(16); up(1) }; near("one finger lifted", mid, at(), close)
            touch { advanceEventTime(16); up(0) }; near("both lifted", mid, at(), 0.5f * dot + close)
            val before = lcd.window; lcd.redraw(); near("once redrawn", mid, at(), 0.5f * dot + close)
            assertEquals("zoomed by as much as the fingers spread", (to / from).toDouble(), (before.xmax - before.xmin) / (lcd.window.xmax - lcd.window.xmin), 0.02 * to / from)
        }
    }

    /** Redraws landing in the middle of a drag must not disturb it, however late or often they come. */
    @Test fun redrawsArrivingMidDragChangeNothingUnderTheFinger() {
        for (s in screens.filter { "S24" in it.name || "Fold" in it.name || "720p" in it.name || "sideways" in it.name }) on(s) {
            val r = Random(s.w * 31 + s.dpi); var p = at()
            touch { down(0, p) }
            repeat(6) {
                val q = somewhere(r); touch { advanceEventTime(60); moveTo(0, p + (q - p) * 0.5f); advanceEventTime(60); moveTo(0, q) }; p = q
                if (r.nextBoolean()) { lcd.redraw(); rule.waitForIdle() }
                near("mid-drag", p, at(), PIXELS)
            }
            touch { up(0) }
            // Take hold again before the calculator has caught up.
            val b = at(); val q = somewhere(r)
            touch { advanceEventTime(500); down(0, b); advanceEventTime(300); moveTo(0, q) }; near("taking hold early", q, at(), PIXELS)
            lcd.redraw(); near("then it catches up", q, at(), PIXELS)
            touch { advanceEventTime(30); up(0) }; lcd.redraw(); near("and it ends in the right place", q, at(), 0.5f * dot + PIXELS)
        }
    }

    @Test fun splitScreensMoveOnlyTheirHalf() {
        for (area in listOf(GraphArea(0, 0, 94, 30), GraphArea(0, 0, 46, 50))) for (s in screens.filter { "S24" in it.name || "Fold" in it.name }) on(s, lcd = AxesScreen(area)) {
            // The axes only cross part of the glass here, so look at the dots the app was asked for.
            crossing(); fun px(x: Double, y: Double) = Offset(glass.left + (glass.width() - 96 * d(area)) / 2 + (x * d(area)).toFloat(), glass.top + (glass.height() - 64 * d(area)) / 2 + (y * d(area)).toFloat())
            touch { down(0, px(20.0, 20.0)); advanceEventTime(200); moveTo(0, px(26.0, 23.0)); advanceEventTime(200); moveTo(0, px(30.0, 25.0)); advanceEventTime(30); up(0) }
            val w = lcd.asks.last().first; val was = GraphWindow(-10.0, 10.0, -10.0, 10.0)
            assertEquals("across", 10.0, w.dotX(0.0, area) - was.dotX(0.0, area), 0.6); assertEquals("down", 5.0, w.dotY(0.0, area) - was.dotY(0.0, area), 0.6)
            lcd.asks.clear(); lcd.redraw()
            touch { advanceEventTime(900); down(0, px(80.0, 58.0)); advanceEventTime(200); moveTo(0, px(60.0, 50.0)); advanceEventTime(200); moveTo(0, px(55.0, 45.0)); up(0) }
            assertTrue("the other half is not the graph", lcd.asks.isEmpty())
        }
    }
    private fun Phone.d(@Suppress("UNUSED_PARAMETER") a: GraphArea) = layout.substringAfter("dots of ").substringBefore(" px").toFloat()

    @Test fun tapsOpenTheDeskAndDontMoveTheGraph() {
        for (s in screens.filterIndexed { i, _ -> i % 4 == 0 }) on(s) {
            val a = at(); val slip = Offset(3f * density, -2f * density)                      // a finger is never quite still
            touch { down(0, a); advanceEventTime(30); moveTo(0, a + slip); advanceEventTime(40); up(0) }
            assertEquals("one tap does nothing", 0, doubleTaps); near("after a tap", a, at(), 0.6f); assertTrue(lcd.asks.isEmpty())
            touch { advanceEventTime(120); down(0, a + slip * 2f); advanceEventTime(60); up(0) }
            assertEquals("two quick taps", 1, doubleTaps)
            touch { advanceEventTime(120); down(0, a); advanceEventTime(60); up(0) }; assertEquals("a third starts again", 1, doubleTaps)
            touch { advanceEventTime(900); down(0, a); advanceEventTime(60); up(0) }; assertEquals("a slow second tap doesn't count", 1, doubleTaps)
            // Two quick drags are two drags.
            touch { advanceEventTime(900); down(0, a); advanceEventTime(30); moveTo(0, a + Offset(30f * density, 0f)); up(0); advanceEventTime(80); down(0, a); advanceEventTime(30); moveTo(0, a + Offset(30f * density, 0f)); up(0) }
            assertEquals("quick drags don't open the desk", 1, doubleTaps); assertTrue(lcd.asks.isNotEmpty())
            // Two-finger taps are neither.
            lcd.redraw(); lcd.asks.clear(); val b = at(); val o = Offset(40f * density, 0f)
            repeat(2) { touch { advanceEventTime(100); down(0, b); down(1, b + o); advanceEventTime(50); up(0); up(1) } }
            assertEquals(1, doubleTaps); assertTrue("nothing to redraw", lcd.asks.all { it.first == lcd.window })
        }
    }

    /** A swipe home or back: Android takes the finger away and the drag never happened. */
    @Test fun aTouchTheSystemTakesAwayLeavesNothingBehind() {
        for (s in screens.filterIndexed { i, _ -> i % 5 == 1 }) on(s) {
            val a = at(); val by = Offset(glass.width() * 0.2f, glass.height() * 0.15f)
            touch { down(0, a); advanceEventTime(200); moveTo(0, a + by * 0.5f); advanceEventTime(200); moveTo(0, a + by) }
            lcd.redraw(); near("followed", a + by, at(), PIXELS)
            touch { cancel() }; near("put back at once", a, at(), PIXELS)
            lcd.redraw(); near("and redrawn there", a, at(), PIXELS)
            // No ghost of that finger turns the next drag into a pinch.
            touch { advanceEventTime(500); down(0, a); advanceEventTime(200); moveTo(0, a + by * 0.5f); advanceEventTime(200); moveTo(0, a + by); up(0) }
            near("the next drag", a + by, at(), 0.5f * dot + PIXELS)
            val w = lcd.asks.last().first; assertEquals("no zoom", 20.0, w.xmax - w.xmin, 1e-9)
        }
    }

    @Test fun keysAreLetGoWhenTheSystemTakesTheTouch() {
        on(screens[9]) {
            val y = glassBottom() + 200f * density; val x = 192f * density                    // somewhere on the keys
            touch { down(0, Offset(x, y)) }; assertEquals("a key went down", 1, pressed.size)
            touch { cancel() }; assertEquals("and came up", pressed, released)
        }
    }
    private fun Phone.glassBottom(): Float { crossing(); return glass.bottom.toFloat() }

    @Test fun aPinchCanStartALittleOffTheScreen() {
        on(screens[9]) {
            val a = at(); val low = Offset(a.x - 40f * density, glass.bottom + 18f * density)     // the thumb, on the top row of keys
            touch { down(0, a); advanceEventTime(40); down(1, low) }
            assertTrue("the thumb joins the pinch instead of pressing a key", pressed.isEmpty())
            touch { advanceEventTime(40); updatePointerTo(0, a + Offset(0f, -30f * density)); updatePointerTo(1, low + Offset(0f, 30f * density)); move(); advanceEventTime(20); up(1); up(0) }
            val w = lcd.asks.last().first; assertTrue("zoomed in", w.xmax - w.xmin < 19.0)
            // By itself the same spot is a key, as ever.
            touch { advanceEventTime(900); down(0, low); advanceEventTime(60); up(0) }; assertEquals(1, pressed.size)
        }
    }

    @Test fun dragsCanRunOffTheScreenWithoutPressingKeys() {
        on(screens[9]) {
            val a = at(); val far = Offset(a.x + 60f * density, glass.bottom + 260f * density)
            touch { down(0, a) }; for (n in 1..8) touch { advanceEventTime(30); moveTo(0, a + (far - a) * (n / 8f)) }
            touch { up(0) }; assertTrue(pressed.isEmpty())
            val w = lcd.asks.last().first; assertEquals("still following", (far.y - a.y) / dot, (w.dotY(0.0, lcd.area) - 31.5).toFloat(), 3f)
        }
    }

    @Test fun aMenuOpeningUnderTheFingerEndsTheDrag() {
        on(screens[9]) {
            val a = at(); touch { down(0, a); advanceEventTime(200); moveTo(0, a + Offset(50f, 50f)) }; assertTrue(lcd.asks.isNotEmpty())
            lcd.openMenu(); lcd.asks.clear()
            touch { advanceEventTime(100); moveTo(0, a + Offset(150f, 90f)); advanceEventTime(100); moveTo(0, a + Offset(160f, 90f)); up(0) }
            assertTrue("nothing more is asked for", lcd.asks.isEmpty())
            touch { advanceEventTime(900); down(0, a); advanceEventTime(200); moveTo(0, a + Offset(90f, 0f)); up(0) }
            assertTrue("and a menu isn't dragged", lcd.asks.isEmpty())
        }
    }

    /** Someone's own faceplate can have the screen anywhere and any size. */
    @Test fun editedFaceplatesWorkToo() {
        val r = Random(7)
        repeat(8) { i ->
            val s = screens[r.nextInt(screens.size)]; val w = r.nextInt(120, 380).toFloat(); val h = r.nextInt(80, 300).toFloat()
            on(s, edit = { t -> t.copy(lcd = t.lcd.copy(x = r.nextFloat() * (t.width - w), y = r.nextFloat() * (t.height - h), w = w, h = h)) }) {
                val a = at(); val to = somewhere(r, 0.3f)
                touch { down(0, a); advanceEventTime(200); moveTo(0, a + (to - a) * 0.5f); advanceEventTime(200); moveTo(0, to) }
                near("edited faceplate $i", to, at(), PIXELS)
                touch { up(0) }; lcd.redraw(); near("redrawn", to, at(), 0.5f * dot + PIXELS)
            }
        }
    }

    @Test fun everyScreenStyleFollows() {
        for (style in LcdStyle.entries.filter { it != LcdStyle.BACKLIT }) on(screens[9], style = style) {
            val a = at(); val to = a + Offset(glass.width() * 0.2f, -glass.height() * 0.2f)
            touch { down(0, a); advanceEventTime(200); moveTo(0, a + (to - a) * 0.5f); advanceEventTime(200); moveTo(0, to) }; near("$style", to, at(), PIXELS)
        }
    }
}
