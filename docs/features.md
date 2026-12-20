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

## Screen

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

## Saved automatically

When you leave Graphti the whole machine is saved, and it is restored when you come back: the screen,
memory, and whatever was running. "Reset the calculator" in the menu starts again from the ROM.

## Key-test demo

Without a ROM you can run a small test program that ships with Graphti. It is not a calculator. It draws
one box for each key and fills the box in while the key is held.

## Debug log

Switch on "Debug log" in the menu to record key presses and other detail, then "Send the debug log" to
share it as one text file. Start-up, ROM loading and errors are recorded even when it is off.
