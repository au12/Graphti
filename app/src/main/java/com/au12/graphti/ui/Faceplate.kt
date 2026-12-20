package com.au12.graphti.ui

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.au12.graphti.core.CalcKey
import com.au12.graphti.core.LcdSource
import com.au12.graphti.core.LcdStyle
import com.au12.graphti.core.NativeCore
import com.au12.graphti.theme.Theme
import com.au12.graphti.theme.ThemeKey

fun parseColor(hex: String): Color = Color(android.graphics.Color.parseColor(hex))

/** Where a theme lands on the device: uniform scale plus an offset that centres it. */
class Fit(val scale: Float, val dx: Float, val dy: Float) {
    fun rect(x: Float, y: Float, w: Float, h: Float) = Rect(dx + x * scale, dy + y * scale, dx + (x + w) * scale, dy + (y + h) * scale)
}

fun fitTheme(theme: Theme, width: Float, height: Float, biasX: Float = 0.5f, biasY: Float = 0.5f): Fit {
    val scale = minOf(width / theme.width, height / theme.height)
    return Fit(scale, (width - theme.width * scale) * biasX, (height - theme.height * scale) * biasY)
}

/**
 * The calculator: keys drawn from [theme], the live screen, and multi-touch input.
 * Double-tapping the screen calls [onLcdDoubleTap].
 */
@Composable
fun Faceplate(
    theme: Theme,
    lcd: LcdSource,
    lcdStyle: LcdStyle,
    haptics: Boolean,
    onPress: (CalcKey) -> Unit,
    onRelease: (CalcKey) -> Unit,
    onLcdDoubleTap: () -> Unit,
    modifier: Modifier = Modifier,
    initiallyPressed: Set<String> = emptySet(),
    /** When true, one or two fingers on the screen pan and zoom the graph. */
    graphGestures: Boolean = false,
    /** A finished pan/zoom, in screen pixels: the picture was scaled by `scale` about (0,0) then moved by (dx, dy). */
    onGraphGesture: (dx: Double, dy: Double, scale: Double) -> Unit = { _, _, _ -> },
    /** Where the faceplate sits when it doesn't fill the space: 0 = left/top, 0.5 = centred, 1 = right/bottom. */
    biasX: Float = 0.5f,
    biasY: Float = 0.5f,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val pressed = remember { mutableStateMapOf<String, Boolean>().apply { for (k in initiallyPressed) put(k, true) } }
    val press by rememberUpdatedState(onPress)
    val letGo by rememberUpdatedState(onRelease)
    val typeface = remember { runCatching { Typeface.createFromAsset(context.assets, "fonts/BarlowCondensed-SemiBold.ttf") }.getOrDefault(Typeface.DEFAULT_BOLD) }
    val hapticsOn by rememberUpdatedState(haptics)
    val doubleTap by rememberUpdatedState(onLcdDoubleTap)
    val gesturesOn by rememberUpdatedState(graphGestures)
    val gestureDone by rememberUpdatedState(onGraphGesture)
    var preview by remember { mutableStateOf<GraphPreview?>(null) }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = with(LocalDensity.current) { maxWidth.toPx() }
        val h = with(LocalDensity.current) { maxHeight.toPx() }
        val fit = remember(theme, w, h, biasX, biasY) { fitTheme(theme, w, h, biasX, biasY) }
        val keys = remember(theme) { theme.keys.mapNotNull { k -> CalcKey.fromId(k.key)?.let { it to k } } }
        val lcdRect = remember(theme, fit) { fit.rect(theme.lcd.x, theme.lcd.y, theme.lcd.w, theme.lcd.h) }
        val area = remember(theme, fit) { lcdArea(theme, fit) }

        Canvas(
            Modifier.fillMaxSize().pointerInput(theme, fit) {
                val active = HashMap<PointerId, CalcKey>()
                var lastLcdTap = 0L
                // Fingers on the screen, for graph pan and zoom.
                val screenFingers = HashMap<PointerId, Offset>()
                var base = GraphPreview(1.0, 0.0, 0.0)       // committed part of the gesture
                var startCentroid = Offset.Zero; var startSpan = 0f
                var moved = false
                fun centroid() = screenFingers.values.fold(Offset.Zero) { a, b -> a + b } / screenFingers.size.toFloat()
                fun span(): Float { val v = screenFingers.values.toList(); return if (v.size < 2) 0f else (v[0] - v[1]).getDistance() }
                fun current(): GraphPreview {
                    if (screenFingers.isEmpty()) return base
                    val c = centroid(); val sp = span()
                    val sc = if (startSpan > 0f && sp > 0f) (sp / startSpan).toDouble() else 1.0
                    // in screen-pixel units, with (0,0) at the top-left of the dot area
                    val cx = ((startCentroid.x - area.left) / area.px).toDouble(); val cy = ((startCentroid.y - area.top) / area.px).toDouble()
                    val dx = ((c.x - startCentroid.x) / area.px).toDouble(); val dy = ((c.y - startCentroid.y) / area.px).toDouble()
                    // partial: p -> sc*p + (c - sc*c + d); total = partial after base
                    return GraphPreview(sc * base.scale, sc * base.dx + (cx - sc * cx + dx), sc * base.dy + (cy - sc * cy + dy))
                }
                fun rebase() { base = current(); if (screenFingers.isNotEmpty()) { startCentroid = centroid(); startSpan = span() } }
                try {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            for (change in event.changes) {
                                val pos = change.position
                                if (change.changedToDown()) {
                                    if (lcdRect.contains(pos)) {
                                        val now = change.uptimeMillis
                                        if (screenFingers.isEmpty()) { base = GraphPreview(1.0, 0.0, 0.0); moved = false }
                                        rebase(); screenFingers[change.id] = pos; rebase()
                                        if (screenFingers.size > 1) { moved = true; lastLcdTap = 0 }
                                        else if (now - lastLcdTap < 320) { lastLcdTap = 0; doubleTap() } else lastLcdTap = now
                                    } else {
                                        val hit = keys.firstOrNull { (_, k) -> fit.rect(k.x, k.y, k.w, k.h).contains(pos) }
                                        if (hit != null) {
                                            active[change.id] = hit.first
                                            pressed[hit.second.key] = true
                                            press(hit.first)
                                            if (hapticsOn) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        }
                                    }
                                    change.consume()
                                } else if (change.changedToUp()) {
                                    if (screenFingers.containsKey(change.id)) {
                                        screenFingers[change.id] = pos; rebase(); screenFingers.remove(change.id); rebase()
                                        if (screenFingers.isEmpty()) {
                                            val g = base
                                            preview = null
                                            if (gesturesOn && moved && (kotlin.math.abs(g.scale - 1.0) > 0.03 || kotlin.math.abs(g.dx) > 1.0 || kotlin.math.abs(g.dy) > 1.0))
                                                gestureDone(g.dx, g.dy, g.scale)
                                        }
                                    }
                                    active.remove(change.id)?.let { key ->
                                        pressed.remove(key.id); letGo(key)
                                        if (hapticsOn) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_RELEASE)
                                    }
                                    change.consume()
                                } else if (change.pressed && screenFingers.containsKey(change.id)) {
                                    screenFingers[change.id] = pos
                                    if (!moved && (pos - startCentroid).getDistance() > 10f * fit.scale) { moved = true; lastLcdTap = 0 }
                                    if (gesturesOn && moved) { preview = current(); change.consume() }
                                } else if (change.pressed) {
                                    // Sliding well off a key lets go of it; it never rolls onto a neighbour.
                                    val key = active[change.id]
                                    if (key != null) {
                                        val k = keys.first { it.first == key }.second
                                        val slop = 14f * fit.scale
                                        val r = fit.rect(k.x, k.y, k.w, k.h)
                                        if (pos.x < r.left - slop || pos.x > r.right + slop || pos.y < r.top - slop || pos.y > r.bottom + slop) {
                                            active.remove(change.id); pressed.remove(key.id); letGo(key)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } finally {
                    for (key in active.values) { pressed.remove(key.id); letGo(key) }
                }
            }
        ) {
            drawFaceplate(theme, fit, typeface, pressed)
        }

        LcdLayer(theme, fit, lcd, lcdStyle, if (graphGestures) preview else null)
        AccessibilityLayer(keys, lcdRect, fit, press, letGo, doubleTap)
    }
}

/** A pan/zoom in progress: screen pixel p is drawn at scale*p + (dx, dy). */
data class GraphPreview(val scale: Double, val dx: Double, val dy: Double)

/** Where the 96 x 64 dots are drawn: top-left corner and size of one dot, in device pixels. */
class LcdArea(val left: Float, val top: Float, val px: Float)

fun lcdArea(theme: Theme, fit: Fit): LcdArea {
    val l = theme.lcd
    val s = fit.scale
    val outer = fit.rect(l.x, l.y, l.w, l.h)
    // Largest 3:2 dot area that fits inside the glass, on a whole number of device pixels per dot when possible.
    var px = minOf((l.w - 2f * l.inset) * s / NativeCore.LCD_W, (l.h - 2f * l.inset) * s / NativeCore.LCD_H)
    if (px >= 2f) px = kotlin.math.floor(px)
    return LcdArea(outer.center.x - px * NativeCore.LCD_W / 2f, outer.center.y - px * NativeCore.LCD_H / 2f, px)
}

private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)

internal fun DrawScope.drawFaceplate(theme: Theme, fit: Fit, typeface: Typeface, pressed: Map<String, Boolean>) {
    val s = fit.scale
    labelPaint.typeface = typeface

    for (p in theme.plates) {
        val st = theme.styles[p.style] ?: continue
        val r = fit.rect(p.x, p.y, p.w, p.h)
        val rad = CornerRadius(p.radius * s)
        drawRoundRect(parseColor(st.edge), Offset(r.left, r.top + 2f * s), r.size, rad)
        drawRoundRect(Brush.verticalGradient(listOf(parseColor(st.top), parseColor(st.bottom)), r.top, r.bottom), r.topLeft, r.size, rad)
    }

    for (k in theme.keys) {
        val st = theme.styles[k.style] ?: continue
        val full = fit.rect(k.x, k.y, k.w, k.h)
        val down = pressed[k.key] == true
        val above = k.legend == "above" && k.capHeight > 0f
        val capTop = if (above) full.bottom - k.capHeight * s else full.top
        val push = if (down) 1.5f * s else 0f
        val cap = Rect(full.left, capTop + push, full.right, full.bottom - 2f * s + push)
        val rad = CornerRadius(minOf((k.radius ?: st.radius) * s, cap.height / 2f))
        val textColor = parseColor(st.text)

        if (k.style == "arrow") {
            if (down) drawRoundRect(Color.Black.copy(alpha = 0.22f), full.topLeft, full.size, CornerRadius(st.radius * s))
            drawChevron(k.key, full, 5.5f * s, 2.4f * s, textColor)
            continue
        }

        if (!down) drawRoundRect(parseColor(st.edge), Offset(cap.left, cap.top + 2f * s), cap.size, rad)
        drawRoundRect(Brush.verticalGradient(listOf(parseColor(st.top), parseColor(st.bottom)), cap.top, cap.bottom), cap.topLeft, cap.size, rad)
        if (down) drawRoundRect(Color.Black.copy(alpha = 0.14f), cap.topLeft, cap.size, rad)
        else drawLine(Color.White.copy(alpha = if (st.light) 0.55f else 0.13f), Offset(cap.left + rad.x, cap.top + 0.6f * s), Offset(cap.right - rad.x, cap.top + 0.6f * s), 1.1f * s)

        drawIntoCanvas { canvas ->
            val c = canvas.nativeCanvas
            val legendSize = theme.legend.size * s
            var labelTop = cap.top
            if (k.legend != "none" && (k.second.isNotEmpty() || k.alpha.isNotEmpty())) {
                val onLight = st.light && !above
                val secondColor = parseColor(if (onLight) theme.legend.secondOnLight else theme.legend.second)
                val alphaColor = parseColor(if (onLight) theme.legend.alphaOnLight else theme.legend.alpha)
                labelPaint.textSize = legendSize
                val pad = (if (above) 4f else 6f) * s
                val left = full.left + pad
                val right = full.right - pad
                val base = if (above) capTop - 3.5f * s else cap.top + 4.5f * s + legendSize * 0.78f
                val secondW = labelPaint.measureText(k.second)
                val alphaW = labelPaint.measureText(k.alpha)
                val stacked = !above && secondW + alphaW + 3f * s > right - left
                labelPaint.textAlign = Paint.Align.LEFT
                labelPaint.color = secondColor.toArgbInt()
                c.drawText(k.second, left, base, labelPaint)
                labelPaint.color = alphaColor.toArgbInt()
                if (stacked) {
                    c.drawText(k.alpha, left, base + legendSize * 1.05f, labelPaint)
                    labelTop = base + legendSize * 1.05f
                } else {
                    labelPaint.textAlign = Paint.Align.RIGHT
                    c.drawText(k.alpha, right, base, labelPaint)
                    if (!above) labelTop = base
                }
            }
            if (k.label.isNotEmpty()) {
                labelPaint.textSize = (k.textSize ?: st.textSize) * s
                labelPaint.textAlign = Paint.Align.CENTER
                labelPaint.color = textColor.toArgbInt()
                val fm = labelPaint.fontMetrics
                val cy = (labelTop + cap.bottom) / 2f
                c.drawText(k.label, cap.center.x, cy - (fm.ascent + fm.descent) / 2f, labelPaint)
            }
        }
    }
}

private fun Color.toArgbInt(): Int = android.graphics.Color.argb((alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt())

private fun DrawScope.drawChevron(key: String, r: Rect, size: Float, stroke: Float, color: Color) {
    val c = r.center
    val path = Path()
    when (key) {
        "up" -> { path.moveTo(c.x - size, c.y + size / 2); path.lineTo(c.x, c.y - size / 2); path.lineTo(c.x + size, c.y + size / 2) }
        "down" -> { path.moveTo(c.x - size, c.y - size / 2); path.lineTo(c.x, c.y + size / 2); path.lineTo(c.x + size, c.y - size / 2) }
        "left" -> { path.moveTo(c.x + size / 2, c.y - size); path.lineTo(c.x - size / 2, c.y); path.lineTo(c.x + size / 2, c.y + size) }
        else -> { path.moveTo(c.x - size / 2, c.y - size); path.lineTo(c.x + size / 2, c.y); path.lineTo(c.x - size / 2, c.y + size) }
    }
    drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** The live screen. Redraws only when the emulator reports a changed frame. */
@Composable
private fun LcdLayer(theme: Theme, fit: Fit, source: LcdSource, style: LcdStyle, preview: GraphPreview?) {
    val frame by source.frame.collectAsState()
    val buf = remember { ByteArray(NativeCore.LCD_W * NativeCore.LCD_H) }
    val argb = remember { IntArray(NativeCore.LCD_W * NativeCore.LCD_H) }
    val bitmap = remember { Bitmap.createBitmap(NativeCore.LCD_W, NativeCore.LCD_H, Bitmap.Config.ARGB_8888) }
    val image = remember(bitmap) { bitmap.asImageBitmap() }

    Canvas(Modifier.fillMaxSize()) {
        @Suppress("UNUSED_EXPRESSION") frame      // read so a new frame invalidates this layer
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

        val area = lcdArea(theme, fit)
        val px = area.px
        val areaW = px * NativeCore.LCD_W
        val areaH = px * NativeCore.LCD_H
        val left = area.left
        val top = area.top

        source.copyLcd(buf)
        val rgb = pixelColor.toArgbInt() and 0x00FFFFFF
        val crisp = style == LcdStyle.CRISP
        for (i in buf.indices) {
            val d = buf[i].toInt() and 0xFF
            val a = if (crisp) (if (d >= 96) 255 else 0) else d
            argb[i] = (a shl 24) or rgb
        }
        bitmap.setPixels(argb, 0, NativeCore.LCD_W, 0, 0, NativeCore.LCD_W, NativeCore.LCD_H)

        val dstSize = IntSize(areaW.toInt(), areaH.toInt())
        if (preview != null) {
            // While a finger pans or zooms the graph, move the picture; the calculator redraws when it lifts.
            clipRect(left, top, left + areaW, top + areaH) {
                val sc = preview.scale.toFloat()
                drawImage(image, dstOffset = IntOffset((left + preview.dx.toFloat() * px).toInt(), (top + preview.dy.toFloat() * px).toInt()),
                    dstSize = IntSize((areaW * sc).toInt(), (areaH * sc).toInt()), filterQuality = FilterQuality.None)
            }
            return@Canvas
        }
        if (!crisp) {
            // soft shadow of each dot on the backing, as on a reflective panel
            drawImage(image, dstOffset = IntOffset((left + px * 0.28f).toInt(), (top + px * 0.34f).toInt()), dstSize = dstSize, alpha = 0.2f, filterQuality = FilterQuality.None)
        }
        drawImage(image, dstOffset = IntOffset(left.toInt(), top.toInt()), dstSize = dstSize, filterQuality = FilterQuality.None)
        if (!crisp && px >= 3f) {
            val gap = (px * 0.14f).coerceAtLeast(1f)
            val gridColor = glassColor.copy(alpha = 0.55f)
            val x0 = left.toInt().toFloat(); val y0 = top.toInt().toFloat()
            for (cx in 1 until NativeCore.LCD_W) { val x = x0 + cx * px; drawLine(gridColor, Offset(x, y0), Offset(x, y0 + areaH), gap) }
            for (cy in 1 until NativeCore.LCD_H) { val y = y0 + cy * px; drawLine(gridColor, Offset(x0, y), Offset(x0 + areaW, y), gap) }
        }
        // the recess: a soft shade along the top edge of the glass
        drawRoundRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.2f), Color.Transparent), glass.top, glass.top + 9f * s), glass.topLeft, Size(glass.width, 9f * s), glassRadius)
    }
}

/**
 * Invisible nodes over each key and the screen so TalkBack can find, name and press them.
 * They have no pointer handling, so touches still go to the faceplate underneath.
 */
@androidx.compose.runtime.Composable
private fun AccessibilityLayer(
    keys: List<Pair<CalcKey, com.au12.graphti.theme.ThemeKey>>,
    lcdRect: androidx.compose.ui.geometry.Rect,
    fit: Fit,
    press: (CalcKey) -> Unit,
    letGo: (CalcKey) -> Unit,
    openDesk: () -> Unit,
) {
    val density = LocalDensity.current
    fun Modifier.over(r: androidx.compose.ui.geometry.Rect) = with(density) {
        this@over.offset { IntOffset(r.left.toInt(), r.top.toInt()) }.size(r.width.toDp(), r.height.toDp())
    }
    androidx.compose.foundation.layout.Box(Modifier.over(lcdRect).semantics {
        contentDescription = "Calculator screen"
        onClick(label = "open the desk") { openDesk(); true }
    })
    for ((key, k) in keys) {
        val r = fit.rect(k.x, k.y, k.w, k.h)
        androidx.compose.foundation.layout.Box(Modifier.over(r).semantics {
            contentDescription = com.au12.graphti.theme.KeySpeech.describe(k)
            role = androidx.compose.ui.semantics.Role.Button
            onClick { press(key); letGo(key); true }
        })
    }
}
