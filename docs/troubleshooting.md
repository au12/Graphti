# Troubleshooting

## The screen is blank after importing a ROM

Versions before 0.7.1 showed a blank screen on every phone. Update first.

A fresh ROM starts switched off and Graphti presses `on` for you. If the screen stays blank, press `on`.
If it is still blank, double-tap where the screen is, open Settings, choose "Reset the calculator", and
send the debug log if that does not help.

## A graph doesn't stay under my finger

Before 0.7.2 it didn't, on any phone. Update first. If it still slips, switch on the debug log (below), drag the
graph once or twice and send the log: it records the shape of your screen, where each drag began and ended, and the
window before and after.

If dragging does nothing, check that "Pan and zoom graphs" is on in Settings and that the graph itself is showing,
not a menu over it. While the calculator is busy with something else, such as a CALC result, the graph moves back
if it can't be redrawn.

## A key does nothing, or the wrong thing happens

Run the key-test demo (it is offered when no ROM is loaded; clearing the app's storage brings that screen
back). Every key has a box, and the box fills while the key is held. If a box does not fill, that is a
Graphti bug: send the debug log and say which key.

## The keys are in a different place sideways

That's the landscape layout: the upper key rows move to the left of the screen and the number pad to the
right. Turn auto-rotate off in Android's quick settings to keep the upright faceplate.

## The picture looks soft or uneven

The calculator's 96 dots rarely divide evenly into a phone's pixels, so some columns are one pixel wider than
their neighbours. On a small or low-density display you may notice it. Try the Crisp screen style in the menu.

## Android won't install an update

Versions up to 0.7.2 were each signed with a different key, so Android won't replace one with a newer version. Uninstall
it, install the newest, and import your ROM again. From 0.7.3 on, updates install over each other.

## Sending a debug log

1. Double-tap the screen, open Settings and switch on "Debug log". (On a tablet held sideways, double-tap
   opens Settings straight away.)
2. Do the thing that goes wrong.
3. Open Settings again and choose "Send the debug log".

The file lists the app version, your device model and Android version, the size and density of its screen, the
calculator model and OS version, your settings, and recent events. It does not contain your ROM or the calculator's memory.
