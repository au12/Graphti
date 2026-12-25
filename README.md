<p align="center"><img src="icon.png" width="96" alt="Graphti icon"></p>
<h1 align="center">Graphti</h1>

<p align="center">Your graphing calculator on your Android phone: the calculator's own software, with a faceplate built for a touchscreen.</p>

<p align="center"><img src="docs/screenshots/mobile-classic-five.png" width="300" alt="Graphti showing a graph above its keypad"></p>

Graphti is an emulator. It runs the real operating system from a TI-83 Plus or TI-84 Plus family calculator
that you own, so every menu, program and answer behaves the way it does on the calculator. Around that it
draws a faceplate made for thumbs, and it is growing the things a phone can do that a calculator can't.

## What it does

- **Runs the real calculator.** Load a ROM made from your own calculator and it boots, pixel for pixel.
- **Faceplates as themes.** Three layouts are built in. Every key shows its main, `2nd` and `alpha` function.
- **Any screen, any way you hold it.** It fits itself to every size and shape of phone. Landscape splits the keys either side of the screen, tablets keep the desk open beside the faceplate, and a one-handed mode moves the keys toward your thumb.
- **Make your own faceplate.** Drag keys around, resize them, relabel and recolour them, and share the result as a file.
- **A screen that looks like a screen.** Crisp, reflective (dot grid and soft shadow) or backlit.
- **Made for touch.** Multi-touch keys, haptic clicks, and quick taps are never missed.
- **Graphs under your fingers.** Drag to move, pinch to zoom. The point you touch stays under your finger and the calculator redraws as you go.
- **No waiting.** Smart speed runs the calculator up to 4 times faster while it works.
- **A desk under the calculator.** Double-tap the screen: a paper tape of every answer, sticky notes that save the whole calculator, rewind, and a card to type or paste an expression.
- **Files in and out.** Send programs and lists to the calculator, turn a CSV into lists, and share what's on the calculator.
- **A guidebook.** Every common command with its syntax and where to find it, searchable.
- **Keyboards work.** A hardware or Bluetooth keyboard types into the calculator.
- **Picks up where you left off.** The whole calculator is saved when you leave and restored when you return.
- **A key-test demo.** No ROM yet? A small built-in test program shows that the keys and screen work.

More in [docs/features.md](docs/features.md).

## Why

The calculator apps on Android either rewrite the calculator, and are only ever close, or emulate it
faithfully and leave you poking at tiny keys. Graphti keeps the real software and puts the effort into the
part you touch.

## Screenshots

| Classic five | The desk | Menu row | Big pad | Editor |
|---|---|---|---|---|
| <img src="docs/screenshots/mobile-classic-five.png" width="160" alt="Classic five faceplate"> | <img src="docs/screenshots/mobile-desk.png" width="160" alt="The desk with paper tape and sticky notes"> | <img src="docs/screenshots/mobile-menu-row.png" width="160" alt="Menu row faceplate"> | <img src="docs/screenshots/mobile-big-pad.png" width="160" alt="Big pad faceplate"> | <img src="docs/screenshots/mobile-editor.png" width="160" alt="The faceplate editor with a key selected"> |

| Landscape | Tablet |
|---|---|
| <img src="docs/screenshots/mobile-landscape.png" width="420" alt="Landscape: keys either side of the screen"> | <img src="docs/screenshots/tablet-docked.png" width="420" alt="Tablet: faceplate with the desk open beside it"> |

The screens and printouts in these pictures are made up by the test suite, not calculator software.

## Install

Download the newest `Graphti-x.y.z.apk` from [Releases](https://github.com/au12/graphti/releases) and open
it on your phone. Android 8.0 or newer.

## You need a ROM

Graphti does not include calculator software and never downloads it. You make a ROM file from a
calculator you own and import it once. [docs/rom.md](docs/rom.md) explains how.

## Using it

- Double-tap the screen to open the desk. Settings (faceplate, screen style, haptics, ROM, reset, debug log) is on the desk.
- Hold `2nd` or `alpha` with one finger and press another key with a second, or press them in turn.
- Turn the phone sideways for the two-handed layout.
- TalkBack reads every key by name, with its `2nd` and alpha functions.

## Limits

- Monochrome models only: TI-83 Plus, TI-83 Plus Silver Edition, TI-84 Plus, TI-84 Plus Silver Edition.
- Tapping the calculator's screen itself (to place the graph cursor or pick a menu item) is not built yet.
- Tried by hand on one phone so far, a Galaxy S24 Ultra with a TI-84 Plus ROM. Everything else is covered by
  automated tests. See [docs/troubleshooting.md](docs/troubleshooting.md) if something is off on yours.

## More

- [Features](docs/features.md)
- [Getting a ROM](docs/rom.md)
- [Themes](docs/themes.md)
- [Troubleshooting](docs/troubleshooting.md)
- [Development](docs/development.md)
- [Roadmap](ROADMAP.md) and [changelog](CHANGELOG.md)

## Credits

- The emulator core is [Wabbitemu](https://github.com/sputt/wabbitemu) by Spencer Putt, Chris Shappell and
  James Montelongo (MIT). Graphti's changes to it are listed in
  [core/third_party/wabbitemu/README.graphti.md](core/third_party/wabbitemu/README.graphti.md).
- Key labels are set in [Barlow Condensed](https://github.com/jpt/barlow) by Jeremy Tribby (SIL Open Font License).
- Sticky notes are written in [Caveat](https://github.com/googlefonts/caveat) by Impallari Type (SIL Open Font License).

## Licence

MIT. See [LICENSE](LICENSE).

Graphti is not affiliated with or endorsed by Texas Instruments. TI-83 Plus and TI-84 Plus are trademarks
of Texas Instruments.
