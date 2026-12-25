# Roadmap

## Status

_Updated 2026-12-25._

- **Released:** v0.7.3, the first build signed with Graphti's own key; otherwise the same as v0.7.2, graph touch rebuilt after Adam's report from his Galaxy S24 Ultra (TI-84 Plus, OS 2.55MP).
  The leaps were Graphti's own arithmetic, the same on every phone. Tested on 41 screen shapes and, in the workspace,
  on Adam's ROM; not yet tried by hand on a phone.
- **In progress:** nothing half done.
- **Next step:** (1) Adam tries v0.7.3 and says how dragging and pinching feel; if anything is off, his debug log now
  holds the screen's shape, every drag and how long redraws took. (2) Tap the graph to place the cursor, then tap a
  menu row: no longer waiting for a debug log, because the OS's cursor and menu state can be measured on his ROM in
  a chat (`docs/development.md` has what is known).
  v1.0.0 follows once he's happy on his phone. No check-ins are scheduled.
- **Layouts (v0.6.0):** `theme/Layouts.kt` derives the landscape layout from any portrait theme (cuts the
  keypad at the row gap that splits it most evenly; screen in the middle). `LayoutMode.of` picks portrait,
  landscape, or docked (window at least 600 dp tall with 360 dp beside the faceplate). If Adam wants a
  hand-made landscape layout for a theme, add an optional `landscape` block to the theme format.
- **Editor ideas not built:** adding plates (the shapes behind keys), editing key radius and text size,
  and pinch to zoom the editor canvas. Add if Adam asks.
- **Tape as text idea:** the core has `GetRealAns` (interface/state.c), which reads Ans through the variable
  table the same validated way Files does. That could add the answer as text to each printout without any
  undocumented address. Can be tried on Adam's ROM.
- **Icon:** a G of LCD dots in the first quadrant of calculator-style axes (Adam chose the dot G, without the drip, with axes added).
- **Paper tape design note:** the tape prints the screen as a picture after each enter, not text. That works
  on every OS version and needs no OS memory.
- **CI:** Adam added the signing secrets on 2026-12-25. Releases from v0.7.3 update in place, and the build fails if the
  APK is signed with any other key (its fingerprint is in `android.yml`).
- **Idea for later:** an Android emulator run in GitHub Actions with the demo ROM, for the parts no test here reaches
  (the native library on a real Android, sharing, file pickers).

## Shipped

### v0.7.3
- Releases signed with Graphti's own key, so updates install in place.

### v0.7.2
- Graph touch rebuilt: the point under the fingers stays there on any screen, redraws as you go, split screens, TRACE.
- Tests on 41 screen shapes, and on the real OS when a ROM is at hand.
- Repeated keys no longer lost when typing; no stuck keys.

### v0.7.1
- The blank screen on phones (signed char in the core).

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

### Touch the screen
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
