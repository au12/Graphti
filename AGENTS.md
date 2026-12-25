# Graphti: rules for working on this app

## The one goal

An Android app that runs the real calculator software (TI-83 Plus / TI-84 Plus family) in an emulator and
makes it easier to use than the calculator itself: a faceplate built for touch, and tools a phone can add.
Adam's own calculator is a TI-84 Plus; that is the model to get right first.

## Settled decisions

- **Engine.** The vendored Wabbitemu core (MIT) under `core/third_party/wabbitemu`, reached only through
  `core/src/graphti_core.h`. Do not rewrite calculator behaviour; add features as a layer that presses keys
  and reads or writes the emulated memory.
- **Signed char.** The core is built with `-fsigned-char` (Wabbitemu assumes x86's signed char; on ARM the
  emulated CPU breaks and the screen stays blank). `graphti_core.cpp` has a static_assert, and the release
  checks run the core tests a second time with `-funsigned-char` in the flags to prove the override holds.
- **Faceplates are themes.** Everything around the screen is drawn from a theme JSON file
  (`docs/themes.md`). Built-ins come from `tools/make_themes.py`. The default is "Classic five" with the
  full-size screen.
- **Faceplates are original designs.** Graphti's built-in themes are its own layouts and artwork. Never
  add Texas Instruments' logo, model names, product artwork or a copy of its faceplate to the app, the
  icon, the docs or the store listing. Key legends state what each key does under the real OS, spelled the
  way the OS spells them; that part must stay accurate (2nd + mode is quit, and so on).
- **Touch knows nothing about phones.** Positions on the calculator's screen are calculator dots. `LcdGeometry` is the
  only place pixels and dots meet, for drawing and for touch alike; never compute one anywhere else, and never write
  a screen size, density or phone model into code. The rule for graphs: the point under the fingers stays under the
  fingers, whatever lands, lifts or redraws.
- **One graph redraw at a time.** Only `GraphRedraw` writes the window, and never while the OS is plotting (the write
  would be lost). A picture on show always carries the window it was plotted for (`LcdFrame`).
- **Tools open by double-tapping the screen** and are drawn as desk props (paper tape for history, sticky
  notes for saved states, a guidebook for command search). No tool strip on the faceplate.
- **Stack.** Kotlin, Jetpack Compose, one activity. The core is C/C++ through the NDK. No large new
  dependency without a measured reason.
- **Bundle id** `com.au12.graphti`. Licence MIT; the vendored core keeps its own MIT notice.

## Never

- Never commit, download, bundle or fetch a calculator ROM or TI operating-system file. `.gitignore` blocks
  `*.rom`, `*.sav`, `*.8xu`. Tests and screenshots use the built-in demo ROM (`core/demo-rom`), which is an
  original program with no TI code.
- Never show TI's software in a README picture. `ScreenshotTest` draws a made-up screen.
- Never add Move up / Move down buttons; reordering is by dragging.
- No glassy or glossy chrome. The keys are matte; app screens (menu, dialogs) are flat Material.

## How it is tested

Nobody can run a phone from a chat, and TI's OS only when Adam attaches his ROM. Keep a ROM he sends outside the
repo (`/tmp`); it never goes into a commit, a fixture or CI. So:

- `core/tests/core_tests.cpp` boots the demo ROM in the core alone.
- `EmulatorTest` loads the core built for the host through the real JNI bridge and drives it with the
  app's own `Emulator` class: every key, quick taps, pause, saved states.
- `AnyScreenTest` runs the real layout on 41 screen shapes with real touch events and reads the answer from the pixels.
  Add a shape there when a phone misbehaves. `GraphTest` and `GraphRedrawTest` cover the arithmetic and the redrawing.
- `RealOsTest` runs the whole app on the calculator's own OS: `GRAPHTI_ROM=/path/to/the.rom ./gradlew testDebugUnitTest`.
  It is skipped without a ROM, so CI never runs it. Run it before any release that touches the graph, the keys or
  the OS's memory. If there is no ROM in the chat, say that it wasn't run.
- `ThemeTest` checks every built-in theme has all 50 keys, in bounds, not overlapping.
- `ScreenshotTest` renders the real Compose faceplate on the JVM and writes the README pictures.
  Look at those PNGs after any visual change; it is the only way to see the UI here.
- Anything that depends on the real OS (the touch layer reading OS memory) must check what it reads for sense, fall
  back to plain key presses, and say what it did in the debug log. What is known about the OS's memory, and how it was
  confirmed, is in `docs/development.md`; add to it when something new is measured.

Run before every push: the core tests and `./gradlew testDebugUnitTest :app:lintDebug assembleDebug`
(`docs/development.md`). Lint is what catches a call that older Android versions don't have. An ordinary push does not start CI.

## Releases

A release is one commit on `main`: bump `VERSION`, add the `## vX.Y.Z — YYYY-MM-DD` section at the top of
`CHANGELOG.md`, move shipped items in `ROADMAP.md`, update the docs and retake screenshots if the look
changed. CI makes the tag, the GitHub release and attaches `Graphti-X.Y.Z.apk`. `0.x` until Adam is ready to
share it; minor for a new capability, patch for fixes.

## Where things stand

`ROADMAP.md` starts with a Status section. Keep it current at the end of every working session: what was
just finished, what is half done, and the next step. Every chat starts cold and reads it first.

## Open decisions (Adam's call)

- Whether Graphti is only for him and family or will be shared publicly.
