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
}
