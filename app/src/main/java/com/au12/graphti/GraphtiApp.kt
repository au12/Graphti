package com.au12.graphti

import android.app.Application
import com.au12.graphti.core.DebugLog
import com.au12.graphti.core.Emulator
import com.au12.graphti.core.RomStore
import com.au12.graphti.core.Settings
import com.au12.graphti.theme.ThemeStore

/** App-wide objects. The emulator lives here so it survives the activity being recreated. */
class GraphtiApp : Application() {
    lateinit var log: DebugLog; private set
    lateinit var settings: Settings; private set
    lateinit var store: RomStore; private set
    lateinit var themes: ThemeStore; private set
    lateinit var emulator: Emulator; private set

    override fun onCreate() {
        super.onCreate()
        log = DebugLog()
        settings = Settings(this)
        log.enabled = settings.debugLog
        store = RomStore(this)
        themes = ThemeStore(this)
        emulator = Emulator(log)
        emulator.start()
        log.note("Graphti ${BuildConfig.VERSION_NAME} started, ${themes.themes.size} themes")
        boot()
    }

    /** Bring the calculator back the way it was left, or start it from its ROM. */
    fun boot() {
        val romPath = when {
            settings.usingDemo -> { emulator.post { com.au12.graphti.core.NativeCore.writeDemoRom(store.demoRom.path) }; store.demoRom.path }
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
        store.autoState.delete()
        boot()
    }
}
