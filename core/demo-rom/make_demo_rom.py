#!/usr/bin/env python3
"""Builds Graphti's demo ROM program and writes it as a C header.

The demo ROM is an original Z80 program with no Texas Instruments code. It runs
on the emulated TI-84 Plus hardware, shows a title, and draws one box per key of
the keypad matrix that fills in while the key is held. The app offers it when no
calculator ROM has been imported, and the tests boot it.

Run:  python3 make_demo_rom.py > ../src/demo_rom.h
"""
import sys

GLYPHS = {
 'G': [".###.","#...#","#....","#.###","#...#","#...#",".####"],
 'R': ["####.","#...#","#...#","####.","#.#..","#..#.","#...#"],
 'A': [".###.","#...#","#...#","#####","#...#","#...#","#...#"],
 'P': ["####.","#...#","#...#","####.","#....","#....","#...."],
 'H': ["#...#","#...#","#...#","#####","#...#","#...#","#...#"],
 'T': ["#####","..#..","..#..","..#..","..#..","..#..","..#.."],
 'I': [".###.","..#..","..#..","..#..","..#..","..#..",".###."],
 'K': ["#...#","#..#.","#.#..","##...","#.#..","#..#.","#...#"],
 'E': ["#####","#....","#....","####.","#....","#....","#####"],
 'Y': ["#...#","#...#",".#.#.","..#..","..#..","..#..","..#.."],
 'S': [".####","#....","#....",".###.","....#","....#","####."],
 ' ': ["....."] * 7,
}

def title_bitmap(text):
    assert len(text) == 16
    rows = [[0] * 96 for _ in range(9)]
    for i, ch in enumerate(text):
        for r, line in enumerate(GLYPHS[ch]):
            for c, bit in enumerate(line):
                if bit == '#': rows[r + 1][i * 6 + c] = 1
    out = []
    for row in rows:
        for b in range(12):
            v = 0
            for k in range(8): v = (v << 1) | row[b * 8 + k]
            out.append(v)
    return out

class Asm:
    def __init__(self): self.b = []; self.labels = {}; self.fix = []
    def label(self, n): self.labels[n] = len(self.b)
    def db(self, *v): self.b += [x & 0xFF for x in v]
    def dw(self, v): self.db(v, v >> 8)
    def abs16(self, op, name): self.db(*op); self.fix.append(('abs', len(self.b), name)); self.db(0, 0)
    def rel(self, op, name): self.db(op); self.fix.append(('rel', len(self.b), name)); self.db(0)
    def link(self):
        for kind, at, name in self.fix:
            t = self.labels[name]
            if kind == 'abs': self.b[at] = t & 0xFF; self.b[at + 1] = t >> 8
            else:
                d = t - (at + 1); assert -128 <= d <= 127, name; self.b[at] = d & 0xFF
        return self.b

BUF = 0xC000
a = Asm()
a.db(0xF3)                                  # di
a.db(0x31); a.dw(0xFFF0)                    # ld sp,FFF0h
a.db(0x3E, 0x81, 0xD3, 0x07)                # ld a,81h / out (7),a   RAM page 1 at 8000h, as the OS maps it
for cmd in (0x01, 0x07, 0x03, 0xEC):        # 8-bit, column auto-increment, display on, contrast
    a.db(0x3E, cmd); a.abs16([0xCD], 'lcdcmd')
a.label('main')
a.db(0x21); a.dw(BUF); a.db(0x11); a.dw(BUF + 1); a.db(0x01); a.dw(767); a.db(0x36, 0x00); a.db(0xED, 0xB0)   # clear buffer
a.abs16([0x21], 'title'); a.db(0x11); a.dw(BUF); a.db(0x01); a.dw(108); a.db(0xED, 0xB0)                      # copy title
a.abs16([0xDD, 0x21], 'rows')               # ld ix,rows
a.db(0x16, 7)                               # ld d,7      groups left
a.db(0x1E, 0xFE)                            # ld e,FEh    group select mask
a.label('grp')
a.db(0x3E, 0xFF, 0xD3, 0x01)                # ld a,FFh / out (1),a   reset keypad
a.db(0x7B, 0xD3, 0x01)                      # ld a,e   / out (1),a   select group
a.db(0x00, 0x00)                            # nop, nop
a.db(0xDB, 0x01)                            # in a,(1)
a.db(0x2F, 0x4F)                            # cpl / ld c,a           1 = pressed
a.db(0xDD, 0x6E, 0x00, 0xDD, 0x66, 0x01)    # ld l,(ix+0) / ld h,(ix+1)
a.db(0xDD, 0x23, 0xDD, 0x23)                # inc ix / inc ix
a.db(0x06, 8)                               # ld b,8
a.label('bit')
a.db(0xE5, 0xD5)                            # push hl / push de
a.db(0x11); a.dw(12)                        # ld de,12
a.db(0x36, 0x7E, 0x19)                      # ld (hl),7Eh / add hl,de   top edge
a.db(0xCB, 0x11)                            # rl c                      carry = this key
a.db(0x3E, 0x42)                            # ld a,42h                  hollow
a.rel(0x30, 'hollow')                       # jr nc,hollow
a.db(0x3E, 0x7E)                            # ld a,7Eh                  filled
a.label('hollow')
for _ in range(5): a.db(0x77, 0x19)         # ld (hl),a / add hl,de
a.db(0x36, 0x7E)                            # ld (hl),7Eh               bottom edge
a.db(0xD1, 0xE1, 0x23)                      # pop de / pop hl / inc hl
a.rel(0x10, 'bit')                          # djnz bit
a.db(0xCB, 0x03)                            # rlc e
a.db(0x15)                                  # dec d
a.rel(0x20, 'grp')                          # jr nz,grp
a.db(0x21); a.dw(BUF)                       # ld hl,BUF
a.db(0x0E, 0x00)                            # ld c,0
a.label('row')
a.db(0x79, 0xF6, 0x80); a.abs16([0xCD], 'lcdcmd')   # ld a,c / or 80h / call lcdcmd    set row
a.db(0x3E, 0x20); a.abs16([0xCD], 'lcdcmd')         # ld a,20h / call lcdcmd           column 0
a.db(0x06, 12)                              # ld b,12
a.label('col')
a.db(0x7E, 0x23); a.abs16([0xCD], 'lcddata')        # ld a,(hl) / inc hl / call lcddata
a.rel(0x10, 'col')                          # djnz col
a.db(0x0C, 0x79, 0xFE, 64)                  # inc c / ld a,c / cp 64
a.rel(0x20, 'row')                          # jr nz,row
a.abs16([0xC3], 'main')                     # jp main
a.label('lcdcmd')
a.db(0xD3, 0x10); a.rel(0x18, 'delay')      # out (10h),a / jr delay
a.label('lcddata')
a.db(0xD3, 0x11)                            # out (11h),a
a.label('delay')
a.db(0xE3, 0xE3, 0xE3, 0xE3, 0xC9)          # ex (sp),hl x4 / ret
a.label('rows')
for g in range(7): a.dw(BUF + (11 + g * 7) * 12 + 2)
a.label('title')
a.db(*title_bitmap("GRAPHTI KEY TEST"))
code = a.link()

print("/* Generated by core/demo-rom/make_demo_rom.py. Do not edit by hand. */")
print("#ifndef GT_DEMO_ROM_H\n#define GT_DEMO_ROM_H")
print(f"#define GT_DEMO_ROM_LEN {len(code)}")
print("static const unsigned char GT_DEMO_ROM[GT_DEMO_ROM_LEN] = {")
for i in range(0, len(code), 16):
    print("\t" + ", ".join(f"0x{v:02X}" for v in code[i:i + 16]) + ",")
print("};\n#endif")
print(f"demo rom: {len(code)} bytes", file=sys.stderr)
