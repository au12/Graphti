package com.au12.graphti

import android.app.Application
import com.au12.graphti.core.DebugLog
import com.au12.graphti.core.Emulator
import com.au12.graphti.core.NativeCore
import com.au12.graphti.core.RomStore
import com.au12.graphti.core.Settings
import com.au12.graphti.desk.SavedCalc
import com.au12.graphti.desk.ScreenShot
import com.au12.graphti.desk.StateShelf
import com.au12.graphti.desk.TapeEntry
import com.au12.graphti.desk.TapeStore
import com.au12.graphti.theme.ThemeStore
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File

/** App-wide objects. The emulator lives here so it survives the activity being recreated. */
class GraphtiApp : Application() {
    lateinit var log: DebugLog; private set
    lateinit var settings: Settings; private set
    lateinit var store: RomStore; private set
    lateinit var themes: ThemeStore; private set
    lateinit var emulator: Emulator; private set
    lateinit var tape: TapeStore; private set
    lateinit var notes: StateShelf; private set
    lateinit var rewind: StateShelf; private set
    /** Bumped when the tape, notes or rewind points change, so the desk redraws. */
    val deskVersion = MutableStateFlow(0L)
    private var pressesAtLastRewind = -1L
    val guide by lazy { com.au12.graphti.desk.Guide.load(this) }

    override fun onCreate() {
        super.onCreate()
        log = DebugLog()
        settings = Settings(this)
        log.enabled = settings.debugLog
        store = RomStore(this)
        themes = ThemeStore(this)
        emulator = Emulator(log)
        emulator.smartSpeed = settings.smartSpeed
        if (settings.stateFormat < STATE_FORMAT) {
            // Up to 0.7.0 the core was built with ARM's unsigned char, which broke the emulated CPU on
            // phones. A state saved by that build would bring the blank screen back, so start fresh once.
            val hadState = store.autoState.exists()
            store.autoState.delete()
            File(cacheDir, "rewind").deleteRecursively()
            if (hadState) log.note("Discarded the saved state and rewind points from before 0.7.1")
            settings.setStateFormatTo(STATE_FORMAT)
        }
        tape = TapeStore(File(filesDir, "tape.bin"))
        notes = StateShelf(File(filesDir, "notes"))
        rewind = StateShelf(File(cacheDir, "rewind"), capacity = REWIND_POINTS)
        emulator.onPrint = { px ->
            if (tape.add(TapeEntry(System.currentTimeMillis(), ScreenShot.fromPixels(px)))) deskVersion.value++
        }
        emulator.start()
        log.note("Graphti ${BuildConfig.VERSION_NAME} started, ${themes.themes.size} themes")
        boot()
    }

    /** Bring the calculator back the way it was left, or start it from its ROM. */
    fun boot() {
        val romPath = when {
            settings.usingDemo -> { emulator.post { NativeCore.writeDemoRom(store.demoRom.path) }; store.demoRom.path }
            store.rom.exists() -> store.rom.path
            else -> null
        }
        if (romPath == null) { emulator.close(); return }
        if (store.autoState.exists()) {
            emulator.open(store.autoState.path, settings.usingDemo, powerOn = false) { rc ->
                if (rc != 0) { store.autoState.delete(); emulator.open(romPath, settings.usingDemo, powerOn = true) }
            }
        } else {
            emulator.open(romPath, settings.usingDemo, powerOn = true)
        }
    }

    /** Start the calculator again from its ROM, forgetting the saved state. */
    fun resetCalculator() {
        takeRewindPoint(force = true)
        store.autoState.delete()
        boot()
    }

    /** Save the calculator as a sticky note. */
    fun saveNote(name: String, color: Int, done: (Boolean) -> Unit = {}) = saveTo(notes, name, color, done)

    /** Save a rewind point if keys were pressed since the last one (or [force]). */
    fun takeRewindPoint(force: Boolean = false) {
        if (emulator.machine.value == null) return
        val presses = emulator.keyPresses
        if (!force && presses == pressesAtLastRewind) return
        pressesAtLastRewind = presses
        saveTo(rewind, "", 0) {}
    }

    /** Put the calculator back to a saved note or rewind point. The current state becomes a rewind point first. */
    fun restore(item: SavedCalc, done: (Boolean) -> Unit = {}) {
        val time = System.currentTimeMillis()
        val (id, file) = rewind.newStateFile(time)
        emulator.post {
            // Save the current calculator, then open the saved one, then file the rewind point. In that
            // order, so trimming old rewind points can never remove the file being opened.
            val before = currentShot()
            val saved = NativeCore.isOpen() && NativeCore.saveState(file.path) == 0
            pressesAtLastRewind = emulator.keyPresses
            emulator.open(item.state.path, settings.usingDemo, powerOn = false) { rc ->
                if (saved) rewind.commit(id, "", time, 0, before) else file.delete()
                if (rc != 0) boot()
                log.note("restore ${item.id}: $rc")
                deskVersion.value++
                done(rc == 0)
            }
        }
    }

    private fun saveTo(shelf: StateShelf, name: String, color: Int, done: (Boolean) -> Unit) {
        val time = System.currentTimeMillis()
        val (id, file) = shelf.newStateFile(time)
        emulator.post {
            val shot = currentShot()
            val ok = NativeCore.isOpen() && NativeCore.saveState(file.path) == 0
            if (ok) shelf.commit(id, name, time, color, shot) else file.delete()
            deskVersion.value++
            done(ok)
        }
    }

    /** On the emulator thread: the screen as it is now. */
    private fun currentShot(): ScreenShot? {
        if (!NativeCore.isOpen()) return null
        val px = ByteArray(NativeCore.LCD_W * NativeCore.LCD_H)
        NativeCore.lcdMono(px)
        return ScreenShot.fromPixels(px)
    }

    companion object {
        const val REWIND_POINTS = 20
        const val STATE_FORMAT = 2
    }
}
