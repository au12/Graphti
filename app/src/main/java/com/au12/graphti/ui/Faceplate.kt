package com.au12.graphti.ui

import android.graphics.Paint
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.au12.graphti.core.CalcKey
import com.au12.graphti.core.LcdSource
import com.au12.graphti.core.LcdStyle
import com.au12.graphti.theme.Theme
import com.au12.graphti.theme.ThemeKey
import java.util.Locale

/** How far apart the taps of a double-tap may land, and how far off the screen the second finger of a pinch may. */
private val DOUBLE_TAP_REACH = 56.dp
private val PINCH_REACH = 28.dp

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
    /** Let fingers pan and zoom the graph whenever [lcd] says one is showing. */
    graphGestures: Boolean = false,
    /** Where the faceplate sits when it doesn't fill the space: 0 = left/top, 0.5 = centred, 1 = right/bottom. */
    biasX: Float = 0.5f,
    biasY: Float = 0.5f,
    /** For the debug log: how the faceplate was laid out, and what was done to the graph. */
    onLaidOut: (String) -> Unit = {},
    onNote: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val view = LocalView.current
    val pressed = remember { mutableStateMapOf<String, Boolean>().apply { for (k in initiallyPressed) put(k, true) } }
    val press by rememberUpdatedState(onPress)
    val letGo by rememberUpdatedState(onRelease)
    val typeface = remember { runCatching { Typeface.createFromAsset(context.assets, "fonts/BarlowCondensed-SemiBold.ttf") }.getOrDefault(Typeface.DEFAULT_BOLD) }
    val hapticsOn by rememberUpdatedState(haptics)
    val doubleTap by rememberUpdatedState(onLcdDoubleTap)
    val say by rememberUpdatedState(onNote)
    val laidOut by rememberUpdatedState(onLaidOut)
    val frame = lcd.frame.collectAsState()
    val hold = remember(lcd) { mutableStateOf<GraphHold?>(null) }
    val touch = remember(lcd) { ScreenTouch({ lcd.frame.value }, lcd::showGraph, { hold.value = it }, { doubleTap() }, { say(it) }) }
    touch.graphs = graphGestures
    val onGraph by remember(lcd) { derivedStateOf { frame.value.graph != null } }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = with(LocalDensity.current) { maxWidth.toPx() }
        val h = with(LocalDensity.current) { maxHeight.toPx() }
        val fit = remember(theme, w, h, biasX, biasY) { fitTheme(theme, w, h, biasX, biasY) }
        val keys = remember(theme) { theme.keys.mapNotNull { k -> CalcKey.fromId(k.key)?.let { it to k } } }
        val lcdRect = remember(theme, fit) { fit.rect(theme.lcd.x, theme.lcd.y, theme.lcd.w, theme.lcd.h) }
        val at = remember(theme, fit) { LcdGeometry.of(theme, fit) }
        val density = LocalDensity.current.density
        LaunchedEffect(at) { laidOut("%s in %.0f x %.0f px, %.3f px to a dp, faceplate x %.3f, screen %s".format(Locale.US, theme.id, w, h, density, fit.scale, at)) }

        Canvas(
            Modifier.fillMaxSize().pointerInput(theme, fit) {
                val active = HashMap<PointerId, CalcKey>()
                val onScreen = ArrayList<Touch>()
                touch.slop = (viewConfiguration.touchSlop / at.dot).toDouble()
                touch.doubleTapMillis = viewConfiguration.doubleTapTimeoutMillis
                touch.doubleTapReach = (DOUBLE_TAP_REACH.toPx() / at.dot).toDouble()
                val pinchReach = lcdRect.inflate(PINCH_REACH.toPx())
                fun lift(id: PointerId) = active.remove(id)?.let { key ->
                    pressed.remove(key.id); letGo(key)
                    if (hapticsOn) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_RELEASE)
                }
                try {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            for (change in event.changes) {
                                val pos = change.position
                                fun onScreen(kind: Touch.Kind) { onScreen += Touch(change.id.value, at.dotX(pos.x), at.dotY(pos.y), kind) }
                                if (change.pressed && !change.previousPressed) {
                                    if (lcdRect.contains(pos) || (pinchReach.contains(pos) && touch.mayJoin(change.uptimeMillis))) onScreen(Touch.Kind.DOWN)
                                    else {
                                        val hit = keys.firstOrNull { (_, k) -> fit.rect(k.x, k.y, k.w, k.h).contains(pos) }
                                        if (hit != null) {
                                            active[change.id] = hit.first
                                            pressed[hit.second.key] = true
                                            press(hit.first)
                                            if (hapticsOn) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        }
                                    }
                                    change.consume()
                                } else if (!change.pressed && change.previousPressed) {
                                    // Compose reports a touch Android took away as a lift that is already used up.
                                    if (change.id.value in touch) onScreen(if (change.isConsumed) Touch.Kind.LOST else Touch.Kind.UP)
                                    lift(change.id)
                                    change.consume()
                                } else if (change.pressed && change.id.value in touch) {
                                    onScreen(Touch.Kind.MOVE)
                                    change.consume()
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
                            if (onScreen.isNotEmpty()) { touch.event(onScreen, event.changes[0].uptimeMillis); onScreen.clear() }
                        }
                    }
                } finally {
                    // The faceplate changed shape or went away with fingers on it.
                    touch.lost()
                    for (key in active.values) { pressed.remove(key.id); letGo(key) }
                }
            }
        ) {
            drawFaceplate(theme, fit, typeface, pressed)
        }

        LcdLayer(theme, fit, at, frame, hold, lcdStyle)
        AccessibilityLayer(keys, lcdRect, fit, press, letGo, doubleTap, ownEdges = graphGestures && onGraph)
    }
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

internal fun Color.toArgbInt(): Int = android.graphics.Color.argb((alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt())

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
    ownEdges: Boolean,
) {
    val density = LocalDensity.current
    fun Modifier.over(r: androidx.compose.ui.geometry.Rect) = with(density) {
        this@over.offset { IntOffset(r.left.toInt(), r.top.toInt()) }.size(r.width.toDp(), r.height.toDp())
    }
    // Drags on a graph often start at the edge of the phone, where Android would take them for a swipe back.
    val edges = if (ownEdges) Modifier.systemGestureExclusion() else Modifier
    androidx.compose.foundation.layout.Box(Modifier.over(lcdRect).then(edges).semantics {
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
