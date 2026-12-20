package com.au12.graphti

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.core.content.FileProvider
import com.au12.graphti.ui.Faceplate
import com.au12.graphti.ui.MenuSheet
import com.au12.graphti.ui.Welcome
import com.au12.graphti.ui.parseColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {
    private val app get() = application as GraphtiApp

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { GraphtiScreen(app, ::shareDebugLog) }
    }

    override fun onResume() { super.onResume(); app.emulator.resume() }

    override fun onPause() {
        super.onPause()
        if (app.emulator.machine.value != null) app.emulator.saveState(app.store.autoState.path)
        app.emulator.pause()
    }

    private fun shareDebugLog() {
        val m = app.emulator.machine.value
        val text = buildString {
            appendLine("Graphti ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Calculator: ${m?.model ?: "none"}, OS ${m?.osVersion ?: "-"}, demo=${m?.demo ?: false}")
            appendLine("Theme: ${app.settings.themeId}, screen: ${app.settings.lcdStyle}, haptics: ${app.settings.haptics}")
            appendLine("----")
            append(app.log.dump())
        }
        val dir = File(cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "graphti-debug.txt").apply { writeText(text) }
        val uri = FileProvider.getUriForFile(this, "$packageName.files", file)
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(send, "Send debug log"))
    }
}

private val GraphtiColors = darkColorScheme(
    primary = Color(0xFFE6AD48), onPrimary = Color(0xFF1B1D21),
    secondary = Color(0xFF6CC3BB), onSecondary = Color(0xFF12201F),
    background = Color(0xFF2A2E35), onBackground = Color(0xFFEEF0F3),
    surface = Color(0xFF1C1F24), onSurface = Color(0xFFEEF0F3),
    surfaceVariant = Color(0xFF2A2E36), onSurfaceVariant = Color(0xFFC9CED6),
    surfaceContainerLow = Color(0xFF1C1F24), surfaceContainer = Color(0xFF22262C), surfaceContainerHigh = Color(0xFF2A2E36),
    outline = Color(0xFF6B7280),
)

@Composable
private fun GraphtiScreen(app: GraphtiApp, shareDebugLog: () -> Unit) {
    val machine by app.emulator.machine.collectAsState()
    val settings = app.settings
    val theme = remember(settings.themeId) { app.themes.byId(settings.themeId) }
    var menuOpen by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun importRom(uri: Uri) {
        scope.launch {
            val problem = withContext(Dispatchers.IO) { app.store.copyIn(uri) }
            if (problem != null) { snackbar.showSnackbar(problem); return@launch }
            app.emulator.open(app.store.importTemp.path, demo = false, powerOn = true) { rc ->
                if (rc == 0) {
                    app.store.importTemp.copyTo(app.store.rom, overwrite = true)
                    app.store.autoState.delete()
                    settings.setDemo(false)
                } else {
                    app.boot()
                    scope.launch { snackbar.showSnackbar("That file isn't a ROM Graphti can run. It needs a TI-83 Plus or TI-84 Plus family ROM.") }
                }
                app.store.importTemp.delete()
            }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) importRom(uri) }
    val pickRom = { picker.launch(arrayOf("*/*")) }

    MaterialTheme(colorScheme = GraphtiColors) {
        Box(
            Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(parseColor(theme.body.top), parseColor(theme.body.bottom))))
        ) {
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                if (machine == null) {
                    Welcome(onImport = pickRom, onDemo = { settings.setDemo(true); app.resetCalculator() })
                } else {
                    Faceplate(theme, app.emulator, settings.lcdStyle, settings.haptics, onPress = app.emulator::press, onRelease = app.emulator::release, onLcdDoubleTap = { menuOpen = true })
                }
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
            }
            if (menuOpen) {
                MenuSheet(
                    themes = app.themes.themes, settings = settings, machine = machine,
                    onDismiss = { menuOpen = false },
                    onImport = { menuOpen = false; pickRom() },
                    onReset = { menuOpen = false; app.resetCalculator() },
                    onDebugLogChange = { settings.setDebugLogOn(it); app.log.enabled = it },
                    onShareLog = shareDebugLog,
                )
            }
        }
    }
}
