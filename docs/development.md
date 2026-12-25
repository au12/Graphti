# Development

## Layout

| Path | What |
|---|---|
| `core/` | The emulator core as a C API (`src/graphti_core.h`) over the vendored Wabbitemu core, with host tests. |
| `core/demo-rom/` | The generator for the built-in key-test ROM. |
| `app/` | The Android app (Kotlin, Jetpack Compose) and the JNI bridge in `src/main/cpp`. |
| `tools/` | Generators for the built-in themes and the icon. |
| `docs/` | These pages and the README pictures. |

## Building

You need JDK 17 or newer, the Android SDK with platform 36, NDK 28.2.13676358 and CMake 3.22.1, plus a
host C++ compiler and CMake for the tests.

```sh
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleDebug           # app/build/outputs/apk/debug/app-debug.apk
```

Setting up the SDK from nothing:

```sh
sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0" "ndk;28.2.13676358" "cmake;3.22.1"
```

## Tests

```sh
cmake -S core -B /tmp/core && cmake --build /tmp/core && /tmp/core/core_tests /tmp    # the core by itself
./gradlew testDebugUnitTest                                                           # everything else
./gradlew :app:lintDebug                                                              # calls that older Androids lack
```

The Gradle tests build the core for the machine they run on (`app/build/host-core`) and load it through
the same JNI bridge the app uses, so `EmulatorTest` drives the real core through the app's own Kotlin
classes. They boot the built-in demo ROM, which contains no TI code.

Graph touch has four sets of tests:

| Test | What it checks |
|---|---|
| `GraphTest` | The arithmetic: the held point stays put through any sequence of fingers, limits, tidy windows. |
| `GraphRedrawTest` | Getting the calculator to redraw, against a stand-in with the OS's habits, in hundreds of random orders. |
| `AnyScreenTest` | The app's own layout on 41 screen shapes with real touch events. Where the graph is comes from the pixels drawn. |
| `RealOsTest` | All of it together on the calculator's real OS. Skipped unless you give it a ROM of your own. |

```sh
GRAPHTI_ROM=/path/to/your.rom ./gradlew testDebugUnitTest --tests '*RealOsTest*'      # about two minutes
```

Nothing in the repository or in CI may contain TI's ROM or operating system, so CI always skips `RealOsTest`. Run it
before a release that touches the graph, the keys or anything that reads the OS's memory. Keep the ROM outside the
repository.

## How graph touch works

- **Positions are calculator dots.** `ui/LcdGeometry` is the one place pixels and dots meet. The screen is drawn from
  it and touches are read through it, so they can't disagree on any phone. Nothing after it knows about pixels.
- **`core/GraphFingers`** keeps the graph point between the fingers where they took hold of it. A finger landing or
  lifting takes a fresh hold, so there is never a jump.
- **`ui/ScreenTouch`** decides what touches mean: taps, drags, pinches, and touches Android takes away.
- **`core/GraphRedraw`** gets the calculator to draw the window the fingers chose, one redraw at a time.
- **Each `LcdFrame` carries its dots together with the window they were plotted for**, so a picture is always moved
  from where it really is.

## The OS's memory

Graphti's touch layer reads and writes a few places in the calculator OS's RAM (`core/OsMemory.kt`). These were
confirmed on a TI-84 Plus with OS 2.55MP.

| Address | What |
|---|---|
| 0x859A | The context: the key code of the screen showing. Home 0x40, graph 0x44, MODE 0x45, WINDOW 0x48, Y= 0x49, TABLE 0x4A, FORMAT 0x57, an error 0x52. It stays 0x44 with a menu open over the graph. |
| 0x89F2 (IY+2) | Bit 2: the graph itself is on the screen. Bit 0: TRACE is on (undocumented). High four bits: function 1, polar 2, parametric 4, sequence 8. |
| 0x89F3 (IY+3) | Bit 0: the graph must be redrawn. Bit 2: the free cursor is showing. |
| 0x8A02 (IY+18) | A waiting `2nd` or `alpha`. |
| 0x8DA1 to 0x8DA4 | Where the graph is plotted: left, bottom, height, width. Full 0, 0, 64, 96. Horiz 0, 32, 32, 96. G-T 0, 12, 52, 48. |
| 0x8D18, 0x8D19 | The graph cursor: row from the bottom, column. |
| 0x8F50 on | Xmin, Xmax, Xscl, Ymin, Ymax, Yscl, nine bytes each. |
| 0x9152, 0x915B | ΔX, ΔY. |
| 0x9340 | The OS's own copy of the graph, 768 bytes, without cursor or text. |

Habits worth knowing:

- A window written while the OS is plotting is lost: it finishes the old picture and calls it up to date.
- ON stops a plot within about 0.1 s and leaves it marked unfinished. On a graph that is waiting for keys ON does nothing.
- Plotting y=x² takes about 2.4 s of the calculator's time.
- The same key has to be up for about 50 ms before the OS takes it again.
- It answers ERR:WINDOW RANGE when one dot is less than about a billionth of the numbers around it.

## Pictures in the README

```sh
./gradlew testDebugUnitTest -Pscreenshots
```

`ScreenshotTest` draws each built-in faceplate with a made-up screen and writes
`docs/screenshots/mobile-*.png`. Run it after any change to how the faceplate looks.

## Generated files

- `core/src/demo_rom.h` from `python3 core/demo-rom/make_demo_rom.py > core/src/demo_rom.h`
- `app/src/main/assets/themes/*.json` from `python3 tools/make_themes.py`
- `icon.svg`, `icon.png` and the launcher drawables from `python3 tools/make_icon.py` (needs Pillow)

CI fails if the first two are out of date.

## Releases

A release is a commit on `main` that changes `VERSION` and adds a `## vX.Y.Z — date` section to
`CHANGELOG.md`. The Build workflow tests, builds the APK, creates the tag and publishes the GitHub
release. Run the Android workflow by hand to try a build between releases.

Release APKs are signed when the repository has the secrets `ANDROID_KEYSTORE_BASE64`,
`ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD`. Without them the build warns
and signs with a throwaway key, which cannot update an installed copy.
