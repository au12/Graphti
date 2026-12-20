# Roadmap

## Status

_Updated 2026-12-20._

- **Released:** v0.7.1, fixes the blank screen on phones (signed char). Adam's first real-phone test
  (Galaxy S24 Ultra, TI-84 Plus OS 2.55MP) found it; his ROM booted and computed 2+3 on the core built
  with ARM's char rule after the fix. Waiting on his next try.
- **In progress:** nothing half done.
- **Next step: waiting on Adam.** (1) He installs v0.7.1, imports his TI-84 Plus ROM and reports
  what's wrong; fix those as 0.x patches. (2) He sends a debug log after opening Settings on the home screen,
  a graph, a menu and the table; use it to confirm the context values and build the touch-the-screen items.
  (3) He adds the four `ANDROID_KEYSTORE_*`/`ANDROID_KEY_*` secrets so builds update in place. v1.0.0 follows
  once he's happy on his phone. Scheduled check-ins stopped here.
- **Layouts (v0.6.0):** `theme/Layouts.kt` derives the landscape layout from any portrait theme (cuts the
  keypad at the row gap that splits it most evenly; screen in the middle). `LayoutMode.of` picks portrait,
  landscape, or docked (window at least 600 dp tall with 360 dp beside the faceplate). If Adam wants a
  hand-made landscape layout for a theme, add an optional `landscape` block to the theme format.
- **Editor ideas not built:** adding plates (the shapes behind keys), editing key radius and text size,
  and pinch to zoom the editor canvas. Add if Adam asks.
- **Tape as text idea:** the core has `GetRealAns` (interface/state.c), which reads Ans through the variable
  table the same validated way Files does. That could add the answer as text to each printout without any
  undocumented address. Try it once a real-OS debug log confirms Files can read the variable table.
- **Needs a debug log from Adam's real calculator before building:** tap a menu row, tap an old entry, tap
  the graph to place the cursor, and the tape as text. The OS addresses for those (menu state, home-screen
  history, graph cursor) are not in the public documentation Graphti relies on, so they must be confirmed
  on a real OS first. Settings → Calculator status shows what Graphti reads today; ask Adam to open it on
  the home screen, the graph, a menu and the table and send the debug log (with Debug log switched on).
- **OS addresses in use** (`core/OsMemory.kt`): cxCurApp 0x859A, the window block from 0x8F50, graphDraw
  at IY+3 bit 0. Context values come from key codes (home 0x40, graph 0x44, mode 0x45); 0x45 is documented,
  0x40 and 0x44 follow the same key-code table and are confirmed by the status readout on a real OS.
- **Icon:** a G of LCD dots in the first quadrant of calculator-style axes (Adam chose the dot G, without the drip, with axes added).
- **Paper tape design note:** the tape prints the screen as a picture after each enter, not text. That works
  on every OS version and needs no OS memory. Copying a printout as text needs the OS-memory layer (v0.3.0).
- **CI:** the first release run passed end to end and published `Graphti-0.1.0.apk`. It was signed with a
  throwaway key because the repository has no signing secrets yet; until Adam adds them, each release has to
  be installed over an uninstall.
- **Not yet tried on a real phone or with a real ROM.** Everything so far is verified by the automated
  tests and the JVM screenshots only. Adam's first run on his phone with his TI-84 Plus ROM decides what to
  fix first.

## Shipped

### v0.7.0
- TalkBack names and presses for every key; first-run tips card; docs read-through.

### v0.6.0
- Landscape layout derived from every faceplate; tablet layout with the desk docked; one-handed mode.

### v0.5.0
- Faceplate editor: move, resize, labels, legend placement, styles, colours, snap, undo, overlap warnings.
- Import and export faceplates as JSON; delete your own.
- New G icon.

### v0.4.0
- Send calculator files in from Files, or by opening or sharing them to Graphti.
- CSV to lists L1 to L6.
- List and share the calculator's variables.
- Guidebook of 111 commands, searchable.

### v0.3.0
- Pan and zoom graphs with one and two fingers; the calculator's window follows.
- Smart speed: up to 4x while the calculator is busy.
- Calculator status readout in Settings (the in-app check for OS memory).

### v0.2.0
- The desk, opened by double-tapping the screen.
- Paper tape of screen printouts after each enter; share as a picture.
- Sticky notes: named saved calculators.
- Rewind: automatic points every 20 s of use and before every load or reset.
- Type it: type or paste an expression and Graphti presses the keys.
- Hardware keyboard support.

### v0.1.0
- Emulator core (TI-83 Plus / TI-84 Plus family) with saved states.
- Faceplates drawn from theme files; three built in.
- Crisp, reflective and backlit screen styles.
- Multi-touch keys with haptics and a minimum hold.
- ROM import, automatic save and restore, reset.
- Built-in key-test demo ROM.
- Debug log that can be sent as one file.

## Planned

### After a real-OS debug log: touch the screen
- Tap a menu row to choose it, tap an old entry to reuse it, tap a graph to place the cursor.
- Paper tape printouts as text: copy an answer, reuse an entry.

### v1.0.0
- Polish from real use, complete docs.

## Ideas

- A high-resolution graph drawn by the real OS in tiles.
- A game-pad layout for games.
- Sound through the link port.

## Deferred

- **Colour models (TI-84 Plus C Silver Edition, CE).** Different screen and, for the CE, a different core
  and licence. Revisit after 1.0 if wanted.
- **A second linked calculator.** No use for it yet.
