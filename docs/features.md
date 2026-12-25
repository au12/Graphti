# Features

## The calculator

Graphti emulates the calculator's processor, memory, keypad and screen and runs the ROM you give it.
Nothing about the calculator's behaviour is rewritten: the menus, the maths, programs and apps are the
calculator's own.

Supported ROMs: TI-83 Plus, TI-83 Plus Silver Edition, TI-84 Plus, TI-84 Plus Silver Edition.
Colour models are not supported.

## Faceplates

The keypad is drawn from a theme file. Three are built in, and you switch between them in the menu.

- **Classic five.** Five columns, legends printed above each key, `mode`, `del` and `clear` beside the arrows.
- **Menu row.** Six columns with every menu key in one row and a large arrow pad.
- **Big pad.** Double-width `2nd` and `alpha`, a dense block of functions and a large number pad.

Every key shows three things: its own function, its `2nd` function (amber) and its `alpha` character (teal).

### Landscape, tablets and one hand

- **Landscape.** Turn the phone on its side and the faceplate is rearranged: the screen in the middle, the
  upper key rows (`y=` down to `sin`) on the left and the rest, with the number pad, on the right. Graphti works
  this out from the faceplate itself, so faceplates you make or import get it too. Double-tap the screen for
  the desk, as upright.
- **Tablets.** When the window is wide and at least 600 dp tall (a tablet on its side, or a phone in a large
  window), the full faceplate sits on the left and the desk stays open on the right. Double-tap the screen to
  open Settings.
- **One-handed.** Settings → One-handed → Left or Right makes the faceplate 84% of the screen's width, moves it
  toward that side and down to the bottom. It applies only while the phone is upright.
- **Any screen.** The faceplate fits itself to whatever window Graphti has: any size, shape or density, folded,
  split-screen or in a pop-up. Touches are read from where things were drawn, so nothing depends on which phone it is.

Graphti follows the phone's own rotation setting. Turn auto-rotate off to keep it upright.

### Your own faceplates

Under Faceplate in the menu:

- **Copy and edit** (on a built-in faceplate) or **Edit** (on one of yours) opens the editor.
- **Export** shares the current faceplate as a `.json` file.
- **Import** adds a faceplate from a file. Opening or sharing a `.json` faceplate to Graphti from another app
  does the same. Importing a file with the id of one of your faceplates replaces it; one with a built-in's id
  is added as a copy.
- **Delete** removes one of yours. The built-in three can only be copied.

A file that can't drive the calculator (a key missing or repeated, a key off the faceplate or smaller than 20
units, a colour that isn't `#RRGGBB`) is refused with the list of problems. The format is in
[Themes](themes.md).

### The editor

- **Tap** a key or the screen to select it. Tap empty space to edit the faceplate as a whole.
- **Drag** to move it. **Drag the round handle** at its corner to resize it.
- **Snap** keeps positions and sizes on a 2-unit grid.
- **Undo** steps back through every change.
- For a key: its label, `2nd` and alpha legends, whether legends sit above the key, on it or are hidden, and
  its style. The key still does the same thing on the calculator; only what's printed on it changes.
- The colours of a key's style (top, bottom, label, edge) change every key in that style.
- For the screen: bezel, glass and dot colours. For the faceplate: its name, body colours and legend colours.
- Keys that overlap another are outlined in red. Saving is still allowed, but they are hard to press.
- **Save** checks the faceplate first and lists anything that would stop it working.

## Screen

The screen is as large as its glass allows, and every dot starts and ends on a whole pixel.

- **Reflective** (default): separate dots, a faint grid and a soft shadow, like an unlit LCD.
- **Crisp**: solid pixels, no grid.
- **Backlit**: the same dots over a glow, for dark rooms.

The picture blends recent frames, so grey-scale tricks and ghosting in games show as they do on the device.
The calculator's own contrast setting works.

## Keys

- Any number of keys at once.
- A tap is held for at least 60 ms of calculator time, so a quick touch is not missed between keypad scans.
- Sliding well off a key lets go of it. It never rolls onto the next key.
- A haptic click on press and release. Turn it off in the menu.

## The desk

Double-tap the screen and the calculator slides down, leaving its screen in view, to show a desk. Tap the
calculator or press back to return.

### Paper tape

Every time you press enter, Graphti waits for the calculator to finish and prints the screen onto the tape:
the bottom few lines, where the entry and its answer are. Newest prints are at the bottom, where the printer
is. Tap a printout to see the whole screen, share it as a picture or remove it. "Tear off" clears the tape.

The tape keeps the last 300 printouts and is separate from the calculator: clearing the calculator's memory
or resetting it does not touch the tape. A printout is a picture of the screen, so it works the same on
every OS version. Copying an answer as text comes later.

### Sticky notes

"+ note" saves the whole calculator (memory, screen, whatever is running) under a name and colour. Tap a
note to rename it, throw it away, or load it. Loading replaces the calculator as it is now; the current
calculator is kept as a rewind point first.

### Rewind

While you use the calculator, Graphti keeps it every 20 seconds (only if a key was pressed since the last
time), and always before loading a note, importing a ROM or resetting. The last 20 points are listed with a
picture of the screen at that moment. Going back keeps the current calculator as a rewind point, so it can
be undone.

### Type it

Type or paste an expression and Graphti presses the keys at the calculator's cursor, holding each one
briefly and waiting for the calculator before the next. It knows what each key does under the OS:

| You type | Keys pressed |
|---|---|
| digits, `+ * / ^ ( ) , .` | the matching keys (`×` and `÷` work too) |
| `-` | minus between values, (−) otherwise |
| `A`–`Z`, `θ` | alpha, then the key with that letter |
| `x` | X,T,θ,n |
| `sin(` `cos(` `tan(` `log(` `ln(` | the function key |
| `sin⁻¹(` or `asin(` (and cos, tan) | 2nd, then the function key |
| `√(` or `sqrt(`, `e^(`, `10^(` | 2nd with x², ln, log |
| `π` or `pi`, `e`, `i`, `Ans` | 2nd with ^, ÷, ., (−) |
| `²` `⁻¹` `→` or `->` | x², x⁻¹, sto→ |
| `{ } [ ]` | 2nd with ( ) × − |
| `= ≠ > ≥ < ≤` | the TEST menu |
| a new line | enter |

Spaces are skipped. Anything else is listed as something it can't type.

### Guidebook

The red book holds 111 common commands: maths, numbers, probability, complex numbers, distributions,
statistics, lists, matrices, graphing, programming and memory. Each entry gives the syntax (optional parts
in brackets), where to find it on the keys, what it does, and usually an example. Search by name or by what
the command does ("standard deviation" finds stdDev(). Menus are named rather than numbered, because item
numbers moved between OS versions.

The entries are written for Graphti from how the commands behave. They are not copied from a manual.

### Files

The folder sends files to the calculator and shares files from it.

- **Send a file**: pick a calculator file (`.8xp`, `.8xl`, `.8xm`, `.8xk` and the other variable, group and app
  files). It goes in as if sent over the link cable. Leave the calculator on the home screen while it receives.
- **CSV to lists**: pick a CSV (commas, semicolons or tabs). Graphti shows each column of numbers and lets you
  choose L1 to L6 for each, or skip it. A first row that isn't numbers is taken as headings. Cells that aren't
  numbers are left out and counted. A list holds up to 999 numbers. Sending replaces what's in those lists.
- **On the calculator**: the calculator's variables, with kind, size and whether they are archived. Tap one to
  share it as a calculator file.

You can also open or share a calculator file or CSV to Graphti from another app (Files, Drive, email).

Graphti never sends a ROM, a saved state or an OS upgrade, even if it is renamed: it reads every file first.

Reading the variable list uses the calculator OS's variable table, which Graphti checks for sense before
reading. With the key-test demo there is no table, so the list says it can't be read.

### Settings

The Settings button holds what the double-tap used to open: faceplate, screen style, haptics, ROM import,
reset and the debug log.

## Keyboards

A hardware or Bluetooth keyboard types into the calculator while the calculator is showing. Printable
characters are typed as in Type it. The arrows, Enter, Backspace (del) and Esc (clear) act as those keys and
can be held down.

## Graphs under your fingers

On the graph screen, drag with one finger to move the graph and pinch with two to zoom.

- **The point you touch stays under your finger.** With two fingers, the point between them does. Adding or
  lifting a finger never makes the graph jump, and you can start the next drag before the calculator has caught up.
- **It redraws as you go.** Graphti sets the calculator's window (Xmin, Xmax, Ymin, Ymax) and has the calculator
  draw it, running it as fast as your phone can for those moments. You see only finished pictures: until the next
  one is ready the last one moves with your finger, so the part you uncover fills in a moment later. A graph that
  takes the calculator a long time is shown being plotted after about a second.
- **The numbers stay short.** A pan moves by whole dots, so a friendly window stays friendly. A zoom rounds the
  size of a dot to three digits and puts 0 on a dot, so the graph may settle by up to a dot as you lift. WINDOW
  shows the new values, and ZOOM still works as usual. Xscl and Yscl are left alone.
- **TRACE carries on** after a drag, with its cursor back in the middle.
- **Split screens.** In Horiz and G-T only the graph's part of the screen moves.
- **Limits.** A pinch stops before the calculator would answer with ERR:WINDOW RANGE.

This reads and writes the calculator OS's memory, so it acts only while the OS says the graph itself is showing
(not a menu over it), and it checks again just before writing. Switch it off in Settings ("Pan and zoom graphs").

## Smart speed

The calculator waits for keys by halting its processor. While it is not halted (drawing a graph, solving,
running a program) Graphti gives it 4 times as much time; while it waits, it runs at real speed, so key
repeat and the cursor blink are unchanged. Switch it off in Settings to see true calculator speed.

## Calculator status

Settings shows what Graphti reads from the calculator OS: the screen it says is showing and, on the graph,
the window. With the debug log on, every change is logged. If the status doesn't match what is on the
screen, please send the debug log: features that rely on the OS's memory depend on it.

## Saved automatically

When you leave Graphti the whole machine is saved, and it is restored when you come back: the screen,
memory, and whatever was running. "Reset the calculator" in the menu starts again from the ROM.

## Key-test demo

Without a ROM you can run a small test program that ships with Graphti. It is not a calculator. It draws
one box for each key and fills the box in while the key is held.

## Accessibility

- **TalkBack** finds every key and reads its name in words, then its `2nd` and alpha functions ("sine.
  second: inverse sine. alpha: E"). Double-tap with TalkBack to press it. The calculator's screen is a node
  too; activating it opens the desk.
- Names come from the legends on the faceplate, so a faceplate you relabel is read with your labels.
- The calculator's own screen is pixels, so TalkBack can't read what it shows. The paper tape's printouts are
  pictures for the same reason.

## First-run tips

The first time the calculator appears, a card explains double-tap for the desk, graph gestures and the
sideways layout. Settings → "Show the tips again" brings it back.

## Debug log

Switch on "Debug log" in the menu to record key presses, graph drags and other detail, then "Send the debug
log" to share it as one text file. Start-up, ROM loading and errors are recorded even when it is off, and the
file always says how the faceplate fitted your screen.
