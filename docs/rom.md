# Getting a ROM

Graphti runs the calculator's own operating system. That software belongs to Texas Instruments, so
Graphti does not include it and will not download it. You make a ROM file from a calculator you own.

## What Texas Instruments says

TI's knowledge base (solution 11889) says the ROM is copyrighted, that an owner may keep a copy for
archive purposes, and that copies may not be distributed. Read it and make your own call; this page is not
legal advice. Do not share your ROM file, and do not use one you were given.

## Which calculators

TI-83 Plus, TI-83 Plus Silver Edition, TI-84 Plus and TI-84 Plus Silver Edition. Graphti works out the
model from the file's size.

| Model | ROM size |
|---|---|
| TI-83 Plus | 512 KB |
| TI-84 Plus | 1 MB |
| TI-83 Plus Silver Edition, TI-84 Plus Silver Edition | 2 MB |

## Making the file

You need the calculator, its USB cable and a computer. Two tools do the job:

- **TiLP** (Windows, macOS, Linux) has a ROM dumper that reads the whole ROM from the calculator.
- **rom8x** runs two small programs on the calculator that copy out its boot code, then joins that with the
  operating-system file for your model from TI's website.

Follow the instructions that come with the tool you choose. The result is one `.rom` file.

## Importing it

1. Copy the `.rom` file to your phone.
2. Open Graphti. On first run choose "Import a ROM file". Later, double-tap the screen and choose
   "Import a ROM file" in the menu.
3. Pick the file. Graphti copies it into its own private storage and starts the calculator.

The first start is a fresh calculator: memory is cleared, as after a full reset.

## If it is refused

"That file isn't a ROM Graphti can run" means the size does not match a supported model, or the file is
not a ROM. Check that it is a ROM image and not an operating-system update file (`.8xu`) on its own.
