// Host tests for the Graphti core. They boot the built-in demo ROM (no TI code).
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <string>
#include "graphti_core.h"

static int failures = 0;
#define CHECK(cond) do { if (!(cond)) { printf("FAIL %s:%d  %s\n", __FILE__, __LINE__, #cond); failures++; } } while (0)

static int count(const uint8_t *px) { int n = 0; for (int i = 0; i < GT_LCD_W * GT_LCD_H; i++) n += px[i] ? 1 : 0; return n; }
static void dump(const uint8_t *px) {
	for (int y = 0; y < GT_LCD_H; y += 2) { for (int x = 0; x < GT_LCD_W; x++) putchar(px[y * GT_LCD_W + x] ? '#' : '.'); putchar('\n'); }
}

int main(int argc, char **argv) {
	std::string dir = argc > 1 ? argv[1] : "/tmp";
	std::string rom = dir + "/graphti-demo.rom", state = dir + "/graphti-test.sav";
	uint8_t a[GT_LCD_W * GT_LCD_H], b[GT_LCD_W * GT_LCD_H], g[GT_LCD_W * GT_LCD_H];

	CHECK(gt_write_demo_rom(rom.c_str()) == 0);
	CHECK(gt_open("/nonexistent/file.rom") != 0);
	CHECK(!gt_is_open());
	CHECK(gt_open(rom.c_str()) == 0);
	CHECK(gt_is_open());
	CHECK(std::string(gt_model()) == "TI-84 Plus");

	gt_run_micros(300000);
	CHECK(gt_lcd_mono(a) == 1);
	int idle = count(a);
	if (argc > 2) dump(a);
	CHECK(idle > 500);                       // title plus 56 hollow key boxes
	CHECK(a[1 * GT_LCD_W + 1] == 1);          // top of the "G" in the title

	// hold one key: its box fills in
	gt_key(3, 2, 1);
	gt_run_micros(300000);
	gt_lcd_mono(b);
	CHECK(count(b) > idle);
	int x = 16 + (7 - 2) * 8 + 3, y = 11 + 3 * 7 + 3;   // middle of the box for group 3, bit 2
	CHECK(a[y * GT_LCD_W + x] == 0);
	CHECK(b[y * GT_LCD_W + x] == 1);
	CHECK(gt_lcd_gray(g) == 1);
	CHECK(g[y * GT_LCD_W + x] > g[0]);       // grey image: lit pixel darker than a clear one

	// save with the key held, release, then restore: the saved screen comes back
	CHECK(gt_save_state(state.c_str()) == 0);
	gt_key(3, 2, 0);
	gt_run_micros(300000);
	gt_lcd_mono(b);
	CHECK(count(b) == idle);
	CHECK(gt_load_state(state.c_str()) == 0);
	gt_lcd_mono(b);
	CHECK(b[y * GT_LCD_W + x] == 1);

	// memory access: the demo program keeps its frame buffer at C000h
	CHECK(gt_peek(0xC000 + 12) != 0 || gt_peek(0xC000 + 13) != 0);
	gt_poke(0xD000, 0x5A);
	CHECK(gt_peek(0xD000) == 0x5A);
	uint8_t blk[4]; gt_peek_block(0xD000, blk, 4);
	CHECK(blk[0] == 0x5A);
	gt_poke(0x0000, 0x12);                   // flash is not writable through poke
	CHECK(gt_peek(0x0000) == 0xF3);

	CHECK(gt_elapsed() > 0.5);
	gt_close();
	CHECK(!gt_is_open());
	printf(failures ? "%d FAILED\n" : "core tests passed\n", failures);
	return failures ? 1 : 0;
}
