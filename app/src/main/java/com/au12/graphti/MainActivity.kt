package com.au12.graphti

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.au12.graphti.core.CalcKey
import com.au12.graphti.core.KeyScript
import com.au12.graphti.desk.AddNoteDialog
import com.au12.graphti.desk.Confirm
import com.au12.graphti.desk.Desk
import com.au12.graphti.desk.NoteDialog
import com.au12.graphti.desk.RewindSheet
import com.au12.graphti.desk.SavedCalc
import com.au12.graphti.desk.ScreenShot
import com.au12.graphti.desk.TapeEntry
import com.au12.graphti.desk.TapeEntryDialog
import com.au12.graphti.desk.TypeDialog
import com.au12.graphti.ui.Faceplate
import com.au12.graphti.ui.MenuSheet
import com.au12.graphti.ui.Welcome
import com.au12.graphti.ui.parseColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.au12.graphti.core.NativeCore
import androidx.compose.material3.Text

class MainActivity : ComponentActivity() {
    private val app get() = application as GraphtiApp
    /** Hardware keys go to the calculator only while it is showing and nothing else has the keyboard. */
    @Volatile var keyboardToCalculator = true
    /** A file another app opened or shared with Graphti, waiting to be handled by the screen. */
    val incoming = kotlinx.coroutines.flow.MutableStateFlow<Uri?>(null)

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); takeIncoming(intent) }

    private fun takeIncoming(intent: Intent?) {
        val uri = when (intent?.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_STREAM)
            else -> null
        }
        if (uri != null) incoming.value = uri
    }

    /** The name a picked or shared file goes by, for its extension. */
    fun displayName(uri: Uri): String = runCatching {
        contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment ?: "file"

    /** Copy a picked or shared file into the cache, up to [limit] bytes. Null if it couldn't be read or is too big. */
    fun copyToCache(uri: Uri, name: String, limit: Long = 4L * 1024 * 1024): File? = runCatching {
        val dir = File(cacheDir, "incoming").apply { mkdirs() }
        val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(64)
        val out = File(dir, safe)
        contentResolver.openInputStream(uri)!!.use { input ->
            out.outputStream().use { o ->
                val buf = ByteArray(64 * 1024); var total = 0L
                while (true) { val n = input.read(buf); if (n < 0) break; total += n; if (total > limit) return@runCatching null; o.write(buf, 0, n) }
            }
        }
        out
    }.getOrNull()

    fun shareFile(file: File, type: String, title: String) =
        share(FileProvider.getUriForFile(this, "$packageName.files", file), type, title)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        takeIncoming(intent)
        setContent { GraphtiScreen(app, this) }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) { delay(REWIND_EVERY_MS); app.takeRewindPoint() }
            }
        }
    }

    override fun onResume() { super.onResume(); app.emulator.resume() }

    override fun onPause() {
        super.onPause()
        if (app.emulator.machine.value != null) app.emulator.saveState(app.store.autoState.path)
        app.emulator.pause()
    }

    @android.annotation.SuppressLint("RestrictedApi")       // lint mistakes the activity's own method for a library's
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (!keyboardToCalculator || app.emulator.machine.value == null) return super.dispatchKeyEvent(event)
        val held = when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> CalcKey.UP
            KeyEvent.KEYCODE_DPAD_DOWN -> CalcKey.DOWN
            KeyEvent.KEYCODE_DPAD_LEFT -> CalcKey.LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> CalcKey.RIGHT
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> CalcKey.ENTER
            KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_FORWARD_DEL -> CalcKey.DEL
            KeyEvent.KEYCODE_ESCAPE -> CalcKey.CLEAR
            else -> null
        }
        if (held != null) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) app.emulator.press(held)
            else if (event.action == KeyEvent.ACTION_UP) app.emulator.release(held)
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            val ch = event.unicodeChar.takeIf { it != 0 }?.toChar()
            if (ch != null) {
                val keys = KeyScript.parse(ch.toString())
                if (keys.keys.isNotEmpty() && keys.unsupported.isEmpty()) { app.emulator.type(keys.keys); return true }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    /** How the faceplate last fitted itself to the screen, for the debug log. */
    var laidOut = "not laid out yet"

    fun shareDebugLog() {
        // What the screen shows right now, read on the emulator thread: a blank screen shows up here.
        app.emulator.post {
            val screen = if (!NativeCore.isOpen()) "no calculator" else {
                val px = ByteArray(96 * 64)
                val on = NativeCore.lcdMono(px)
                "${if (on) "on" else "off"}, ${px.count { it.toInt() != 0 }} dots lit, contrast ${NativeCore.lcdContrast()}, CPU ${if (NativeCore.isIdle()) "idle" else "busy"}"
            }
            runOnUiThread { shareDebugLog(screen) }
        }
    }

    private fun shareDebugLog(screen: String) {
        val m = app.emulator.machine.value
        val text = buildString {
            appendLine("Graphti ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Calculator: ${m?.model ?: "none"}, OS ${m?.osVersion ?: "-"}, demo=${m?.demo ?: false}")
            val d = window.decorView; val c = resources.configuration
            appendLine("Window: ${d.width} x ${d.height} px, ${c.screenWidthDp} x ${c.screenHeightDp} dp at ${c.densityDpi} dpi, text x${c.fontScale}${if (isInMultiWindowMode) ", sharing the screen" else ""}")
            appendLine("Faceplate: $laidOut")
            appendLine("Theme: ${app.settings.themeId}, screen: ${app.settings.lcdStyle}, haptics: ${app.settings.haptics}")
            appendLine("Screen: $screen")
            appendLine("Desk: ${app.tape.all().size} printouts, ${app.notes.list().size} notes, ${app.rewind.list().size} rewind points")
            appendLine("----")
            append(app.log.dump())
        }
        share(writeShared("graphti-debug.txt") { it.writeText(text) }, "text/plain", "Send debug log")
    }

    fun sharePrintout(shot: ScreenShot) {
        val scale = 6
        val bmp = Bitmap.createBitmap(ScreenShot.W * scale + 48, ScreenShot.H * scale + 48, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(0xFFF6F3EA.toInt())
        val ink = 0xFF2A2F6B.toInt(); val dot = scale - 1
        for (y in 0 until ScreenShot.H) for (x in 0 until ScreenShot.W) if (shot.pixel(x, y))
            for (dy in 0 until dot) for (dx in 0 until dot) bmp.setPixel(24 + x * scale + dx, 24 + y * scale + dy, ink)
        share(writeShared("graphti-printout.png") { f -> f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }, "image/png", "Share printout")
    }

    private fun writeShared(name: String, write: (File) -> Unit): Uri {
        val dir = File(cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, name).also(write)
        return FileProvider.getUriForFile(this, "$packageName.files", file)
    }

    private fun share(uri: Uri, type: String, title: String) {
        val send = Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(send, title))
    }

    private companion object { const val REWIND_EVERY_MS = 20_000L }
}

internal val GraphtiColors = darkColorScheme(
    primary = Color(0xFFE6AD48), onPrimary = Color(0xFF1B1D21),
    secondary = Color(0xFF6CC3BB), onSecondary = Color(0xFF12201F),
    background = Color(0xFF2A2E35), onBackground = Color(0xFFEEF0F3),
    surface = Color(0xFF1C1F24), onSurface = Color(0xFFEEF0F3),
    surfaceVariant = Color(0xFF2A2E36), onSurfaceVariant = Color(0xFFC9CED6),
    surfaceContainerLow = Color(0xFF1C1F24), surfaceContainer = Color(0xFF22262C), surfaceContainerHigh = Color(0xFF2A2E36),
    surfaceContainerHighest = Color(0xFF30343C),
    outline = Color(0xFF6B7280),
)

/** How far the calculator slides down when the desk opens, as a share of the screen height. */

@Composable
private fun GraphtiScreen(app: GraphtiApp, activity: MainActivity) {
    val machine by app.emulator.machine.collectAsState()
    val typing by app.emulator.typing.collectAsState()
    val deskVersion by app.deskVersion.collectAsState()
    val osStatus by app.emulator.osStatus.collectAsState()
    val incoming by activity.incoming.collectAsState()
    var vars by remember { mutableStateOf<List<com.au12.graphti.core.CalcVar>?>(null) }
    var varsLoading by remember { mutableStateOf(false) }
    var csv by remember { mutableStateOf<com.au12.graphti.core.CalcFiles.Csv?>(null) }
    val settings = app.settings
    val allThemes by app.themes.library.all.collectAsState()
    val theme = remember(settings.themeId, allThemes) { app.themes.byId(settings.themeId) }
    var editing by remember { mutableStateOf<com.au12.graphti.theme.Theme?>(null) }
    var themeProblems by remember { mutableStateOf<List<String>?>(null) }
    var deskOpen by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<DeskDialog?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    activity.keyboardToCalculator = !deskOpen && !menuOpen && dialog == null && editing == null

    val tape = remember(deskVersion) { app.tape.all() }
    val notes = remember(deskVersion) { app.notes.list() }
    val rewinds = remember(deskVersion) { app.rewind.list() }

    fun say(text: String) { scope.launch { snackbar.showSnackbar(text) } }

    fun importRom(uri: Uri) {
        scope.launch {
            val problem = withContext(Dispatchers.IO) { app.store.copyIn(uri) }
            if (problem != null) { snackbar.showSnackbar(problem); return@launch }
            app.takeRewindPoint(force = true)
            app.emulator.open(app.store.importTemp.path, demo = false, powerOn = true) { rc ->
                if (rc == 0) {
                    app.store.importTemp.copyTo(app.store.rom, overwrite = true)
                    app.store.autoState.delete()
                    settings.setDemo(false)
                } else {
                    app.boot()
                    say("That file isn't a ROM Graphti can run. It needs a TI-83 Plus or TI-84 Plus family ROM.")
                }
                app.store.importTemp.delete()
            }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) importRom(uri) }
    val pickRom = { picker.launch(arrayOf("*/*")) }

    fun sendMessage(rc: Int, name: String) = when (rc) {
        0 -> "Sent $name to the calculator."
        -2 -> "Graphti only sends programs, lists and other variables, never ROMs or OS files."
        8 -> "$name isn't a calculator file."
        6 -> "The calculator's memory is full."
        -1 -> "Load a ROM first."
        else -> "The calculator didn't take $name. Leave it on the home screen and try again."
    }

    fun sendPicked(uri: Uri) {
        val name = activity.displayName(uri)
        if (!com.au12.graphti.core.CalcFiles.isSendable(name)) { say("$name isn't a calculator file Graphti sends (programs, lists, apps and other variables)."); return }
        scope.launch {
            val file = withContext(Dispatchers.IO) { activity.copyToCache(uri, name) }
            if (file == null) { say("$name couldn't be read."); return@launch }
            app.emulator.sendFile(file.path) { rc -> file.delete(); say(sendMessage(rc, name)) }
        }
    }

    fun openCsv(uri: Uri) {
        scope.launch {
            val text = withContext(Dispatchers.IO) { activity.copyToCache(uri, "data.csv", 1024 * 1024)?.let { f -> f.readText().also { f.delete() } } }
            if (text == null) { say("That file couldn't be read."); return@launch }
            csv = com.au12.graphti.core.CalcFiles.parseCsv(text)
        }
    }

    fun sendLists(picks: List<Pair<Int, List<Double>>>) {
        val dir = File(activity.cacheDir, "incoming").apply { mkdirs() }
        var sent = 0; var failed: String? = null
        for ((list, values) in picks) {
            val f = File(dir, "L$list.8xl").apply { writeBytes(com.au12.graphti.core.CalcFiles.realList(list, values)) }
            app.emulator.sendFile(f.path) { rc ->
                f.delete()
                if (rc == 0) sent++ else if (failed == null) failed = sendMessage(rc, "L$list")
                if (list == picks.last().first) say(failed ?: "Sent ${picks.joinToString { "L${it.first}" }} to the calculator.")
            }
        }
    }

    fun refreshVars() { varsLoading = true; app.emulator.listVars { vars = it; varsLoading = false } }

    fun shareVar(v: com.au12.graphti.core.CalcVar) {
        val safe = v.name.replace(Regex("[^A-Za-z0-9_-]"), "_").ifEmpty { "var" }
        val f = File(File(activity.cacheDir, "shared").apply { mkdirs() }, "$safe.${v.extension}")
        app.emulator.exportVar(v, f.path) { ok ->
            scope.launch { if (ok) activity.shareFile(f, "application/octet-stream", "Share ${v.name}") else snackbar.showSnackbar("${v.name} couldn't be read.") }
        }
    }

    fun importTheme(uri: Uri) {
        scope.launch {
            val text = withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    activity.contentResolver.openInputStream(uri)!!.use(com.au12.graphti.theme.ThemeLibrary::read)
                }.getOrNull()
            }
            if (text == null) { snackbar.showSnackbar("That file couldn't be read."); return@launch }
            when (val r = app.themes.library.import(text)) {
                is com.au12.graphti.theme.ThemeLibrary.ImportResult.Added -> {
                    settings.setTheme(r.theme.id)
                    app.log.note("Imported theme ${r.theme.id}${if (r.replaced) " (replaced)" else ""}")
                    snackbar.showSnackbar(if (r.replaced) "Updated ${r.theme.name}" else "Added ${r.theme.name}")
                }
                is com.au12.graphti.theme.ThemeLibrary.ImportResult.Refused -> themeProblems = r.problems
            }
        }
    }

    fun exportTheme() {
        val t = theme
        val f = File(File(activity.cacheDir, "shared").apply { mkdirs() }, "${t.id}.json")
        f.writeText(app.themes.library.exportText(t.id))
        activity.shareFile(f, "application/json", "Share ${t.name}")
    }

    val themePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) importTheme(uri) }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) sendPicked(uri) }
    val csvPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) openCsv(uri) }

    androidx.compose.runtime.LaunchedEffect(incoming, machine) {
        val uri = incoming ?: return@LaunchedEffect
        if (machine == null) return@LaunchedEffect          // handled once a calculator is running
        activity.incoming.value = null
        val name = activity.displayName(uri).lowercase()
        if (name.endsWith(".json")) importTheme(uri)
        else if (name.endsWith(".csv") || name.endsWith(".txt") || name.endsWith(".tsv")) openCsv(uri) else sendPicked(uri)
    }

    BackHandler(enabled = deskOpen) { deskOpen = false }

    MaterialTheme(colorScheme = GraphtiColors) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(parseColor(theme.body.top), parseColor(theme.body.bottom))))) {
            if (machine == null) {
                Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                    Welcome(onImport = pickRom, onDemo = { settings.setDemo(true); app.resetCalculator() })
                }
            } else {
                com.au12.graphti.ui.CalculatorLayout(theme, settings.oneHanded, deskOpen, onCloseDesk = { deskOpen = false },
                    desk = {
                        Desk(
                            tape = tape, notes = notes, rewindCount = rewinds.size, typing = typing,
                            onTapeEntry = { dialog = DeskDialog.Printout(it) },
                            onClearTape = { dialog = DeskDialog.ClearTape },
                            onNote = { dialog = DeskDialog.Note(it) },
                            onAddNote = { dialog = DeskDialog.AddNote },
                            onType = { dialog = DeskDialog.Type },
                            onRewind = { dialog = DeskDialog.Rewind },
                            onSettings = { menuOpen = true },
                            onGuide = { dialog = DeskDialog.Guide },
                            onFiles = { dialog = DeskDialog.Files; refreshVars() },
                        )
                    },
                    faceplate = { slot ->
                        val docked = slot.mode == com.au12.graphti.theme.LayoutMode.DOCKED
                        androidx.compose.runtime.LaunchedEffect(docked) { if (docked) deskOpen = false }
                        Faceplate(
                            slot.theme, app.emulator, settings.lcdStyle, settings.haptics,
                            onPress = app.emulator::press, onRelease = app.emulator::release,
                            // with the desk docked beside the calculator, double-tap opens the menu instead
                            onLcdDoubleTap = { if (docked) menuOpen = true else deskOpen = !deskOpen },
                            modifier = slot.modifier, biasX = slot.biasX, biasY = slot.biasY,
                            graphGestures = !deskOpen && settings.graphGestures,
                            onLaidOut = { activity.laidOut = it; app.log.detail("laid out: $it") }, onNote = app.log::detail,
                        )
                    })
            }
            if (machine != null && !settings.tipsSeen && editing == null) {
                com.au12.graphti.ui.TipsCard(Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing),
                    onDone = { settings.setTipsSeenTo(true) })
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing))
        }

        when (val d = dialog) {
            is DeskDialog.Printout -> TapeEntryDialog(d.entry,
                onShare = { activity.sharePrintout(d.entry.shot) },
                onDelete = { app.tape.remove(d.entry.time); app.deskVersion.value++; dialog = null },
                onDismiss = { dialog = null })
            DeskDialog.ClearTape -> Confirm("Tear off the tape?", "Every printout on the tape is thrown away. The calculator is not changed.", "Tear off",
                { app.tape.clear(); app.deskVersion.value++; dialog = null }) { dialog = null }
            is DeskDialog.Note -> NoteDialog(d.note,
                onRestore = { dialog = null; deskOpen = false; app.restore(d.note) { ok -> if (!ok) say("That note couldn't be loaded.") } },
                onRename = { app.notes.rename(d.note.id, it); app.deskVersion.value++ },
                onDelete = { app.notes.delete(d.note.id); app.deskVersion.value++; dialog = null },
                onDismiss = { dialog = null })
            DeskDialog.AddNote -> AddNoteDialog(onSave = { name, color ->
                dialog = null
                app.saveNote(name, color) { ok -> if (!ok) say("The note couldn't be saved.") }
            }, onDismiss = { dialog = null })
            DeskDialog.Type -> TypeDialog(onType = { text, enter ->
                dialog = null; deskOpen = false
                val keys = KeyScript.parse(text).keys + if (enter) listOf(CalcKey.ENTER) else emptyList()
                app.emulator.type(keys)
            }, onDismiss = { dialog = null })
            DeskDialog.Rewind -> RewindSheet(rewinds, onPick = { p ->
                dialog = null; deskOpen = false
                app.restore(p) { ok -> if (!ok) say("That rewind point couldn't be loaded.") }
            }, onDismiss = { dialog = null })
            DeskDialog.Guide -> com.au12.graphti.desk.GuideSheet(app.guide, onDismiss = { dialog = null })
            DeskDialog.Files -> com.au12.graphti.desk.FilesSheet(vars, varsLoading,
                onSendFile = { filePicker.launch(arrayOf("*/*")) },
                onSendCsv = { csvPicker.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "*/*")) },
                onShareVar = ::shareVar,
                onDismiss = { dialog = null })
            null -> {}
        }
        csv?.let { c ->
            com.au12.graphti.desk.CsvDialog(c, onSend = { picks -> csv = null; sendLists(picks) }, onDismiss = { csv = null })
        }

        if (menuOpen) {
            MenuSheet(
                themes = app.themes.themes, settings = settings, machine = machine, osStatus = osStatus,
                onDismiss = { menuOpen = false },
                onImport = { menuOpen = false; pickRom() },
                onReset = { menuOpen = false; deskOpen = false; app.resetCalculator() },
                onDebugLogChange = { settings.setDebugLogOn(it); app.log.enabled = it },
                onShareLog = activity::shareDebugLog,
                onSmartSpeedChange = { settings.setSmartSpeedOn(it); app.emulator.smartSpeed = it },
                isBuiltIn = app.themes.library::isBuiltIn,
                onEditTheme = {
                    menuOpen = false; deskOpen = false
                    editing = if (app.themes.library.isBuiltIn(theme.id)) app.themes.library.copyOf(theme) else theme
                },
                onExportTheme = { menuOpen = false; exportTheme() },
                onImportTheme = { menuOpen = false; themePicker.launch(arrayOf("application/json", "text/*", "application/octet-stream")) },
                onDeleteTheme = {
                    menuOpen = false
                    val name = theme.name
                    if (app.themes.library.delete(theme.id)) { settings.setTheme(com.au12.graphti.core.Settings.DEFAULT_THEME); say("Deleted $name") }
                },
            )
        }
        themeProblems?.let { p ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { themeProblems = null },
                title = { Text("That faceplate couldn't be added") },
                text = { Text(p.take(12).joinToString("\n") { "• $it" } + if (p.size > 12) "\n…and ${p.size - 12} more" else "") },
                confirmButton = { androidx.compose.material3.TextButton(onClick = { themeProblems = null }) { Text("OK") } },
            )
        }
        editing?.let { t ->
            com.au12.graphti.ui.ThemeEditor(t,
                onSave = { edited ->
                    val problems = app.themes.library.save(edited)
                    if (problems.isEmpty()) {
                        settings.setTheme(edited.id); editing = null
                        app.log.note("Saved theme ${edited.id}")
                        say("Saved ${edited.name}")
                    }
                    problems
                },
                onClose = { editing = null })
        }
    }
}

private sealed interface DeskDialog {
    data class Printout(val entry: TapeEntry) : DeskDialog
    data object ClearTape : DeskDialog
    data class Note(val note: SavedCalc) : DeskDialog
    data object AddNote : DeskDialog
    data object Type : DeskDialog
    data object Rewind : DeskDialog
    data object Guide : DeskDialog
    data object Files : DeskDialog
}
