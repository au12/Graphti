# Roadmap

## Status

_Updated 2026-12-20._

- **Released:** v0.2.0, the desk.
- **In progress:** nothing half done.
- **Next step:** v0.3.0, touch the screen. Start with smart speed (simplest, no OS memory needed), then the
  OS-memory layer: read the OS version from the ROM, find the home-screen and menu state, and build the
  in-app self-test before any feature that depends on it.
- **Waiting on Adam:** which G icon (options sent in chat: 1 Drip, 2 Plotted, 3 Cursor; Drip recommended).
- **Paper tape design note:** the tape prints the screen as a picture after each enter, not text. That works
  on every OS version and needs no OS memory. Copying a printout as text needs the OS-memory layer (v0.3.0).
- **CI:** the first release run passed end to end and published `Graphti-0.1.0.apk`. It was signed with a
  throwaway key because the repository has no signing secrets yet; until Adam adds them, each release has to
  be installed over an uninstall.
- **Not yet tried on a real phone or with a real ROM.** Everything so far is verified by the automated
  tests and the JVM screenshots only. Adam's first run on his phone with his TI-84 Plus ROM decides what to
  fix first.

## Shipped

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

### v0.3.0: touch the screen
- Tap a menu row to choose it, tap an old entry to reuse it, tap a graph to place the cursor.
- Paper tape printouts as text: copy an answer, reuse an entry.
- Pinch and drag graphs.
- Smart speed: full speed while the calculator is busy, real speed otherwise.
- In-app self-test for everything that reads the OS's memory.

### v0.4.0: files and the guidebook
- Programs, lists and apps in and out as calculator files; a CSV shared into a list.
- Command search with syntax cards (the guidebook on the desk).

### v0.5.0: your own themes
- Import and export theme files.
- In-app editor: drag keys to move and resize, edit labels, colours and shapes.

### v1.0.0
- Landscape, tablet and one-handed layouts.
- Polish from real use, complete docs.

## Ideas

- A high-resolution graph drawn by the real OS in tiles.
- A game-pad layout for games.
- Sound through the link port.

## Deferred

- **Colour models (TI-84 Plus C Silver Edition, CE).** Different screen and, for the CE, a different core
  and licence. Revisit after 1.0 if wanted.
- **A second linked calculator.** No use for it yet.
