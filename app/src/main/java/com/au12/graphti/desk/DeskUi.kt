package com.au12.graphti.desk

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val DeskBackground = Color(0xFF191B1F)
val Paper = Color(0xFFF6F3EA)
val Ink = Color(0xFF2A2F6B)
val Stamp = Color(0xFFA83226)
val NoteColors = listOf(Color(0xFFFFE27A), Color(0xFFBFE3F2), Color(0xFFF5C2C7), Color(0xFFC8E6B0))

@Composable
fun rememberDeskFonts(): Pair<FontFamily, FontFamily> {
    val assets = LocalContext.current.assets
    return remember {
        val hand = runCatching {
            FontFamily(Font("fonts/Caveat.ttf", assets, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))))
        }.getOrDefault(FontFamily.Cursive)
        val label = runCatching { FontFamily(Font("fonts/BarlowCondensed-SemiBold.ttf", assets, FontWeight.SemiBold)) }.getOrDefault(FontFamily.SansSerif)
        hand to label
    }
}

/** A screen picture drawn as dots, the way the tape printer prints it. */
@Composable
fun ShotImage(shot: ScreenShot, rows: IntRange, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.aspectRatio(ScreenShot.W.toFloat() / (rows.last - rows.first + 1))) {
        val px = size.width / ScreenShot.W
        val dot = Size(px * 0.86f, px * 0.86f)
        for (y in rows) for (x in 0 until ScreenShot.W) if (shot.pixel(x, y)) drawRect(color, Offset(x * px, (y - rows.first) * px), dot)
    }
}

/**
 * The desk under the calculator: paper tape on the left; sticky notes, the type card, rewind and
 * settings on the right.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Desk(
    tape: List<TapeEntry>,
    notes: List<SavedCalc>,
    rewindCount: Int,
    typing: Boolean,
    onTapeEntry: (TapeEntry) -> Unit,
    onClearTape: () -> Unit,
    onNote: (SavedCalc) -> Unit,
    onAddNote: () -> Unit,
    onType: () -> Unit,
    onRewind: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    onGuide: () -> Unit = {},
    onFiles: () -> Unit = {},
) {
    val (hand, label) = rememberDeskFonts()
    val time = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    Row(modifier.fillMaxSize().background(DeskBackground).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        // The paper tape: newest print at the bottom, where the printer is.
        Column(Modifier.weight(0.6f).fillMaxHeight().background(Paper).padding(horizontal = 12.dp)) {
            val list = rememberLazyListState()
            LaunchedEffect(tape.size) { if (tape.isNotEmpty()) list.scrollToItem(tape.size - 1) }
            if (tape.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("Every time you press enter, the screen prints here.", style = TextStyle(fontFamily = label, fontSize = 15.sp, color = Ink.copy(alpha = 0.7f)))
                }
            } else {
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list) {
                    item { Spacer(Modifier.height(16.dp)) }
                    items(tape, key = { it.time }) { e ->
                        val band = e.shot.printBand() ?: return@items
                        Column(
                            Modifier.fillMaxWidth().combinedClickable(onClick = { onTapeEntry(e) }).padding(vertical = 6.dp)
                                .semantics { contentDescription = "Printout from ${time.format(Date(e.time))}" },
                        ) {
                            ShotImage(e.shot, band, Ink, Modifier.fillMaxWidth())
                            Text(time.format(Date(e.time)), style = TextStyle(fontFamily = label, fontSize = 11.sp, color = Ink.copy(alpha = 0.55f)), modifier = Modifier.align(Alignment.End))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.End) {
                    StampButton("TEAR OFF", label, onClearTape)
                }
            }
        }

        Column(
            Modifier.weight(0.4f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            for ((i, n) in notes.withIndex()) {
                StickyNote(n.name.ifEmpty { "Untitled" }, "SAVED ${time.format(Date(n.time))}", NoteColors[n.color.mod(NoteColors.size)], if (i % 2 == 0) 3f else -3f, hand, label) { onNote(n) }
            }
            Box(
                Modifier.fillMaxWidth().height(52.dp).rotate(-2f).combinedClickable(onClick = onAddNote)
                    .semantics { contentDescription = "Save the calculator as a sticky note" },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    drawRoundRect(Color(0xFF8B919C), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))), cornerRadius = CornerRadius(4.dp.toPx()))
                }
                Text("+ note", style = TextStyle(fontFamily = hand, fontSize = 26.sp, color = Color(0xFFC9CED6)))
            }
            IndexCard(hand, label, typing, onType)
            Guidebook(label, onGuide)
            Folder(label, onFiles)
            DeskButton(if (rewindCount == 0) "REWIND" else "REWIND · $rewindCount", label, onRewind)
            DeskButton("SETTINGS", label, onSettings)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StickyNote(title: String, subtitle: String, color: Color, tilt: Float, hand: FontFamily, label: FontFamily, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).rotate(tilt).background(color).combinedClickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics { contentDescription = "Sticky note $title" },
    ) {
        Text(title, style = TextStyle(fontFamily = hand, fontSize = 24.sp, color = Color(0xFF22252B), lineHeight = 24.sp), maxLines = 3)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, style = TextStyle(fontFamily = label, fontSize = 11.sp, letterSpacing = 0.8.sp, color = Color(0xFF4D4A2C)))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IndexCard(hand: FontFamily, label: FontFamily, typing: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(84.dp).rotate(1.5f).background(Color(0xFFFBFAF5)).combinedClickable(onClick = onClick)
            .semantics { contentDescription = "Type or paste an expression" },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawLine(Color(0xFFE07A7A), Offset(0f, 30.dp.toPx()), Offset(size.width, 30.dp.toPx()), 1.dp.toPx())
            var y = 54.dp.toPx()
            while (y < size.height) { drawLine(Color(0xFF9EC3E6), Offset(0f, y), Offset(size.width, y), 1.dp.toPx()); y += 20.dp.toPx() }
        }
        Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Text(if (typing) "TYPING…" else "TYPE IT", style = TextStyle(fontFamily = label, fontSize = 14.sp, letterSpacing = 1.2.sp, color = Stamp))
            Spacer(Modifier.height(6.dp))
            Text("sin(30)+√(2)", style = TextStyle(fontFamily = hand, fontSize = 22.sp, color = Ink))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Guidebook(label: FontFamily, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(60.dp).rotate(-1.5f).background(Color(0xFF9C3D2A), RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp))
            .combinedClickable(onClick = onClick).semantics { contentDescription = "Guidebook: every command with its syntax" },
    ) {
        Box(Modifier.width(12.dp).fillMaxHeight().background(Color(0x38000000)))
        Column(Modifier.padding(start = 22.dp, top = 8.dp, end = 10.dp)) {
            Text("GUIDEBOOK", style = TextStyle(fontFamily = label, fontSize = 18.sp, letterSpacing = 1.6.sp, color = Color(0xFFFFF5EE)))
            Text("every command", style = TextStyle(fontFamily = label, fontSize = 13.sp, color = Color(0xFFFFE1D6)))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Folder(label: FontFamily, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().rotate(1f).combinedClickable(onClick = onClick).semantics { contentDescription = "Files: send programs and lists, or share them" }) {
        Box(Modifier.width(64.dp).height(12.dp).background(Color(0xFFD9B77A), RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)))
        Box(Modifier.fillMaxWidth().height(48.dp).background(Color(0xFFE6C88E), RoundedCornerShape(topEnd = 6.dp, bottomStart = 4.dp, bottomEnd = 4.dp)).padding(12.dp)) {
            Text("FILES", style = TextStyle(fontFamily = label, fontSize = 18.sp, letterSpacing = 1.6.sp, color = Color(0xFF4A3A1C)))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DeskButton(text: String, font: FontFamily, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(48.dp).border(1.dp, Color(0xFF535A66), RoundedCornerShape(10.dp)).combinedClickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = TextStyle(fontFamily = font, fontSize = 15.sp, letterSpacing = 1.2.sp, color = Color(0xFFD0D4DB))) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StampButton(text: String, font: FontFamily, onClick: () -> Unit) {
    Box(
        Modifier.height(44.dp).border(2.dp, Stamp, RoundedCornerShape(4.dp)).combinedClickable(onClick = onClick).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = TextStyle(fontFamily = font, fontSize = 14.sp, letterSpacing = 1.4.sp, color = Stamp)) }
}
