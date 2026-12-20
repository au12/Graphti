package com.au12.graphti

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.test.core.app.ApplicationProvider
import com.au12.graphti.core.LcdSource
import com.au12.graphti.core.LcdStyle
import com.au12.graphti.core.NativeCore
import com.au12.graphti.theme.ThemeJson
import com.au12.graphti.ui.Faceplate
import com.au12.graphti.ui.parseColor
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Test
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.au12.graphti.desk.Desk
import com.au12.graphti.desk.SavedCalc
import com.au12.graphti.desk.ScreenShot
import com.au12.graphti.desk.TapeEntry
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Draws each built-in faceplate with a made-up screen and saves the pictures the README uses.
 * Record with:  ./gradlew testDebugUnitTest -Pscreenshots
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h892dp-xhdpi", application = android.app.Application::class)
class ScreenshotTest {
    private val out = File(System.getProperty("graphti.screenshots") ?: "build/screenshots")

    /** A demo graph: axes, a parabola and a sine wave. No calculator software involved. */
    private class DemoScreen : LcdSource {
        override val frame = MutableStateFlow(1L)
        private val px = ByteArray(NativeCore.LCD_W * NativeCore.LCD_H)
        init {
            val ox = 40; val oy = 36; val k = 6.0
            fun set(x: Int, y: Int) { if (x in 0 until NativeCore.LCD_W && y in 0 until NativeCore.LCD_H) px[y * NativeCore.LCD_W + x] = 255.toByte() }
            for (x in 0 until NativeCore.LCD_W) set(x, oy)
            for (y in 0 until NativeCore.LCD_H) set(ox, y)
            for (x in (ox % 6) until NativeCore.LCD_W step 6) { set(x, oy - 1); set(x, oy + 1) }
            for (y in (oy % 6) until NativeCore.LCD_H step 6) { set(ox - 1, y); set(ox + 1, y) }
            for (f in listOf<(Double) -> Double>({ 0.18 * it * it - 3.5 }, { 2.0 * sin(it) })) {
                var prev: Int? = null
                for (x in 0 until NativeCore.LCD_W) {
                    val y = (oy - f((x - ox) / k) * k).roundToInt()
                    val p = prev
                    if (p == null || kotlin.math.abs(y - p) <= 1) set(x, y)
                    else { val step = if (y > p) 1 else -1; var yy = p + step; while (yy != y + step) { set(x, yy); yy += step } }
                    prev = y
                }
            }
        }
        override fun copyLcd(out: ByteArray) { System.arraycopy(px, 0, out, 0, px.size) }
    }

    @Test fun faceplates() {
        val assets = ApplicationProvider.getApplicationContext<android.app.Application>().assets
        for (id in listOf("classic-five", "menu-row", "big-pad")) {
            val theme = ThemeJson.decode(assets.open("themes/$id.json").bufferedReader().use { it.readText() })
            captureRoboImage(File(out, "mobile-$id.png").path) {
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(parseColor(theme.body.top), parseColor(theme.body.bottom))))) {
                    Faceplate(theme, DemoScreen(), LcdStyle.REFLECTIVE, haptics = false, onPress = {}, onRelease = {}, onLcdDoubleTap = {},
                        initiallyPressed = if (id == "classic-five") setOf("sin") else emptySet())
                }
            }
        }
    }

    /** A made-up 5 x 7 font for test printouts, so no calculator software appears in pictures. */
    private val glyphs = mapOf(
        '0' to ".###.#...##..###.#.###..##...#.###.", '1' to "..#...##....#....#....#....#...###.",
        '2' to ".###.#...#....#...#...#...#...#####", '3' to "#####...#...#.....#.....##...#.###.",
        '4' to "...#...##..#.#.#..#.#####...#....#.", '5' to "######....####.....#....##...#.###.",
        '6' to "..##..#...#....####.#...##...#.###.", '7' to "#####....#...#...#...#....#....#...",
        '8' to ".###.#...##...#.###.#...##...#.###.", '9' to ".###.#...##...#.####....#...#..##..",
        '+' to ".......#....#..#####..#....#.......", '-' to "...............#####...............",
        '*' to ".......#..#.#.#.###.#.#.#..#.......", '/' to "......#...#...#...#...#............",
        '.' to "..........................##...##..", '(' to "...#...#...#....#....#.....#.....#.",
        ')' to ".#.....#.....#....#....#...#...#...", '^' to "..#...#.#.#...#....................",
        ' ' to ".".repeat(35),
    )
    private fun text(px: ByteArray, t: String, x0: Int, row: Int) {
        var x = x0
        for (c in t) { val g = glyphs[c] ?: glyphs[' ']!!; for (i in 0 until 35) if (g[i] == '#') px[(row * 8 + i / 5) * ScreenShot.W + x + i % 5] = 1; x += 6 }
    }
    private fun printout(lines: List<Pair<String, String>>): ScreenShot {
        val px = ByteArray(ScreenShot.W * ScreenShot.H)
        lines.forEachIndexed { i, (q, a) -> text(px, q, 0, i * 2); text(px, a, ScreenShot.W - 6 * a.length, i * 2 + 1) }
        return ScreenShot.fromPixels(px)
    }

    private fun classic() = ThemeJson.decode(ApplicationProvider.getApplicationContext<android.app.Application>().assets
        .open("themes/classic-five.json").bufferedReader().use { it.readText() })

    private fun layoutShot(name: String, oneHanded: com.au12.graphti.theme.OneHanded = com.au12.graphti.theme.OneHanded.OFF) {
        val theme = classic()
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("America/New_York"))
        val now = 1_766_249_160_000L
        val tape = listOf("3^4" to "81", "48/.75" to "64", "15*1.0825" to "16.2375")
            .mapIndexed { i, l -> TapeEntry(now - (3 - i) * 60_000L, printout(listOf(l))) }
        val notes = listOf(SavedCalc("a", "Stats HW", now - 3_600_000L, 0, null, File("a")))
        captureRoboImage(File(out, "$name.png").path) {
            com.au12.graphti.ui.CalculatorLayout(theme, oneHanded, deskOpen = false, onCloseDesk = {},
                desk = { Desk(tape, notes, rewindCount = 3, typing = false, onTapeEntry = {}, onClearTape = {}, onNote = {}, onAddNote = {}, onType = {}, onRewind = {}, onSettings = {}) },
                faceplate = { slot ->
                    Faceplate(slot.theme, DemoScreen(), LcdStyle.REFLECTIVE, haptics = false, onPress = {}, onRelease = {}, onLcdDoubleTap = {},
                        modifier = slot.modifier, biasX = slot.biasX, biasY = slot.biasY)
                })
        }
    }

    @Test @Config(qualifiers = "w892dp-h412dp-xhdpi") fun landscape() = layoutShot("mobile-landscape")
    @Test @Config(qualifiers = "w1280dp-h800dp-mdpi") fun tablet() = layoutShot("tablet-docked")
    @Test fun oneHanded() = layoutShot("mobile-one-handed", com.au12.graphti.theme.OneHanded.RIGHT)

    @Test fun tips() {
        val theme = classic()
        captureRoboImage(File(out, "mobile-tips.png").path) {
            androidx.compose.material3.MaterialTheme(colorScheme = GraphtiColors) {
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(parseColor(theme.body.top), parseColor(theme.body.bottom))))) {
                    Faceplate(theme, DemoScreen(), LcdStyle.REFLECTIVE, haptics = false, onPress = {}, onRelease = {}, onLcdDoubleTap = {})
                    com.au12.graphti.ui.TipsCard(Modifier.align(androidx.compose.ui.Alignment.BottomCenter), onDone = {})
                }
            }
        }
    }

    @Test fun editor() {
        val assets = ApplicationProvider.getApplicationContext<android.app.Application>().assets
        val theme = ThemeJson.decode(assets.open("themes/classic-five.json").bufferedReader().use { it.readText() })
            .let { it.copy(id = "classic-five-copy", name = "Classic five (copy)") }
        val sin = theme.keys.indexOfFirst { it.key == "sin" }
        captureRoboImage(File(out, "mobile-editor.png").path) {
            androidx.compose.material3.MaterialTheme(colorScheme = GraphtiColors) {
                com.au12.graphti.ui.ThemeEditor(theme, onSave = { emptyList() }, onClose = {}, startSelected = com.au12.graphti.theme.EditTarget.Key(sin))
            }
        }
    }

    @Test fun desk() {
        val assets = ApplicationProvider.getApplicationContext<android.app.Application>().assets
        val theme = ThemeJson.decode(assets.open("themes/classic-five.json").bufferedReader().use { it.readText() })
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("America/New_York"))
        val now = 1_766_249_160_000L      // a fixed time, so the picture only changes when the design does
        val tape = listOf("3^4" to "81", "48/.75" to "64", "15*1.0825" to "16.2375", "(4+9)*12/5" to "31.2", "7^2+24^2" to "625")
            .mapIndexed { i, l -> TapeEntry(now - (5 - i) * 60_000L, printout(listOf(l))) }
        val notes = listOf(
            SavedCalc("a", "Stats HW", now - 3_600_000L, 0, null, File("a")),
            SavedCalc("b", "Physics lab", now - 7_200_000L, 1, null, File("b")),
        )
        captureRoboImage(File(out, "mobile-desk.png").path) {
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().background(com.au12.graphti.desk.DeskBackground)) {
                val travel = constraints.maxHeight * 0.62f
                Box(Modifier.fillMaxWidth().fillMaxHeight(0.62f)) {
                    Desk(tape, notes, rewindCount = 7, typing = false, onTapeEntry = {}, onClearTape = {}, onNote = {}, onAddNote = {}, onType = {}, onRewind = {}, onSettings = {})
                }
                Box(Modifier.fillMaxSize().graphicsLayer { translationY = travel }.background(Brush.verticalGradient(listOf(parseColor(theme.body.top), parseColor(theme.body.bottom))))) {
                    Faceplate(theme, DemoScreen(), LcdStyle.REFLECTIVE, haptics = false, onPress = {}, onRelease = {}, onLcdDoubleTap = {})
                }
            }
        }
    }
}
