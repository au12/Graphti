package com.au12.graphti.ui

import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.au12.graphti.theme.EditTarget
import com.au12.graphti.theme.Theme
import com.au12.graphti.theme.ThemeEdits
import com.au12.graphti.theme.UndoStack

private val SELECT = Color(0xFF4FC3F7)
private val WARN = Color(0xFFFF5A4E)
private val HEX = Regex("^#([0-9a-fA-F]{6}|[0-9a-fA-F]{8})$")

/**
 * Full-screen faceplate editor. Tap a key or the screen to select it, drag to move it,
 * drag the round handle to resize. [onSave] returns the validator's problems (empty when saved).
 */
@Composable
fun ThemeEditor(
    initial: Theme,
    onSave: (Theme) -> List<String>,
    onClose: () -> Unit,
    startSelected: EditTarget? = null,
) {
    var theme by remember { mutableStateOf(initial) }
    var selected by remember { mutableStateOf(startSelected) }
    var snap by remember { mutableStateOf(true) }
    val undo = remember { UndoStack() }
    var undoTick by remember { mutableStateOf(0) }           // recomposes the Undo button
    var problems by remember { mutableStateOf<List<String>?>(null) }
    var confirmDiscard by remember { mutableStateOf(false) }

    fun change(next: Theme, tag: String? = null) {
        if (next == theme) return
        undo.push(theme, tag); undoTick++; theme = next
    }
    fun close() { if (theme != initial) confirmDiscard = true else onClose() }
    BackHandler { close() }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = ::close) { Text("Cancel") }
                Text(theme.name, Modifier.weight(1f).padding(horizontal = 4.dp), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                TextButton(onClick = { undo.undo()?.let { theme = it; undoTick++ } }, enabled = undoTick >= 0 && undo.canUndo) { Text("Undo") }
                TextButton(onClick = {
                    val p = onSave(theme)
                    if (p.isNotEmpty()) problems = p
                }) { Text("Save") }
            }
            Box(Modifier.weight(1f).fillMaxWidth().background(Color(0xFF15171B))) {
                EditorCanvas(theme, selected, snap,
                    onSelect = { undo.breakCoalescing(); selected = it },
                    onBegin = { undo.push(theme); undoTick++ },
                    onChange = { theme = it })
            }
            HorizontalDivider()
            Column(Modifier.fillMaxWidth().height(300.dp).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(hint(theme, selected), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FilterChip(selected = snap, onClick = { snap = !snap }, label = { Text("Snap") })
                }
                val overlaps = ThemeEdits.overlapping(theme)
                if (overlaps.isNotEmpty()) Text("${overlaps.size} keys overlap (outlined in red). Overlapping keys are hard to press.",
                    style = MaterialTheme.typography.bodySmall, color = WARN)
                when (val s = selected) {
                    is EditTarget.Key -> KeyPanel(theme, s.index, ::change)
                    EditTarget.Screen -> ScreenPanel(theme, ::change)
                    null -> FacePanel(theme, ::change)
                }
            }
        }
    }

    problems?.let { p ->
        AlertDialog(
            onDismissRequest = { problems = null },
            title = { Text("This faceplate can't be saved yet") },
            text = { Text(p.take(12).joinToString("\n") { "• $it" } + if (p.size > 12) "\n…and ${p.size - 12} more" else "") },
            confirmButton = { TextButton(onClick = { problems = null }) { Text("OK") } },
        )
    }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Discard your changes?") },
            confirmButton = { TextButton(onClick = { confirmDiscard = false; onClose() }) { Text("Discard") } },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Keep editing") } },
        )
    }
}

private fun hint(t: Theme, s: EditTarget?): String = when (s) {
    null -> "Tap a key or the screen to change it. Drag to move, drag the round handle to resize."
    else -> ThemeEdits.boxOf(t, s).let { b -> "${if (s is EditTarget.Key) t.keys[s.index].key else "screen"}: ${b.x.fmt()}, ${b.y.fmt()}  ·  ${b.w.fmt()} × ${b.h.fmt()}" }
}

private fun Float.fmt() = if (this == Math.round(this).toFloat()) Math.round(this).toString() else "%.1f".format(this)

@Composable
private fun EditorCanvas(theme: Theme, selected: EditTarget?, snap: Boolean, onSelect: (EditTarget?) -> Unit, onBegin: () -> Unit, onChange: (Theme) -> Unit) {
    val context = LocalContext.current
    val typeface = remember { runCatching { Typeface.createFromAsset(context.assets, "fonts/BarlowCondensed-SemiBold.ttf") }.getOrDefault(Typeface.DEFAULT_BOLD) }
    val themeNow by rememberUpdatedState(theme)
    val selectedNow by rememberUpdatedState(selected)
    val snapNow by rememberUpdatedState(snap)
    val handleR = with(LocalDensity.current) { 9.dp.toPx() }
    val grab = with(LocalDensity.current) { 26.dp.toPx() }

    BoxWithConstraints(Modifier.fillMaxSize().padding(10.dp)) {
        val w = with(LocalDensity.current) { maxWidth.toPx() }
        val h = with(LocalDensity.current) { maxHeight.toPx() }
        val fit = remember(theme.width, theme.height, w, h) { fitTheme(theme, w, h) }
        val overlaps = remember(theme) { ThemeEdits.overlapping(theme) }

        Canvas(Modifier.fillMaxSize().pointerInput(fit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val t0 = themeNow
                val sel = selectedNow
                fun units(o: Offset) = Offset((o.x - fit.dx) / fit.scale, (o.y - fit.dy) / fit.scale)
                val handle = sel?.let { val b = ThemeEdits.boxOf(t0, it); Offset(fit.dx + (b.x + b.w) * fit.scale, fit.dy + (b.y + b.h) * fit.scale) }
                val resizing = handle != null && (down.position - handle).getDistance() < grab
                val u = units(down.position)
                val target = if (resizing) sel else ThemeEdits.hit(t0, u.x, u.y)
                if (target != sel) onSelect(target)
                val start = target?.let { ThemeEdits.boxOf(t0, it) }
                var moved = false
                while (true) {
                    val event = awaitPointerEvent()
                    val c = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!c.pressed) break
                    val d = c.position - down.position
                    if (!moved && d.getDistance() > viewConfiguration.touchSlop) { moved = true; if (target != null) onBegin() }
                    if (moved && target != null && start != null) {
                        val grid = if (snapNow) 2f else 0f
                        val dx = d.x / fit.scale; val dy = d.y / fit.scale
                        onChange(if (resizing) ThemeEdits.resize(t0, target, start, dx, dy, grid) else ThemeEdits.move(t0, target, start, dx, dy, grid))
                        c.consume()
                    }
                }
            }
        }) {
            val face = fit.rect(0f, 0f, theme.width, theme.height)
            drawRect(Brush.verticalGradient(listOf(parseColor(theme.body.top), parseColor(theme.body.bottom)), face.top, face.bottom), face.topLeft, face.size)
            drawFaceplate(theme, fit, typeface, emptyMap())
            val l = theme.lcd
            val outer = fit.rect(l.x, l.y, l.w, l.h)
            drawRoundRect(parseColor(l.bezel), outer.topLeft, outer.size, CornerRadius(l.bezelRadius * fit.scale))
            val glass = fit.rect(l.x + l.inset, l.y + l.inset, l.w - 2 * l.inset, l.h - 2 * l.inset)
            drawRect(parseColor(l.glass), glass.topLeft, glass.size)
            // a hint of dots so the screen's colours can be judged
            val dot = parseColor(l.pixel)
            val step = glass.width / 24f
            var x = glass.left + step * 2
            while (x < glass.right - step * 2) { drawRect(dot, Offset(x, glass.center.y), androidx.compose.ui.geometry.Size(step * 0.8f, step * 0.8f)); x += step * 1.5f }

            val stroke = 2.dp.toPx()
            for (i in overlaps) theme.keys.getOrNull(i)?.let { k -> val r = fit.rect(k.x, k.y, k.w, k.h); drawRect(WARN, r.topLeft, r.size, style = Stroke(stroke)) }
            selected?.let { s ->
                val b = ThemeEdits.boxOf(theme, s)
                val r = fit.rect(b.x, b.y, b.w, b.h)
                drawRect(SELECT, r.topLeft, r.size, style = Stroke(stroke))
                drawCircle(Color.White, handleR + stroke, r.bottomRight)
                drawCircle(SELECT, handleR, r.bottomRight)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeyPanel(theme: Theme, index: Int, change: (Theme, String?) -> Unit) {
    val k = theme.keys[index]
    fun edit(field: String, f: (com.au12.graphti.theme.ThemeKey) -> com.au12.graphti.theme.ThemeKey) = change(ThemeEdits.updateKey(theme, index, f), "$field:$index")
    Text("The key still does what it does on the calculator. These change only what's printed on it.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Field("Label", k.label, Modifier.weight(1f)) { v -> edit("label") { it.copy(label = v) } }
        Field("2nd", k.second, Modifier.weight(1f)) { v -> edit("second") { it.copy(second = v) } }
        Field("Alpha", k.alpha, Modifier.weight(1f)) { v -> edit("alpha") { it.copy(alpha = v) } }
    }
    Label("Legends")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((v, name) in listOf("above" to "Above the key", "inside" to "On the key", "none" to "Hidden"))
            FilterChip(selected = k.legend == v, onClick = { change(ThemeEdits.setLegend(theme, index, v), null) }, label = { Text(name) })
    }
    Label("Style")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (s in theme.styles.keys) FilterChip(selected = k.style == s, onClick = { edit("style-$s") { it.copy(style = s) } }, label = { Text(s) })
    }
    val st = theme.styles[k.style] ?: return
    Label("Colours of the \"${k.style}\" style (every key in this style changes)")
    for ((part, name, value) in listOf(Triple("top", "Top", st.top), Triple("bottom", "Bottom", st.bottom), Triple("text", "Label", st.text), Triple("edge", "Edge", st.edge)))
        ColorRow(name, value) { change(ThemeEdits.setStyleColor(theme, k.style, part, it), "color:${k.style}:$part") }
}

@Composable
private fun ScreenPanel(theme: Theme, change: (Theme, String?) -> Unit) {
    val l = theme.lcd
    Label("Screen colours")
    ColorRow("Bezel", l.bezel) { change(theme.copy(lcd = l.copy(bezel = it)), "lcd-bezel") }
    ColorRow("Glass", l.glass) { change(theme.copy(lcd = l.copy(glass = it)), "lcd-glass") }
    ColorRow("Dots", l.pixel) { change(theme.copy(lcd = l.copy(pixel = it)), "lcd-pixel") }
}

@Composable
private fun FacePanel(theme: Theme, change: (Theme, String?) -> Unit) {
    Field("Name", theme.name, Modifier.fillMaxWidth().padding(top = 4.dp), KeyboardCapitalization.Sentences) { v -> change(theme.copy(name = v.take(60)), "name") }
    Label("Faceplate colours")
    ColorRow("Body top", theme.body.top) { change(theme.copy(body = theme.body.copy(top = it)), "body-top") }
    ColorRow("Body bottom", theme.body.bottom) { change(theme.copy(body = theme.body.copy(bottom = it)), "body-bottom") }
    ColorRow("2nd legends", theme.legend.second) { change(theme.copy(legend = theme.legend.copy(second = it)), "legend-second") }
    ColorRow("Alpha legends", theme.legend.alpha) { change(theme.copy(legend = theme.legend.copy(alpha = it)), "legend-alpha") }
    ColorRow("2nd legends on light keys", theme.legend.secondOnLight) { change(theme.copy(legend = theme.legend.copy(secondOnLight = it)), "legend-second-light") }
    ColorRow("Alpha legends on light keys", theme.legend.alphaOnLight) { change(theme.copy(legend = theme.legend.copy(alphaOnLight = it)), "legend-alpha-light") }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
}

@Composable
private fun Field(label: String, value: String, modifier: Modifier, caps: KeyboardCapitalization = KeyboardCapitalization.None, onChange: (String) -> Unit) {
    OutlinedTextField(value, { onChange(it.take(24)) }, modifier, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = caps, autoCorrectEnabled = false))
}

private val PALETTE = listOf(
    "#1B1D21", "#2D3138", "#474D58", "#77746B", "#CDCABE", "#E6E3D8", "#F6F3EA", "#FFFFFF",
    "#40516F", "#2F6FB5", "#7FD0C8", "#0A4A45", "#3C7A4A", "#B7C2A8", "#1F251B", "#9C3D2A",
    "#C8472E", "#E6AD48", "#E9B55A", "#6B4400", "#D9962F", "#8E5BB5", "#D65C8A", "#121417",
)

/** A colour setting: a swatch that opens a palette, and the hex value. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorRow(label: String, value: String, onChange: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().height(48.dp).clickable { open = true }, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(30.dp).background(parseColor(value), RoundedCornerShape(6.dp)).border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(6.dp)))
        Spacer(Modifier.width(12.dp))
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(value.uppercase(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (open) {
        var text by remember { mutableStateOf(value) }
        val ok = HEX.matches(text)
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(label) },
            text = {
                Column {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (c in PALETTE) Box(Modifier.size(32.dp).background(parseColor(c), RoundedCornerShape(6.dp))
                            .border(if (c.equals(text, true)) 3.dp else 1.dp, if (c.equals(text, true)) SELECT else Color(0x55FFFFFF), RoundedCornerShape(6.dp))
                            .clickable { text = c })
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).background(if (ok) parseColor(text) else Color.Transparent, RoundedCornerShape(6.dp)).border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(6.dp)))
                        Spacer(Modifier.width(12.dp))
                        OutlinedTextField(text, { text = it.trim().take(9) }, Modifier.weight(1f), label = { Text("#RRGGBB") }, singleLine = true, isError = !ok,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false; onChange(text.uppercase()) }, enabled = ok) { Text("Use") } },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } },
        )
    }
}
