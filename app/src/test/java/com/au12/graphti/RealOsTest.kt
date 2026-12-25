package com.au12.graphti

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.au12.graphti.core.CalcKey
import com.au12.graphti.core.CalcKey.*
import com.au12.graphti.core.DebugLog
import com.au12.graphti.core.Emulator
import com.au12.graphti.core.GraphArea
import com.au12.graphti.core.GraphWindow
import com.au12.graphti.core.LcdStyle
import com.au12.graphti.core.NativeCore
import com.au12.graphti.core.OsMemory
import com.au12.graphti.theme.ThemeJson
import com.au12.graphti.ui.Faceplate
import com.au12.graphti.ui.LcdGeometry
import com.au12.graphti.ui.fitTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Touch against the calculator's real operating system: the app's own faceplate, emulator thread and core, running a
 * ROM you own. Skipped unless GRAPHTI_ROM says where that ROM is; CI never has one. Nothing it sees is saved.
 *
 *     GRAPHTI_ROM=/path/to/your.rom ./gradlew testDebugUnitTest --tests '*RealOsTest*'
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w384dp-h771dp-450dpi", application = android.app.Application::class)
class RealOsTest {
    @get:Rule val rule = createComposeRule()
    private val log = DebugLog().apply { enabled = true }
    private var emulator: Emulator? = null
    private val calc get() = emulator!!
    private lateinit var root: SemanticsNodeInteraction
    private lateinit var at: LcdGeometry

    @Before fun boot() {
        val rom = System.getenv("GRAPHTI_ROM")
        assumeTrue("no ROM of your own given in GRAPHTI_ROM", rom != null && File(rom).exists())
        emulator = Emulator(log).also { it.start() }
        val opened = CountDownLatch(1); var rc = -1
        calc.open(rom!!, demo = false, powerOn = true) { rc = it; opened.countDown() }
        assertTrue(opened.await(30, TimeUnit.SECONDS)); assertEquals(0, rc)
        calc.resume()
        waitFor("the calculator to switch on") { calc.lcdOn }
        keys(ON); keys(CLEAR)
        keys(YEQ, CLEAR, XT, SQ)                     // y = x²
        keys(ZOOM, N6)                               // on the standard window
        waitForGraph()
    }

    @After fun off() { emulator?.shutdown() }

    // ---------- helpers

    private fun waitFor(what: String, seconds: Long = 20, condition: () -> Boolean) {
        val end = System.nanoTime() + seconds * 1_000_000_000L
        while (System.nanoTime() < end) { if (condition()) return; Thread.sleep(4) }
        throw AssertionError("timed out waiting for $what\n${log.dump()}")
    }

    private fun <T> onCalc(block: () -> T): T {
        val latch = CountDownLatch(1); var r: Result<T>? = null
        calc.post { r = runCatching(block); latch.countDown() }
        assertTrue(latch.await(20, TimeUnit.SECONDS))
        return r!!.getOrThrow()
    }

    private fun keys(vararg k: CalcKey) {
        calc.type(k.toList()); waitFor("typing to start") { calc.typing.value }; waitFor("typing to end") { !calc.typing.value }
        waitFor("the calculator to be ready") { onCalc { NativeCore.isIdle() } }
        Thread.sleep(60)
    }

    private fun waitForGraph() {
        waitFor("a finished graph") { val g = onCalc { OsMemory.graphOnScreen() && !OsMemory.graphUnfinished() && NativeCore.isIdle() }; g && calc.frame.value.graph != null }
        Thread.sleep(150)
    }

    private fun window() = onCalc { OsMemory.readWindow()!! }
    private fun lit(x: Int, y: Int) = (calc.frame.value.dots[y * NativeCore.LCD_W + x].toInt() and 0xFF) > 100

    /** Where the axes cross in the picture on the calculator's screen, as (column, row); -1 for one that is off it. */
    private fun origin(a: GraphArea = calc.frame.value.graph!!.area, covered: Int = 3): Pair<Int, Int> {
        val col = (a.left until a.left + a.width).maxByOrNull { x -> (a.top until a.top + a.height).count { y -> lit(x, y) } }!!
        val row = (a.top until a.top + a.height).maxByOrNull { y -> (a.left until a.left + a.width).count { x -> lit(x, y) } }!!
        val full = (a.top until a.top + a.height).count { lit(col, it) } >= a.height - covered
        val wide = (a.left until a.left + a.width).count { lit(it, row) } >= a.width - 3
        return (if (full) col else -1) to (if (wide) row else -1)
    }

    private fun show(themeId: String = "classic-five") {
        val theme = ThemeJson.decode(ApplicationProvider.getApplicationContext<android.app.Application>().assets.open("themes/$themeId.json").bufferedReader().use { it.readText() })
        rule.setContent { Faceplate(theme, calc, LcdStyle.REFLECTIVE, haptics = false, onPress = calc::press, onRelease = calc::release, onLcdDoubleTap = { log.note("double tap") }, graphGestures = true, onNote = log::detail) }
        root = rule.onRoot()
        val size = root.fetchSemanticsNode().size
        at = LcdGeometry.of(theme, fitTheme(theme, size.width.toFloat(), size.height.toFloat()))
    }

    private fun px(x: Double, y: Double) = Offset((at.left + x * at.dot).toFloat(), (at.top + y * at.dot).toFloat())

    /** One finger from one dot to another at a person's speed. */
    private fun drag(x0: Double, y0: Double, x1: Double, y1: Double, millis: Int = 250) {
        root.performTouchInput { advanceEventTime(1000); down(0, px(x0, y0)) }
        val n = millis / 16
        for (i in 1..n) { Thread.sleep(16); root.performTouchInput { advanceEventTime(16); moveTo(0, px(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n)) } }
        root.performTouchInput { advanceEventTime(16); up(0) }
    }

    private fun settled() { rule.waitForIdle(); waitFor("the graph to be redrawn") { val h = onCalc { !OsMemory.graphUnfinished() && NativeCore.isIdle() }; h }; Thread.sleep(250) }

    /** [covered]: how many dots of an axis TRACE's text may hide. */
    private fun assertOriginAt(what: String, x: Double, y: Double, covered: Int = 3) {
        val (c, r) = origin(covered = covered)
        println("REAL $what: finger let go at %.1f,%.1f; origin drawn at dot %d,%d; %s".format(x, y, c, r, window()))
        assertTrue("$what: origin at column $c, finger at $x", abs(c + 0.5 - x) <= 1.01)
        assertTrue("$what: origin at row $r, finger at $y", abs(r + 0.5 - y) <= 1.01)
    }

    /** Two fingers, each from one dot to another. */
    private fun pinch(a0: Pair<Double, Double>, a1: Pair<Double, Double>, b0: Pair<Double, Double>, b1: Pair<Double, Double>, millis: Int = 300) {
        root.performTouchInput { advanceEventTime(1000); down(0, px(a0.first, a0.second)); advanceEventTime(8); down(1, px(b0.first, b0.second)) }
        val n = millis / 16
        for (i in 1..n) {
            Thread.sleep(16); val t = i / n.toDouble()
            root.performTouchInput { advanceEventTime(16); updatePointerTo(0, px(a0.first + (a1.first - a0.first) * t, a0.second + (a1.second - a0.second) * t)); updatePointerTo(1, px(b0.first + (b1.first - b0.first) * t, b0.second + (b1.second - b0.second) * t)); move() }
        }
        root.performTouchInput { advanceEventTime(16); up(1); advanceEventTime(12); up(0) }
    }

    private fun graphLog() = log.dump().lines().filter { "graph" in it }.joinToString("\n")

    // ---------- tests

    @Test fun theOriginStaysUnderTheFinger() {
        show()
        assertEquals(47 to 31, origin())
        var x = 47.5; var y = 31.5
        for ((dx, dy) in listOf(20.0 to 0.0, -35.0 to 12.0, 0.0 to -28.0, 30.0 to 25.0, -7.3 to -3.6, 3.0 to 2.0)) {
            drag(x, y, x + dx, y + dy); x += dx; y += dy
            settled()
            assertOriginAt("drag %+.1f,%+.1f".format(dx, dy), x, y)
            val (nc, nr) = origin(); x = nc + 0.5; y = nr + 0.5       // take hold of it where it now is
        }
    }

    /** Adam's log of 20 December: drags one straight after another, each starting while the last is still being drawn. */
    @Test fun quickDragsOneAfterAnotherAddUp() {
        show()
        var x = 47.5; var y = 31.5
        for ((dx, dy) in listOf(12.0 to 6.0, 15.0 to -9.0, -30.0 to 10.0, 8.0 to -14.0, -10.0 to 3.0, 20.0 to 9.0)) {
            drag(x, y, x + dx, y + dy, millis = 96); x += dx; y += dy
            Thread.sleep(20)
        }
        settled()
        assertOriginAt("six quick drags", x, y)
        assertTrue("the calculator agrees with its own window", abs(window().dotX(0.0, GraphArea.FULL) - (origin().first + 0.5)) < 0.6)
    }

    /** While fingers are on the graph, every picture put on show is a finished one and goes with its own window. */
    @Test fun nothingHalfDrawnIsEverShown() {
        show()
        val seen = java.util.concurrent.CopyOnWriteArrayList<com.au12.graphti.core.LcdFrame>()
        val watching = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined).launch { calc.frame.collect { seen += it } }
        var x = 47.5; var y = 31.5
        for ((dx, dy) in listOf(24.0 to 10.0, -40.0 to -18.0, 25.0 to 20.0)) { drag(x, y, x + dx, y + dy, millis = 700); x += dx; y += dy }
        settled(); watching.cancel()
        assertOriginAt("three slow drags", x, y)
        val graphs = seen.filter { it.graph != null }
        for (f in graphs) {
            fun dark(cx: Int, cy: Int) = (f.dots[cy * NativeCore.LCD_W + cx].toInt() and 0xFF) > 100
            val w = f.graph!!.window; val c = (w.dotX(0.0, GraphArea.FULL) - 0.5).toInt(); val r = (w.dotY(0.0, GraphArea.FULL) - 0.5).toInt()
            fun full(lit: (Int) -> Boolean, n: Int) = (0 until n).count(lit) >= n - 3
            assertTrue("the y axis is all there, where its window says ($w)", (c - 1..c + 1).any { cx -> cx in 0..94 && full({ dark(cx, it) }, 63) })
            assertTrue("the x axis is all there, where its window says ($w)", (r - 1..r + 1).any { cy -> cy in 0..62 && full({ dark(it, cy) }, 95) })
        }
        val windows = graphs.map { it.graph!!.window }.distinct()
        println("REAL ${graphs.size} pictures shown during three drags, ${windows.size} different windows")
        assertTrue("the graph filled in as it went (${windows.size} redraws)", windows.size >= 6)
    }

    @Test fun pinchesZoomAboutTheFingers() {
        show()
        // Spread to three times as far apart, the middle on the origin and moving to 60,40.
        pinch(39.5 to 31.5, 36.0 to 40.0, 55.5 to 31.5, 84.0 to 40.0); settled()
        assertOriginAt("pinch out x3", 60.0, 40.0)
        val w = window(); assertEquals("zoomed in 3 times", 20.0 / 3, w.xmax - w.xmin, 0.07)
        // And back in, about the origin where it now is.
        val (c, r) = origin()
        pinch(c - 24.5 to r + 0.5, c - 8.5 to r + 0.5, c + 25.5 to r + 0.5, c + 9.5 to r + 0.5); settled()
        assertOriginAt("pinch in", c + 0.5, r + 0.5)
        val back = window(); assertEquals(w.xmax - w.xmin, (back.xmax - back.xmin) * 9 / 25, 0.12)
        println(graphLog())
    }

    @Test fun splitScreensUseTheirOwnSize() {
        show()
        for ((name, right, area) in listOf(Triple("Horiz", 1, GraphArea(0, 0, 94, 30)), Triple("G-T", 2, GraphArea(0, 0, 46, 50)))) {
            keys(MODE); keys(*Array(7) { DOWN }); if (right > 0) keys(*Array(right) { RIGHT }); keys(ENTER)
            keys(ZOOM, N6); waitForGraph()
            assertEquals(name, area, calc.frame.value.graph!!.area)
            val (c, r) = origin()
            drag(c + 0.5, r + 0.5, c + 9.5, r - 6.5); settled()
            assertOriginAt("$name drag", c + 9.5, r - 6.5)
            // A touch on the other half leaves the graph alone.
            val was = window()
            if (right == 1) drag(40.0, 50.0, 60.0, 45.0) else drag(70.0, 30.0, 60.0, 20.0)
            settled(); assertEquals("$name: the other half", was, window())
        }
    }

    /** A menu over the graph still counts as "graph" to the OS. Touching it must not move or close it. */
    @Test fun menusOverTheGraphAreLeftAlone() {
        show()
        for (open in listOf(arrayOf(ZOOM), arrayOf(SECOND, TRACE), arrayOf(SECOND, PRGM), arrayOf(MATH), arrayOf(SECOND, N0))) {
            keys(*open); Thread.sleep(250)
            val was = window(); val dots = calc.frame.value.dots.copyOf()
            assertNull("${open.toList()}: a menu is not a graph", calc.frame.value.graph)
            drag(40.0, 30.0, 60.0, 40.0); Thread.sleep(200)
            assertEquals("${open.toList()} window", was, window())
            assertTrue("${open.toList()} is still open", dots.contentEquals(calc.frame.value.dots))
            keys(GRAPH); waitForGraph()
        }
    }

    @Test fun traceCarriesOnAfterADrag() {
        show()
        keys(TRACE); assertTrue(onCalc { OsMemory.tracing() })
        drag(47.5, 31.5, 67.5, 31.5); settled()
        assertOriginAt("drag while tracing", 67.5, 31.5, covered = 16)
        assertTrue("still tracing", onCalc { OsMemory.tracing() && OsMemory.graphOnScreen() })
        keys(GRAPH); waitForGraph(); assertTrue("graph leaves trace as always", !onCalc { OsMemory.tracing() })
    }

    @Test fun aWaitingSecondDoesntTurnTheRedrawIntoTable() {
        show()
        keys(SECOND)
        drag(47.5, 31.5, 57.5, 36.5); settled()
        assertEquals("still on the graph", OsMemory.CX_GRAPH, onCalc { OsMemory.context() })
        assertOriginAt("drag with 2nd waiting", 57.5, 36.5)
    }

    @Test fun theCursorAndCoordinatesStayBehind() {
        show()
        keys(RIGHT)                                                   // the free cursor, with X= and Y= along the bottom
        val before = calc.frame.value.dots.count { (it.toInt() and 0xFF) > 100 }
        root.performTouchInput { advanceEventTime(1000); down(0, px(47.5, 31.5)) }
        for (i in 1..8) { Thread.sleep(16); root.performTouchInput { advanceEventTime(16); moveTo(0, px(47.5 + i, 31.5)) } }
        waitFor("a picture without them") { calc.frame.value.dots.count { (it.toInt() and 0xFF) > 100 } < before - 60 }
        root.performTouchInput { advanceEventTime(16); up(0) }; settled()
        assertOriginAt("drag with the cursor out", 55.5, 31.5)
    }

    @Test fun aKeyPressedStraightAfterADragWaitsItsTurn() {
        show()
        drag(47.5, 31.5, 27.5, 41.5, millis = 96)
        calc.press(TRACE); calc.release(TRACE)
        waitFor("trace") { onCalc { OsMemory.tracing() && NativeCore.isIdle() && !OsMemory.graphUnfinished() } }; Thread.sleep(300)
        assertOriginAt("drag then TRACE", 27.5, 41.5, covered = 16)
        val downs = log.dump().lines().count { "key down trace" in it }; assertEquals("once", 1, downs)
    }

    @Test fun aTouchAndroidTakesAwayIsUndone() {
        show()
        val was = window()
        root.performTouchInput { advanceEventTime(1000); down(0, px(47.5, 31.5)) }
        for (i in 1..20) { Thread.sleep(16); root.performTouchInput { advanceEventTime(16); moveTo(0, px(47.5 + 2 * i, 31.5)) } }
        waitFor("a redraw under the finger") { window() != was }
        root.performTouchInput { cancel() }
        settled()
        assertOriginAt("after a swipe home", 47.5, 31.5)
        assertEquals(was.xmin, window().xmin, 1e-9)
        // And the next touch isn't confused by it.
        drag(47.5, 31.5, 57.5, 31.5); settled(); assertOriginAt("the next drag", 57.5, 31.5)
    }

    @Test fun aSlowGraphShowsItselfBeingPlottedAndCanStillBeMoved() {
        keys(YEQ, CLEAR)
        keys(*com.au12.graphti.core.KeyScript.parse("sin(X)+cos(X)+sin(2X)+cos(3X)+sin(4X)+cos(5X)+sin(6X)+cos(7X)+sin(8X)+cos(9X)+sin(X)cos(2X)sin(3X)cos(4X)sin(5X)cos(6X)").keys.toTypedArray())
        val t0 = System.nanoTime(); keys(GRAPH); waitFor("the slow graph", 120) { onCalc { !OsMemory.graphUnfinished() && NativeCore.isIdle() } }
        println("REAL a slow graph takes %.1f s at the usual speed".format((System.nanoTime() - t0) / 1e9))
        show()
        drag(47.5, 31.5, 60.5, 25.5)
        val lifted = System.nanoTime()
        waitFor("the calculator's own plotting to show", 5) { val f = calc.frame.value; f.answered > 0 && f.graph != null && abs(f.graph!!.window.dotX(0.0, GraphArea.FULL) - 60.5) < 1.1 }
        println("REAL shown %.0f ms after the finger lifted".format((System.nanoTime() - lifted) / 1e6))
        // Take hold of it again while it is still being plotted.
        drag(60.5, 25.5, 40.5, 35.5, millis = 96)
        waitFor("the second one", 60) { onCalc { !OsMemory.graphUnfinished() && NativeCore.isIdle() } }; Thread.sleep(300)
        assertOriginAt("a slow graph moved twice", 40.5, 35.5)
        println(graphLog())
    }

    @Test fun otherGraphingModesRedrawToo() {
        show()
        for ((name, right) in listOf("Par" to 1, "Pol" to 2, "Seq" to 3)) {
            keys(MODE); keys(*Array(3) { DOWN }); keys(*Array(right) { RIGHT }); keys(ENTER); keys(ZOOM, N6); waitForGraph()
            assertEquals("$name mode is on", listOf(0x40, 0x20, 0x80)[right - 1], onCalc { NativeCore.peek(OsMemory.FLAGS + 2) and 0xF0 })
            drag(47.5, 31.5, 60.5, 25.5); settled()
            assertOriginAt("$name mode", 60.5, 25.5)
        }
    }

    /** Typed text with the same key twice in a row, which the OS drops if the presses come too close together. */
    @Test fun repeatedDigitsAllArrive() {
        keys(SECOND, MODE); keys(CLEAR)
        keys(*com.au12.graphti.core.KeyScript.parse("1000077").keys.toTypedArray())
        keys(STO, ALPHA, MATH, ENTER)                                 // store it in A
        val a = onCalc { val i = (0 until NativeCore.varsRead()).first { NativeCore.varInfo(it)!!.startsWith("A\t") }
            val f = File.createTempFile("graphti", ".8xn"); NativeCore.varExport(i, f.path); f.readBytes().also { f.delete() } }
        assertEquals(1000077.0, com.au12.graphti.core.TiFloat.decode(a.copyOfRange(a.size - 2 - 9, a.size - 2))!!, 0.0)
    }

    @Test fun droppingTheCalculatorMidDragIsHarmless() {
        show()
        root.performTouchInput { advanceEventTime(1000); down(0, px(47.5, 31.5)) }
        for (i in 1..6) { Thread.sleep(16); root.performTouchInput { advanceEventTime(16); moveTo(0, px(47.5 + 2 * i, 31.5)) } }
        val latch = CountDownLatch(1)
        calc.open(System.getenv("GRAPHTI_ROM")!!, demo = false, powerOn = true) { latch.countDown() }
        assertTrue(latch.await(30, TimeUnit.SECONDS))
        for (i in 7..12) { Thread.sleep(16); root.performTouchInput { advanceEventTime(16); moveTo(0, px(47.5 + 2 * i, 31.5)) } }
        root.performTouchInput { advanceEventTime(16); up(0) }
        waitFor("the calculator to switch on") { calc.lcdOn }
        keys(ON); keys(CLEAR); keys(YEQ, CLEAR, XT, SQ); keys(ZOOM, N6); waitForGraph()
        assertEquals("a fresh calculator, untouched", 47 to 31, origin())
        drag(47.5, 31.5, 57.5, 31.5); settled(); assertOriginAt("and it can be dragged", 57.5, 31.5)
    }
}
