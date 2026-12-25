package com.au12.graphti

import com.au12.graphti.core.GraphArea
import com.au12.graphti.core.GraphFingers
import com.au12.graphti.core.GraphView
import com.au12.graphti.core.GraphWindow
import com.au12.graphti.core.TiFloat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.round
import kotlin.random.Random

/** The arithmetic of moving a graph, on random windows, places and fingers as well as a few worked by hand. */
class GraphTest {
    private val std = GraphWindow(-10.0, 10.0, -10.0, 10.0)
    private val full = GraphArea.FULL
    private val areas = listOf(full, GraphArea(0, 0, 94, 30), GraphArea(0, 0, 46, 50))      // Full, Horiz, G-T

    private fun near(want: GraphWindow, got: GraphWindow, a: GraphArea = full, dots: Double = 1e-6) {
        val sx = want.stepX(a) * dots; val sy = want.stepY(a) * dots
        assertTrue("wanted $want\n   got $got", abs(want.xmin - got.xmin) < sx && abs(want.xmax - got.xmax) < sx && abs(want.ymin - got.ymin) < sy && abs(want.ymax - got.ymax) < sy)
    }

    private fun someWindow(r: Random): GraphWindow {
        val w = 10.0.pow(r.nextDouble(-6.0, 8.0)); val h = w * 10.0.pow(r.nextDouble(-1.0, 1.0))
        val x = (if (r.nextBoolean()) 0.0 else r.nextDouble(-20.0, 20.0)) * w; val y = (if (r.nextBoolean()) 0.0 else r.nextDouble(-20.0, 20.0)) * h
        return GraphWindow(x - w * r.nextDouble(), x + w, y - h * r.nextDouble(), y + h)
    }

    @Test fun positionsAndGraphPointsAgree() {
        // The OS puts Xmin at the middle of the first dot and Xmax at the middle of the 95th.
        assertEquals(-10.0, std.xAt(0.5, full), 1e-12); assertEquals(10.0, std.xAt(94.5, full), 1e-12)
        assertEquals(10.0, std.yAt(0.5, full), 1e-12); assertEquals(-10.0, std.yAt(62.5, full), 1e-12)
        assertEquals(47.5, std.dotX(0.0, full), 1e-12); assertEquals(31.5, std.dotY(0.0, full), 1e-12)
        val r = Random(1)
        repeat(2000) {
            val a = areas.random(r); val w = someWindow(r); val x = r.nextDouble(-20.0, 120.0); val y = r.nextDouble(-20.0, 90.0)
            assertEquals(x, w.dotX(w.xAt(x, a), a), 1e-5); assertEquals(y, w.dotY(w.yAt(y, a), a), 1e-5)
        }
    }

    @Test fun dragsWorkedByHand() {
        fun dragged(x0: Double, y0: Double, x1: Double, y1: Double): GraphWindow { val f = GraphFingers(); f.land(1, x0, y0, GraphView(std, full)); f.place(1, x1, y1); return f.follow() }
        // The picture goes right by a quarter of the width: what was to the left comes into view.
        near(GraphWindow(-15.0, 5.0, -10.0, 10.0), dragged(10.0, 30.0, 33.5, 30.0))
        // It goes down by a quarter of the height: what was above comes into view.
        near(GraphWindow(-10.0, 10.0, -5.0, 15.0), dragged(50.0, 10.0, 50.0, 25.5))
        // Where the finger lands makes no difference.
        near(dragged(3.0, 3.0, 13.0, 8.0), dragged(80.0, 50.0, 90.0, 55.0))
    }

    @Test fun pinchesWorkedByHand() {
        // Two fingers spread to twice as far apart around the middle of the graph: half the window, same middle.
        val f = GraphFingers(); f.land(1, 37.5, 31.5, GraphView(std, full)); f.land(2, 57.5, 31.5, GraphView(std, full))
        f.place(1, 27.5, 31.5); f.place(2, 67.5, 31.5)
        near(GraphWindow(-5.0, 5.0, -5.0, 5.0), f.follow())
        // Pinched to half as far apart around the first dot: twice the window, from that corner.
        val g = GraphFingers(); g.land(1, -9.5, 0.5, GraphView(std, full)); g.land(2, 10.5, 0.5, GraphView(std, full))
        g.place(1, -4.5, 0.5); g.place(2, 5.5, 0.5)
        near(GraphWindow(-10.0, 30.0, -30.0, 10.0), g.follow())
    }

    /** The rule itself: whatever the fingers do, the graph points under them stay under them. */
    @Test fun thePointUnderTheFingersStaysThere() {
        val r = Random(2)
        repeat(3000) {
            val a = areas.random(r); val w = someWindow(r); val f = GraphFingers()
            val at = HashMap<Long, DoubleArray>()
            fun mid(i: Int) = at.values.sumOf { it[i] } / at.size
            f.land(0, r.nextDouble(0.0, a.width.toDouble()), r.nextDouble(0.0, a.height.toDouble()), GraphView(w, a)); at[0] = doubleArrayOf(f.midX, f.midY)
            var held = f.window.xAt(mid(0), a) to f.window.yAt(mid(1), a)
            var next = 1L
            repeat(12) {
                val before = f.window
                when (r.nextInt(5)) {
                    0 -> if (at.size < 4) { val p = doubleArrayOf(r.nextDouble(0.0, 96.0), r.nextDouble(0.0, 64.0)); f.land(next, p[0], p[1], GraphView(std, a)); at[next++] = p; assertEquals("a landing never moves the graph", before, f.window); held = f.window.xAt(mid(0), a) to f.window.yAt(mid(1), a) }
                    1 -> if (at.size > 1) { val id = at.keys.random(r); f.lift(id); at.remove(id); assertEquals("a lift never moves the graph", before, f.window); held = f.window.xAt(mid(0), a) to f.window.yAt(mid(1), a) }
                    else -> {
                        for ((id, p) in at) { p[0] += r.nextDouble(-12.0, 12.0); p[1] += r.nextDouble(-12.0, 12.0); f.place(id, p[0], p[1]) }
                        val now = f.follow()
                        assertEquals("across", mid(0), now.dotX(held.first, a), 1e-3); assertEquals("down", mid(1), now.dotY(held.second, a), 1e-3)
                        if (at.size == 1) { assertEquals(before.stepX(a), now.stepX(a), before.stepX(a) * 1e-6); assertEquals(before.stepY(a), now.stepY(a), before.stepY(a) * 1e-6) }
                        assertEquals("both directions zoom alike", w.stepX(a) / now.stepX(a), w.stepY(a) / now.stepY(a), w.stepX(a) / now.stepX(a) * 1e-6)
                    }
                }
            }
        }
    }

    /** What 0.7.1 got wrong: a second touch started from where the first one ended. */
    @Test fun eachTouchStartsAfresh() {
        val f = GraphFingers()
        f.land(1, 80.0, 60.0, GraphView(std, full)); f.place(1, 90.0, 60.0); f.follow(); f.letGo()
        f.land(1, 5.0, 5.0, GraphView(std, full))
        assertEquals(std, f.window)
        f.place(1, 15.0, 5.0)
        near(GraphWindow(-10 - 10 * std.stepX(full), 10 - 10 * std.stepX(full), -10.0, 10.0), f.follow())
    }

    @Test fun pansSettleOnWholeDotsWithinHalfADot() {
        val r = Random(3)
        repeat(3000) {
            val a = areas.random(r); val w = someWindow(r); val f = GraphFingers()
            f.land(1, r.nextDouble(0.0, 90.0), r.nextDouble(0.0, 60.0), GraphView(w, a))
            f.place(1, r.nextDouble(-20.0, 110.0), r.nextDouble(-20.0, 80.0))
            val raw = f.follow(); val s = f.settled()
            val movedX = (s.xmin - w.xmin) / w.stepX(a); val movedY = (s.ymax - w.ymax) / w.stepY(a)
            assertEquals("whole dots across", round(movedX), movedX, 1e-4); assertEquals("whole dots down", round(movedY), movedY, 1e-4)
            assertTrue("within half a dot", abs(raw.xmin - s.xmin) / w.stepX(a) <= 0.501 && abs(raw.ymax - s.ymax) / w.stepY(a) <= 0.501)
            assertEquals("the scale is untouched", w.xmax - w.xmin, s.xmax - s.xmin, (w.xmax - w.xmin) * 1e-9)
        }
    }

    @Test fun aFriendlyWindowStaysFriendly() {
        val decimal = GraphWindow(-4.7, 4.7, -3.1, 3.1)       // ZDecimal: 0.1 to a dot
        val f = GraphFingers(); f.land(1, 40.0, 30.0, GraphView(decimal, full)); f.place(1, 47.3, 25.6); f.follow()
        val s = f.settled()
        // As the calculator will hold it, in 14 digits.
        val held = listOf(s.xmin, s.xmax, s.ymin, s.ymax).map { TiFloat.decode(TiFloat.encode(it))!! }
        assertEquals(listOf(-5.4, 4.0, -3.5, 2.7), held)
        // A finger that comes back to where it landed has changed nothing, down to the last digit.
        val odd = GraphWindow(-9.8312345678901, 10.168765432109, -10.0, 10.000000000001)
        f.letGo(); f.land(1, 30.0, 20.0, GraphView(odd, full)); f.place(1, 42.0, 11.0); f.follow(); f.place(1, 30.3, 19.8); f.follow(); assertEquals(odd, f.settled())
        // Every whole-dot pan of it, both ways, is still a number of tenths, and nought is nought.
        for (n in -200..200) {
            f.letGo(); f.land(1, 47.5, 31.5, GraphView(decimal, full)); f.place(1, 47.5 + n, 31.5 - n); f.follow(); val w = f.settled()
            for (v in listOf(w.xmin, w.xmax, w.ymin, w.ymax)) assertEquals("panned by $n", round(v * 10) / 10, TiFloat.decode(TiFloat.encode(v))!!, 0.0)
        }
    }

    @Test fun aSmallChangeOfSpreadIsATwoFingerPan() {
        val f = GraphFingers(); f.land(1, 30.0, 20.0, GraphView(std, full)); f.land(2, 60.0, 40.0, GraphView(std, full))
        f.place(1, 34.0, 23.0); f.place(2, 64.6, 43.3); f.follow()
        val s = f.settled()
        assertEquals("no zoom", 20.0, s.xmax - s.xmin, 1e-9); assertEquals(20.0, s.ymax - s.ymin, 1e-9)
        assertEquals("the middle moved 4 across", -4.0, (s.xmin + 10) / std.stepX(full), 0.51)
    }

    @Test fun zoomsGiveShortNumbersCloseToTheFingers() {
        val r = Random(4)
        repeat(3000) {
            val a = areas.random(r); val w = someWindow(r); val f = GraphFingers()
            val cx = r.nextDouble(20.0, 70.0); val cy = r.nextDouble(15.0, 45.0); val from = r.nextDouble(5.0, 25.0)
            f.land(1, cx - from, cy, GraphView(w, a)); f.land(2, cx + from, cy, GraphView(w, a))
            val to = from * (if (r.nextBoolean()) r.nextDouble(1.1, 4.0) else r.nextDouble(0.2, 0.9))
            f.place(1, cx - to, cy); f.place(2, cx + to, cy)
            val raw = f.follow(); val s = f.settled()
            val digits = java.math.BigDecimal.valueOf(TiFloat.decode(TiFloat.encode(s.stepX(a)))!!).round(java.math.MathContext(9)).stripTrailingZeros().precision()
            assertTrue("a step of three digits, got ${s.stepX(a)}", digits <= 3)
            assertEquals("x = 0 is on a dot", 0.0, abs(s.xmin / s.stepX(a) - round(s.xmin / s.stepX(a))), 1e-4)
            assertEquals("y = 0 is on a dot", 0.0, abs(s.ymax / s.stepY(a) - round(s.ymax / s.stepY(a))), 1e-4)
            // Nothing on the graph is more than a dot and a bit from where the fingers had it, and the point between them hardly moves.
            for (d in listOf(0.5, cx, a.cols + 0.5)) assertTrue("across at $d", abs(s.dotX(raw.xAt(d, a), a) - d) < 1.1)
            assertTrue("between the fingers", abs(s.dotX(raw.xAt(cx, a), a) - cx) <= 0.51 && abs(s.dotY(raw.yAt(cy, a), a) - cy) <= 0.51)
        }
    }

    /** The OS refuses a step under about a billionth of the numbers beside it, and nothing over 1E100. */
    @Test fun noPinchReachesAWindowTheOsRefuses() {
        val r = Random(5)
        fun fine(w: GraphWindow, a: GraphArea) {
            assertTrue("$w", w.isSane())
            val x = max(abs(w.xmin), abs(w.xmax)); val y = max(abs(w.ymin), abs(w.ymax))
            assertTrue("x step ${w.stepX(a)} beside $x", w.stepX(a) > 1.05e-9 * x); assertTrue("y step ${w.stepY(a)} beside $y", w.stepY(a) > 1.05e-9 * y)
            for (v in listOf(w.xmin, w.xmax, w.ymin, w.ymax)) assertEquals(v, TiFloat.decode(TiFloat.encode(v))!!, abs(v) * 1e-12)
        }
        repeat(400) {
            val a = areas.random(r); var w = GraphWindow(-10.0, 10.0, -10.0, 10.0)
            val out = r.nextBoolean(); val cx = r.nextDouble(0.0, 94.0); val cy = r.nextDouble(0.0, 62.0)
            repeat(60) {                                      // pinch after pinch the same way
                val f = GraphFingers(); val (from, to) = if (out) 40.0 to 8.0 else 8.0 to 40.0
                f.land(1, cx - from, cy, GraphView(w, a)); f.land(2, cx + from, cy, GraphView(w, a)); f.place(1, cx - to, cy); f.place(2, cx + to, cy)
                fine(f.follow(), a); w = f.settled(); fine(w, a)
            }
        }
    }

    @Test fun fingersOnTopOfEachOtherDontLeap() {
        val f = GraphFingers(); f.land(1, 40.0, 30.0, GraphView(std, full)); f.land(2, 40.0, 30.0, GraphView(std, full))
        f.place(2, 41.0, 30.0)
        assertEquals("no zoom from a hair's breadth", 20.0, f.follow().let { it.xmax - it.xmin }, 1e-9)
        f.place(1, 30.0, 30.0); f.place(2, 50.0, 30.0)
        assertTrue(f.follow().isSane())
    }

    /** Drawing the old picture where the fingers have it puts every graph point where the new window says it is. */
    @Test fun aMovedPictureLinesUpWithTheWindow() {
        val r = Random(6)
        repeat(3000) {
            val a = areas.random(r); val w = someWindow(r); val v = GraphView(w, a)
            val zoom = 2.0.pow(r.nextDouble(-2.0, 2.0)); val cx = w.xAt(r.nextDouble(0.0, 94.0), a); val cy = w.yAt(r.nextDouble(0.0, 62.0), a)
            val t = GraphWindow(cx - w.stepX(a) * 40 / zoom, cx + w.stepX(a) * (a.cols - 40) / zoom, cy - w.stepY(a) * 20 / zoom, cy + w.stepY(a) * (a.rows - 20) / zoom)
            val p = v.linedUpWith(t)
            val dx = r.nextDouble(0.0, 95.0); val dy = r.nextDouble(0.0, 63.0)
            assertEquals(t.dotX(w.xAt(dx, a), a), dx * p.scaleX + p.shiftX, 1e-4); assertEquals(t.dotY(w.yAt(dy, a), a), dy * p.scaleY + p.shiftY, 1e-4)
        }
    }
}
