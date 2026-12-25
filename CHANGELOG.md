# Changelog

## v0.7.3 — 2026-12-25

Graphti now updates in place. The app itself is the same as v0.7.2.

### Changed
- **Updates install over the old version.** Releases are signed with Graphti's own key from here on, so your ROM, notes, paper tape and faceplates stay put when you update.
- **One last uninstall.** Android won't install this over v0.7.2 or earlier, because each of those was signed with a different throwaway key. Uninstall the old version first, then import your ROM again.

## v0.7.2 — 2026-12-25

Dragging and pinching a graph works properly now, on any screen: the point you touch stays under your finger.

### Fixed
- **Graphs follow your fingers.** Graphti measured each new touch from where the last one had ended, so from the second drag on the graph leapt away as soon as you touched it, and adding or lifting a finger made it leap again. That was a mistake in Graphti and it happened on every phone. The point under your finger now stays there, with one finger or more, however soon you touch the graph again.
- **Any screen.** Touches are read from where the calculator's screen was actually drawn, so size, density, rotation, split screen and folding make no difference. Tested on 41 screen shapes, from a 3.2 inch phone to a 14 inch tablet.
- **Drags made while the calculator was still drawing are no longer lost.** They used to leave a picture that didn't match the window it was supposed to show.
- **The picture doesn't jump back when you lift your finger.** It stays where you left it until the new one is ready.
- **Menus over a graph are left alone.** With ZOOM, CALC or another menu open, a touch could move the graph behind it and close the menu.
- **Horiz and G-T split screens** moved by the wrong amount. Now only the graph's part of the screen moves, and by the right amount.
- **TRACE carries on after a drag**, and a waiting `2nd` no longer turns the redraw into TABLE.
- **Repeated digits arrive when typing.** Type it and hardware keyboards could drop a key pressed twice in a row: 1000077 arrived as 107.
- **Importing a faceplate works on Android 8 to 12.** It always said the file couldn't be read there.
- **No stuck keys.** When Android takes a touch away, for a swipe home or a call, the key is let go and a half-made drag is undone.

### Changed
- **The graph redraws while you drag**, not only when you lift. Graphti runs the calculator as fast as your phone can for those moments and shows only finished pictures. A graph that takes the calculator a long time is shown being plotted after about a second.
- **Shorter numbers in WINDOW.** A pan moves by whole dots, so a friendly window stays friendly. A zoom rounds the size of a dot to three digits and puts 0 on a dot.
- **The calculator's screen fills its glass.** It used to be rounded down to a whole number of pixels per dot, which left a margin on most phones.
- **The debug log** says how the faceplate fitted your screen, where each drag began and ended, and how long the redraw took.

## v0.7.1 — 2026-12-20

Fixes the blank screen on phones. Every earlier build was affected on every Android phone.

### Fixed
- **Blank screen on phones.** The emulator core was written for PCs, where C's plain `char` is signed. On phones (ARM) it is unsigned, and the emulated processor misbehaved: the calculator never drew anything and never settled. The core is now always built with signed `char`, the build refuses to compile without it, and the release checks run the core's tests again under ARM's rule.
- **The broken state isn't brought back.** Updating discards the calculator's auto-saved state and rewind points once, because they were saved by the broken build, and starts the calculator fresh from your ROM. Your paper tape, faceplates and settings stay. Sticky notes saved on a phone before this version won't open properly; delete them.

### Changed
- **The debug log says what the screen shows**: on or off, how many dots are lit, the contrast, and whether the calculator's processor is idle.

## v0.7.0 — 2026-12-20

Graphti works with TalkBack, and explains itself the first time you open it.

### Added
- **TalkBack.** Every key is found and read by name, with its `2nd` and alpha functions, and can be pressed with TalkBack's double-tap. The screen opens the desk.
- **First-run tips.** A card on first launch covers the three things nobody would guess: double-tap for the desk, dragging and pinching graphs, and turning the phone sideways. Settings can show it again.

### Changed
- **Docs read through** for the new layouts and corrected where Reset and the debug log live (in Settings on the desk).

## v0.6.0 — 2026-12-20

Graphti turns with your phone and uses a tablet's space.

### Added
- **Landscape.** Turn the phone on its side and the faceplate splits like a game controller: the screen in the middle, the upper key rows on the left, the number pad on the right. Works for every faceplate, including ones you made, with nothing extra to set up.
- **Tablets.** On a large screen held sideways, the full faceplate sits on the left and the desk stays open beside it. Double-tap the screen for Settings.
- **One-handed mode.** Settings → One-handed moves the keys toward your left or right thumb and down to the bottom of the screen. Upright only.

### Changed
- **The app is no longer locked upright.** It follows your phone's rotation setting. Turning it doesn't restart anything.

## v0.5.0 — 2026-12-20

Make the faceplate yours: edit any layout on the phone, and share faceplates as files.

### Added
- **Faceplate editor.** Copy a built-in faceplate or edit your own. Tap a key to select it, drag it to move it, drag the round handle to resize it. Change what's printed on each key, where its legends go and its style. Change the colours of each key style, the screen and the body. Snap to a grid, undo every step, and see overlapping keys outlined in red.
- **Import and export.** Share a faceplate as a JSON file, and add one from a file or by opening it from another app. A file that isn't a usable faceplate is refused with a list of what's wrong.
- **Delete your own faceplates** from the menu. The built-in three can't be changed or deleted, only copied.

### Changed
- **New icon:** a G made of screen dots, sitting on calculator-style graph axes.

## v0.4.0 — 2026-12-20

Programs and lists move between Graphti and the rest of your phone, and a guidebook of commands sits on the desk.

### Added
- **Send files to the calculator.** Programs, lists, matrices, pictures, apps and other calculator files go in as if over the link cable: from Files on the desk, or by opening or sharing a file to Graphti from another app.
- **CSV to lists.** Open a CSV and choose which column goes into which of L1 to L6. A heading row is recognised, and cells that aren't numbers are left out and counted.
- **Share what's on the calculator.** Files lists the calculator's variables (programs, lists, matrices and so on, with size and whether archived) and shares any of them as a calculator file.
- **Guidebook.** 111 commands with their syntax, where to find each one on the keys, what it does and an example. Search by name or by what it does. Written for Graphti, not copied from a manual.

### Changed
- **Never sends ROMs, saved states or OS upgrades.** The core can load all of those through the same path as programs; Graphti checks every file first and refuses them.
- **A more compact desk** so the new guidebook and folder fit.

## v0.3.0 — 2026-12-20

Graphs move under your fingers, and the calculator no longer makes you wait for it.

### Added
- **Pan and zoom graphs.** On the graph screen, drag with one finger to move and pinch with two to zoom. The picture follows your fingers, and when you lift them Graphti sets the calculator's window to match and redraws, so WINDOW shows the new values too.
- **Smart speed.** While the calculator is working (drawing a graph, running a program) it runs up to 4 times faster; while it waits for a key it runs at real speed, so key timing and the cursor blink stay true. Switch it off in Settings.
- **Calculator status** in Settings: which screen the calculator's OS says is showing and, on the graph, its window. Graph gestures act only while it says Graph, and they check again before changing anything.

### Changed
- **The key-test demo maps memory the way the calculator OS does**, so the tests exercise the same memory the graph gestures write.

## v0.2.0 — 2026-12-20

Double-tap the screen and the calculator slides down to show a desk: a paper tape of everything you've worked out, sticky notes that save the whole calculator, rewind, and a card for typing or pasting an expression.

### Added
- **The desk.** Double-tap the screen to open it; tap the calculator or press back to return. The screen stays in view underneath.
- **Paper tape.** Every time you press enter, the screen prints onto the tape once the calculator has finished. It keeps the last 300 printouts, survives a memory clear, and each one can be shared as a picture.
- **Sticky notes.** Save the whole calculator under a name and colour, and load it again later.
- **Rewind.** Graphti keeps the calculator every 20 seconds while you use it, and before every load, import or reset. The last 20 points are one tap away.
- **Type it.** Type or paste an expression and Graphti presses the keys, waiting for the calculator between keys. Letters go in with alpha, `√(` with 2nd, and so on.
- **Hardware keyboards.** Digits, operators, letters and functions type as they do in Type it; arrows, enter, backspace (del) and Esc (clear) work as keys and can be held.

### Changed
- **Settings moved to the desk.** The menu that the double-tap used to open is now the Settings button on the desk.

## v0.1.0 — 2026-12-20

The foundation: Graphti boots a calculator ROM, draws a touch faceplate around it and remembers where you left off.

### Added
- **The real calculator.** Runs TI-83 Plus and TI-84 Plus family ROMs (monochrome models) that you import from your own calculator.
- **Three faceplates.** Classic five (the default), Menu row and Big pad, each showing every key's main, `2nd` and `alpha` function.
- **Three screen styles.** Reflective with a dot grid and soft shadow, Crisp, and Backlit.
- **Touch that keeps up.** Any number of keys at once, a haptic click on press and release, and a tap is held for at least 60 ms of calculator time so it is never missed.
- **Saved automatically.** The whole machine is saved when you leave and restored when you return.
- **Menu on a double-tap of the screen.** Faceplate, screen style, haptics, ROM import, reset and the debug log.
- **Key-test demo.** A built-in test program for trying the keys and screen without a ROM.
- **Debug log.** Switch it on and send it as one file.
