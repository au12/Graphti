package com.au12.graphti.core

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

/*
 * The arithmetic of moving a graph with fingers.
 *
 * Nothing in this file knows about phones. A position is in screen dots, measured from the top-left corner of
 * the calculator's 96 x 64 screen, so the dot in column i covers i to i + 1 and its middle is i + 0.5. The
 * faceplate turns a touch into dots from the screen as it was actually laid out (LcdGeometry), which is why
 * the same arithmetic is right on every phone, density, orientation and window size.
 */

/**
 * The part of the screen the graph is plotted in. [cols] and [rows] count the OS's steps across it, one fewer
 * than the dots: 94 x 62 on the full screen, 94 x 30 in Horiz, 46 x 50 in G-T.
 */
data class GraphArea(val left: Int, val top: Int, val cols: Int, val rows: Int) {
    val width get() = cols + 1
    val height get() = rows + 1

    /** Whether a position is on the graph, or within [slack] dots of it. */
    fun contains(x: Double, y: Double, slack: Double = 0.0) =
        x >= left - slack && x <= left + width + slack && y >= top - slack && y <= top + height + slack

    companion object { val FULL = GraphArea(0, 0, 94, 62) }
}

/** The window variables: the graph units at the middle of the first and last dots plotted. */
data class GraphWindow(val xmin: Double, val xmax: Double, val ymin: Double, val ymax: Double) {
    fun isSane() = xmin.isFinite() && xmax.isFinite() && ymin.isFinite() && ymax.isFinite() && xmax > xmin && ymax > ymin &&
        xmax - xmin < 1e90 && ymax - ymin < 1e90

    override fun toString() = "X %.6g to %.6g, Y %.6g to %.6g".format(java.util.Locale.US, xmin, xmax, ymin, ymax)

    /** Graph units from one dot to the next. */
    fun stepX(a: GraphArea) = (xmax - xmin) / a.cols
    fun stepY(a: GraphArea) = (ymax - ymin) / a.rows

    /** The graph point at a position on the screen. */
    fun xAt(dotX: Double, a: GraphArea) = xmin + (dotX - a.left - 0.5) * stepX(a)
    fun yAt(dotY: Double, a: GraphArea) = ymax - (dotY - a.top - 0.5) * stepY(a)

    /** Where a graph point falls on the screen. */
    fun dotX(x: Double, a: GraphArea) = a.left + 0.5 + (x - xmin) / stepX(a)
    fun dotY(y: Double, a: GraphArea) = a.top + 0.5 + (ymax - y) / stepY(a)

    /** The same view of the graph, to within a hundredth of a dot. */
    fun matches(o: GraphWindow, a: GraphArea): Boolean {
        val sx = stepX(a) * 0.01; val sy = stepY(a) * 0.01
        return abs(xmin - o.xmin) < sx && abs(xmax - o.xmax) < sx && abs(ymin - o.ymin) < sy && abs(ymax - o.ymax) < sy
    }

    /**
     * The window to give the calculator when the fingers have brought the graph from [start] to this one, tidied
     * by a dot at most around ([focusX], [focusY]), where the fingers are:
     *
     * - A pan moves by whole dots. The calculator then redraws what was already showing dot for dot where the
     *   fingers left it, and a friendly window (0.1 to a dot, say) stays friendly.
     * - A zoom gets a step of three significant digits and puts 0 on a dot in each direction, so the WINDOW
     *   screen and TRACE show short numbers.
     */
    fun settled(start: GraphWindow, a: GraphArea, focusX: Double, focusY: Double): GraphWindow {
        val x = xAt(focusX, a); val y = yAt(focusY, a)
        val across = focusX - a.left - 0.5; val down = focusY - a.top - 0.5      // the focus, in steps from the first dot
        if (abs(start.stepX(a) / stepX(a) - 1.0) < SAME_SCALE) {
            val sx = start.stepX(a); val sy = start.stepY(a)
            val right = round((x - across * sx - start.xmin) / sx) * sx
            val up = round((y + down * sy - start.ymax) / sy) * sy
            fun moved(v: Double, by: Double, step: Double) = if (by == 0.0) v else clean(v + by, step)
            return GraphWindow(moved(start.xmin, right, sx), moved(start.xmax, right, sx), moved(start.ymin, up, sy), moved(start.ymax, up, sy))
        }
        val sx = tidy(stepX(a)); val sy = tidy(stepY(a))
        val first = round((x - across * sx) / sx); val top = round((y + down * sy) / sy)
        return GraphWindow(steps(first, sx), steps(first + a.cols, sx), steps(top - a.rows, sy), steps(top, sy))
    }

    companion object {
        /** A pinch that ends within this share of where it began was a two-finger pan. */
        const val SAME_SCALE = 0.03

        private val THREE_DIGITS = MathContext(3, RoundingMode.HALF_EVEN)
        private fun tidy(step: Double) = BigDecimal(step).round(THREE_DIGITS).toDouble()
        /** Drop the last crumbs of binary arithmetic, a billionth of a dot, so that 0 is 0 and not 4.4E-16. */
        private fun clean(v: Double, step: Double) =
            BigDecimal(v).setScale(10 - floor(log10(step)).toInt(), RoundingMode.HALF_EVEN).toDouble()
        /** [n] steps, worked out in decimal so the calculator gets 1.2 and not 1.1999999999999. */
        private fun steps(n: Double, step: Double) = (BigDecimal(n) * BigDecimal.valueOf(step)).toDouble()
    }
}

/** A picture of the graph: the window it was plotted for and where on the screen it is. */
data class GraphView(val window: GraphWindow, val area: GraphArea) {
    /** How to draw this picture so that it lines up with [target]. */
    fun linedUpWith(target: GraphWindow): Placement {
        val sx = window.stepX(area) / target.stepX(area)
        val sy = window.stepY(area) / target.stepY(area)
        return Placement(sx, sy,
            target.dotX(window.xmin, area) - (area.left + 0.5) * sx,
            target.dotY(window.ymax, area) - (area.top + 0.5) * sy)
    }
}

/** Where a moved picture is drawn: the dot at p goes to p * scale + shift, in each direction. */
data class Placement(val scaleX: Double, val scaleY: Double, val shiftX: Double, val shiftY: Double)

/**
 * Fingers holding the graph. The one rule: the graph point between the fingers when they took hold stays between
 * them wherever they go. With one finger that is a pan; with more, how far they spread sets the zoom.
 *
 * A finger landing or lifting takes a fresh hold where the graph is at that moment, so the graph never jumps.
 */
class GraphFingers {
    private class Spot(var x: Double, var y: Double)
    private val spots = LinkedHashMap<Long, Spot>()

    var area = GraphArea.FULL; private set
    /** The graph's window when the first finger landed. */
    var start = GraphWindow(-10.0, 10.0, -10.0, 10.0); private set
    /** The window that keeps the held point under the fingers. */
    var window = start; private set

    private var held = start                        // the window when these fingers took hold
    private var holdX = 0.0; private var holdY = 0.0  // the graph point between them
    private var holdSpread = 0.0                    // and how far apart they were

    val count get() = spots.size
    val midX get() = spots.values.sumOf { it.x } / spots.size
    val midY get() = spots.values.sumOf { it.y } / spots.size
    operator fun contains(id: Long) = id in spots

    /** A finger lands at a position. For the first one, [showing] is the graph as it is on the screen. */
    fun land(id: Long, x: Double, y: Double, showing: GraphView) {
        if (spots.isEmpty()) { area = showing.area; start = showing.window; window = showing.window }
        spots[id] = Spot(x, y)
        takeHold()
    }

    /** Where a finger is now. Call [follow] once every finger that moved has been placed. */
    fun place(id: Long, x: Double, y: Double) { spots[id]?.let { it.x = x; it.y = y } }

    fun follow(): GraphWindow {
        if (spots.isEmpty()) return window
        val zoom = if (spots.size < 2) 1.0 else (max(spread(), CLOSEST) / max(holdSpread, CLOSEST)).coerceIn(widest(), closest())
        val sx = held.stepX(area) / zoom; val sy = held.stepY(area) / zoom
        val xmin = holdX - (midX - area.left - 0.5) * sx
        val ymax = holdY + (midY - area.top - 0.5) * sy
        window = GraphWindow(xmin, xmin + area.cols * sx, ymax - area.rows * sy, ymax)
        return window
    }

    fun lift(id: Long) { if (spots.remove(id) != null && spots.isNotEmpty()) takeHold() }
    fun letGo() = spots.clear()

    /** The window to ask the calculator for, for the graph as the fingers have it now. */
    fun settled(): GraphWindow = window.settled(start, area, midX, midY)

    private fun takeHold() {
        held = window
        holdX = held.xAt(midX, area); holdY = held.yAt(midY, area)
        holdSpread = spread()
    }

    /** How far the fingers are from the point between them, on average. */
    private fun spread(): Double { val cx = midX; val cy = midY; return spots.values.sumOf { hypot(it.x - cx, it.y - cy) } / spots.size }

    // The OS stops with ERR:WINDOW RANGE when a step is less than about a billionth of the numbers it is added to.
    // A window that is already past a limit (typed in by hand) is left alone, but a pinch won't take it further.
    private fun closest() = min(
        held.stepX(area) / min(held.stepX(area), max(SMALLEST, FINEST * abs(holdX))),
        held.stepY(area) / min(held.stepY(area), max(SMALLEST, FINEST * abs(holdY))))
    private fun widest() = max(
        held.stepX(area) / max(held.stepX(area), WIDEST),
        held.stepY(area) / max(held.stepY(area), WIDEST))

    private companion object {
        const val FINEST = 2.5e-9        // smallest step, beside the coordinate it is at
        const val SMALLEST = 1e-20
        const val WIDEST = 1e20
        const val CLOSEST = 2.0          // dots: fingers can't get closer, and a ratio of nearly nothing would leap
    }
}
