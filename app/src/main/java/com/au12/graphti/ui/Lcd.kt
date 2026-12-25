package com.au12.graphti.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.au12.graphti.core.GraphArea
import com.au12.graphti.core.LcdFrame
import com.au12.graphti.core.LcdStyle
import com.au12.graphti.core.NativeCore
import com.au12.graphti.core.Placement
import com.au12.graphti.theme.Theme
import kotlin.math.abs
import kotlin.math.round

/**
 * Where the calculator's 96 x 64 dots are on this phone's screen, in pixels, measured from the faceplate as it was
 * laid out. This is the one place pixels and dots meet: the screen is drawn from it and touches are read through it,
 * so the two can't disagree, whatever the phone.
 */
class LcdGeometry(val left: Float, val top: Float, val dot: Float) {
    fun dotX(px: Float): Double = ((px - left) / dot).toDouble()
    fun dotY(py: Float): Double = ((py - top) / dot).toDouble()

    /** The edge between two columns or rows, on a whole pixel so the dots stay sharp. */
    fun columnEdge(i: Int): Float = round(left + i * dot)
    fun rowEdge(i: Int): Float = round(top + i * dot)

    fun rect(a: GraphArea) = Rect(columnEdge(a.left), rowEdge(a.top), columnEdge(a.left + a.width), rowEdge(a.top + a.height))

    override fun toString() = "dots of %.2f px from %.0f,%.0f".format(java.util.Locale.US, dot, left, top)

    companion object {
        /** The largest screen that fits inside the glass, centred in it. */
        fun of(theme: Theme, fit: Fit): LcdGeometry {
            val l = theme.lcd
            val dot = minOf((l.w - 2f * l.inset) * fit.scale / NativeCore.LCD_W, (l.h - 2f * l.inset) * fit.scale / NativeCore.LCD_H).coerceAtLeast(0.01f)
            val c = fit.rect(l.x, l.y, l.w, l.h).center
            return LcdGeometry(round(c.x - dot * NativeCore.LCD_W / 2f), round(c.y - dot * NativeCore.LCD_H / 2f), dot)
        }
    }
}

/**
 * A frame's dots as a 96 x 64 bitmap, remade only when the frame changes. Clear dots are a touch grey on the real
 * thing; that shade is left out of the bitmap and given as [haze], so it can be laid evenly over the whole screen and
 * a graph moved by a finger has no edges.
 */
private class DotImage {
    private val argb = IntArray(NativeCore.LCD_W * NativeCore.LCD_H)
    private val bitmap = Bitmap.createBitmap(NativeCore.LCD_W, NativeCore.LCD_H, Bitmap.Config.ARGB_8888)
    private val image = bitmap.asImageBitmap()
    private var frame: LcdFrame? = null; private var ink = 0; private var crisp = false
    var haze = 0f; private set

    fun of(f: LcdFrame, color: Color, crisply: Boolean): ImageBitmap {
        val rgb = color.toArgbInt() and 0x00FFFFFF
        if (f === frame && rgb == ink && crisply == crisp) return image
        val clear = if (crisply) 0 else f.dots.minOf { it.toInt() and 0xFF }.coerceAtMost(200)
        for (i in argb.indices) {
            val d = f.dots[i].toInt() and 0xFF
            argb[i] = ((if (crisply) (if (d >= 96) 255 else 0) else (d - clear) * 255 / (255 - clear)) shl 24) or rgb
        }
        haze = clear / 255f
        bitmap.setPixels(argb, 0, NativeCore.LCD_W, 0, 0, NativeCore.LCD_W, NativeCore.LCD_H)
        frame = f; ink = rgb; crisp = crisply
        return image
    }
}

/** The live screen. Redrawn only when the calculator has a new picture or a finger moves the one on show. */
@Composable
internal fun LcdLayer(theme: Theme, fit: Fit, at: LcdGeometry, frame: State<LcdFrame>, hold: State<GraphHold?>, style: LcdStyle) {
    val dots = remember { DotImage() }

    Canvas(Modifier.fillMaxSize()) {
        val s = fit.scale
        val l = theme.lcd
        val outer = fit.rect(l.x, l.y, l.w, l.h)
        drawRoundRect(parseColor(l.bezel), outer.topLeft, outer.size, CornerRadius(l.bezelRadius * s))

        val glass = fit.rect(l.x + l.inset / 2f, l.y + l.inset / 2f, l.w - l.inset, l.h - l.inset)
        val glassRadius = CornerRadius((l.bezelRadius - l.inset / 2f).coerceAtLeast(0f) * s)
        val backlit = style == LcdStyle.BACKLIT
        val glassColor = if (backlit) Color(0xFF8FE3D5) else parseColor(l.glass)
        val pixelColor = if (backlit) Color(0xFF0C2B2A) else parseColor(l.pixel)
        if (backlit) drawRoundRect(Brush.radialGradient(listOf(Color(0xFFA9F0E4), Color(0xFF6FD0C1)), glass.center, glass.width * 0.75f), glass.topLeft, glass.size, glassRadius)
        else drawRoundRect(glassColor, glass.topLeft, glass.size, glassRadius)

        val crisp = style == LcdStyle.CRISP
        val f = frame.value
        val image = dots.of(f, pixelColor, crisp)
        val gap = if (crisp) null else glassColor.copy(alpha = 0.55f)
        val whole = at.rect(SCREEN)
        if (dots.haze > 0f) drawRect(pixelColor.copy(alpha = 1f - (1f - dots.haze) * (1f - dots.haze * SHADOW)), whole.topLeft, whole.size)

        // A graph held by fingers, or waiting for the calculator to draw it where they left it, is this picture moved.
        val graph = f.graph
        val held = hold.value?.takeIf { f.answered < it.ticket }
        if (graph == null || held == null) drawDots(image, at, gap)
        else {
            // A full-screen graph has the screen to itself. (Its last column and row are never plotted on; the OS puts
            // its busy mark there, which stays behind.)
            val split = graph.area != GraphArea.FULL
            val r = if (split) at.rect(graph.area) else whole
            if (split) clipRect(r.left, r.top, r.right, r.bottom, ClipOp.Difference) { drawDots(image, at, gap) }
            clipRect(r.left, r.top, r.right, r.bottom) { drawMoved(image, at, graph.area, graph.linedUpWith(held.window), gap) }
        }

        // the recess: a soft shade along the top edge of the glass
        drawRoundRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.2f), Color.Transparent), glass.top, glass.top + 9f * s), glass.topLeft, Size(glass.width, 9f * s), glassRadius)
    }
}

private const val SHADOW_X = 0.28f; private const val SHADOW_Y = 0.34f        // of a dot
private const val SHADOW = 0.2f
private const val GAP = 0.14f

/** The whole screen where it belongs. [gap] is the colour between the dots, or null for solid ones. */
private fun DrawScope.drawDots(image: ImageBitmap, at: LcdGeometry, gap: Color?) {
    withTransform({ translate(at.left, at.top); scale(at.dot, at.dot, Offset.Zero) }) {
        // soft shadow of each dot on the backing, as on a reflective panel
        if (gap != null) withTransform({ translate(SHADOW_X, SHADOW_Y) }) { drawImage(image, alpha = SHADOW, filterQuality = FilterQuality.None) }
        drawImage(image, filterQuality = FilterQuality.None)
    }
    if (gap == null || at.dot < 3f) return
    val wide = round(at.dot * GAP).coerceAtLeast(1f); val back = (wide / 2f).toInt().toFloat()
    val x0 = at.columnEdge(0); val y0 = at.rowEdge(0)
    val w = at.columnEdge(NativeCore.LCD_W) - x0; val h = at.rowEdge(NativeCore.LCD_H) - y0
    for (i in 1 until NativeCore.LCD_W) drawRect(gap, Offset(at.columnEdge(i) - back, y0), Size(wide, h))
    for (i in 1 until NativeCore.LCD_H) drawRect(gap, Offset(x0, at.rowEdge(i) - back), Size(w, wide))
}

/** The graph's part of the screen, moved and scaled to where the fingers have it. The caller clips to the graph. */
private fun DrawScope.drawMoved(image: ImageBitmap, at: LcdGeometry, a: GraphArea, p: Placement, gap: Color?) {
    if (p.scaleX !in SEEN || p.scaleY !in SEEN) return          // nothing recognisable is left of it
    if (abs(p.scaleX - 1.0) < 1e-6 && abs(p.scaleY - 1.0) < 1e-6) {
        // A plain pan moves by whole pixels, so the dots look just as they do at rest.
        val r = at.rect(a)
        withTransform({ translate(round(p.shiftX.toFloat() * at.dot), round(p.shiftY.toFloat() * at.dot)); clipRect(r.left, r.top, r.right, r.bottom) }) { drawDots(image, at, gap) }
        return
    }
    val from = IntOffset(a.left, a.top); val size = IntSize(a.width, a.height)
    val dot = at.dot * minOf(p.scaleX, p.scaleY).toFloat()
    val quality = if (dot < 2.5f) FilterQuality.Medium else FilterQuality.None      // thin lines would fall between the pixels
    withTransform({
        translate(at.left, at.top); scale(at.dot, at.dot, Offset.Zero)
        translate(p.shiftX.toFloat(), p.shiftY.toFloat()); scale(p.scaleX.toFloat(), p.scaleY.toFloat(), Offset.Zero)
    }) {
        if (gap != null) withTransform({ translate(SHADOW_X, SHADOW_Y) }) { drawImage(image, from, size, from, size, alpha = SHADOW, filterQuality = quality) }
        drawImage(image, from, size, from, size, filterQuality = quality)
        if (gap == null || dot < 3f) return@withTransform
        for (i in 1 until a.width) drawRect(gap, Offset(a.left + i - GAP / 2f, a.top.toFloat()), Size(GAP, a.height.toFloat()))
        for (i in 1 until a.height) drawRect(gap, Offset(a.left.toFloat(), a.top + i - GAP / 2f), Size(a.width.toFloat(), GAP))
    }
}

private val SEEN = 0.01..100.0
private val SCREEN = GraphArea(0, 0, NativeCore.LCD_W - 1, NativeCore.LCD_H - 1)
