// Graphti core: C API over the vendored Wabbitemu emulator. See graphti_core.h.
#include "stdafx.h"
#include "calc.h"
#include "lcd.h"
#include "keys.h"
#include "savestate.h"
#include "SendFile.h"
#include "graphti_core.h"
#include "demo_rom.h"

static LPCALC g_calc = NULL;

static LCD_t *mono_lcd(void) {
	if (g_calc == NULL || g_calc->cpu.pio.lcd == NULL) return NULL;
	if (g_calc->model >= TI_84PCSE) return NULL;
	return (LCD_t *) g_calc->cpu.pio.lcd;
}

extern "C" {

int gt_open(const char *path) {
	gt_close();
	LPCALC calc = calc_slot_new();
	if (calc == NULL) return 1;
	if (!rom_load(calc, path)) {
		calc_slot_free(calc);
		return 2;
	}
	if (calc->model >= TI_84PCSE || calc->cpu.pio.lcd == NULL) {   // colour models are not supported yet
		calc_slot_free(calc);
		return 3;
	}
	calc->running = TRUE;
	calc->speed = 100;
	g_calc = calc;
	return 0;
}

void gt_close(void) {
	if (g_calc != NULL) {
		calc_slot_free(g_calc);
		g_calc = NULL;
	}
}

int gt_is_open(void) { return g_calc != NULL; }

const char *gt_model(void) {
	if (g_calc == NULL) return "";
	switch (g_calc->model) {
		case TI_73: return "TI-73";
		case TI_81: return "TI-81";
		case TI_82: return "TI-82";
		case TI_83: return "TI-83";
		case TI_83P: return "TI-83 Plus";
		case TI_83PSE: return "TI-83 Plus Silver Edition";
		case TI_84P: return "TI-84 Plus";
		case TI_84PSE: return "TI-84 Plus Silver Edition";
		case TI_85: return "TI-85";
		case TI_86: return "TI-86";
		default: return "Unknown";
	}
}

const char *gt_os_version(void) { return g_calc ? g_calc->rom_version : ""; }

void gt_turn_on(void) {
	if (g_calc == NULL) return;
	calc_turn_on(g_calc);
}

void gt_run_micros(int64_t micros) {
	if (g_calc == NULL || micros <= 0) return;
	// The clock speed can change while running (6 or 15 MHz), so run in short slices.
	while (micros > 0) {
		int64_t slice = micros > 2000 ? 2000 : micros;
		int64_t tstates = (int64_t) g_calc->cpu.timer_c->freq * slice / 1000000;
		if (tstates < 1) tstates = 1;
		calc_run_tstates(g_calc, (time_t) tstates);
		micros -= slice;
	}
}

int gt_is_idle(void) { return g_calc != NULL && g_calc->cpu.halt ? 1 : 0; }

double gt_elapsed(void) { return g_calc ? g_calc->timer_c.elapsed : 0.0; }

void gt_key(int group, int bit, int down) {
	if (g_calc == NULL || group < 0 || group > 7 || bit < 0 || bit > 7) return;
	if (down) keypad_press(&g_calc->cpu, group, bit);
	else keypad_release(&g_calc->cpu, group, bit);
}

void gt_key_on(int down) { gt_key(KEYGROUP_ON, KEYBIT_ON, down); }

int gt_lcd_gray(uint8_t *out) {
	LCD_t *lcd = mono_lcd();
	if (lcd == NULL) { memset(out, 0, GT_LCD_W * GT_LCD_H); return 0; }
	uint8_t *img = lcd->base.image(&lcd->base);
	if (img == NULL) { memset(out, 0, GT_LCD_W * GT_LCD_H); return 0; }
	for (int row = 0; row < GT_LCD_H; row++)
		memcpy(out + row * GT_LCD_W, img + row * LCD_WIDTH, GT_LCD_W);
	free(img);
	return lcd->base.active ? 1 : 0;
}

int gt_lcd_mono(uint8_t *out) {
	LCD_t *lcd = mono_lcd();
	if (lcd == NULL || !lcd->base.active) { memset(out, 0, GT_LCD_W * GT_LCD_H); return 0; }
	for (int row = 0; row < GT_LCD_H; row++)
		for (int col = 0; col < GT_LCD_W; col++)
			out[row * GT_LCD_W + col] = (lcd->display[row * LCD_MEM_WIDTH + (col >> 3)] >> (7 - (col & 7))) & 1;
	return 1;
}

int gt_lcd_contrast(void) {
	LCD_t *lcd = mono_lcd();
	return lcd ? (int) lcd->base.contrast : 0;
}

uint8_t gt_peek(uint16_t addr) { return g_calc ? mem_read(&g_calc->mem_c, addr) : 0; }

void gt_poke(uint16_t addr, uint8_t value) {
	if (g_calc == NULL) return;
	// Write straight into the mapped page: this is the host editing RAM, not the Z80 writing.
	bank_state_t *bank = &g_calc->mem_c.banks[mc_bank(addr)];
	if (!bank->ram) return;
	bank->addr[mc_base(addr)] = value;
}

void gt_peek_block(uint16_t addr, uint8_t *out, int len) {
	for (int i = 0; i < len; i++) out[i] = gt_peek((uint16_t) (addr + i));
}

int gt_save_state(const char *path) {
	if (g_calc == NULL) return 1;
	SAVESTATE_t *save = SaveSlot(g_calc, "Graphti", "");
	if (save == NULL) return 2;
	WriteSave(path, save, 0);
	FreeSave(save);
	return 0;
}

int gt_load_state(const char *path) {
	// A saved state carries its ROM, so loading one is the same as opening it.
	return gt_open(path);
}

int gt_send_file(const char *path) {
	if (g_calc == NULL) return -1;
	return (int) SendFile(g_calc, path, SEND_CUR);
}

int gt_write_demo_rom(const char *path) {
	FILE *f = fopen(path, "wb");
	if (f == NULL) return 1;
	const size_t page = 0x4000, pages = 64;
	uint8_t *buf = (uint8_t *) malloc(page);
	if (buf == NULL) { fclose(f); return 2; }
	int err = 0;
	for (size_t p = 0; p < pages && !err; p++) {
		memset(buf, 0xFF, page);
		if (p == 0 || p == pages - 1) memcpy(buf, GT_DEMO_ROM, GT_DEMO_ROM_LEN);  // page 0 and the boot page
		if (fwrite(buf, 1, page, f) != page) err = 3;
	}
	free(buf);
	fclose(f);
	return err;
}

}  // extern "C"
