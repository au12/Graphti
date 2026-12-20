# Troubleshooting

## The screen is blank after importing a ROM

A fresh ROM starts switched off and Graphti presses `on` for you. If the screen stays blank, press `on`.
If it is still blank, double-tap where the screen is, choose "Reset the calculator", and send the debug
log if that does not help.

## A key does nothing, or the wrong thing happens

Run the key-test demo (it is offered when no ROM is loaded; clearing the app's storage brings that screen
back). Every key has a box, and the box fills while the key is held. If a box does not fill, that is a
Graphti bug: send the debug log and say which key.

## The picture looks soft or uneven

The reflective screen draws a grid between dots. On small or low-density displays the dots may not land on
whole pixels. Try the Crisp screen style in the menu.

## Sending a debug log

1. Double-tap the screen and switch on "Debug log".
2. Do the thing that goes wrong.
3. Double-tap the screen again and choose "Send the debug log".

The file lists the app version, your device model and Android version, the calculator model and OS
version, your settings, and recent events. It does not contain your ROM or the calculator's memory.
