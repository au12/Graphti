/* Graphti core: a small C API over the vendored Wabbitemu emulator.
 * One calculator at a time. All calls must come from one thread. */
#ifndef GRAPHTI_CORE_H
#define GRAPHTI_CORE_H
#include <stddef.h>
#include <stdint.h>
#ifdef __cplusplus
extern "C" {
#endif

#define GT_LCD_W 96
#define GT_LCD_H 64

/* Load a ROM image (or a saved state) from a file. Returns 0 on success. */
int gt_open(const char *path);
void gt_close(void);
int gt_is_open(void);
/* Model name ("TI-84 Plus", ...) and OS version string ("2.55MP"), or "". */
const char *gt_model(void);
const char *gt_os_version(void);

/* Press ON and let the calculator boot. */
void gt_turn_on(void);
/* Run the calculator for this much emulated time. */
void gt_run_micros(int64_t micros);
/* 1 while the CPU is halted waiting for a key or interrupt. */
int gt_is_idle(void);
/* Emulated seconds since the ROM was loaded. */
double gt_elapsed(void);

/* Keypad matrix. group 0-6, bit 0-7. The ON key is group 5, bit 0 with on=1. */
void gt_key(int group, int bit, int down);
void gt_key_on(int down);

/* Copy the screen. out holds GT_LCD_W*GT_LCD_H bytes, 0 (clear) to 255 (dark),
 * blended over recent frames so grey-scale tricks and ghosting show.
 * Returns 1 if the display is switched on. */
int gt_lcd_gray(uint8_t *out);
/* Copy the screen as plain on/off pixels (0 or 1), no blending. */
int gt_lcd_mono(uint8_t *out);
/* LCD contrast, 0 (lightest) to 39. */
int gt_lcd_contrast(void);

/* Read and write the Z80's 64 K address space as currently mapped. */
uint8_t gt_peek(uint16_t addr);
void gt_poke(uint16_t addr, uint8_t value);
void gt_peek_block(uint16_t addr, uint8_t *out, int len);

/* Save or restore the whole machine. Returns 0 on success. */
int gt_save_state(const char *path);
int gt_load_state(const char *path);

/* Send a calculator file (.8xp, .8xl, .8xk, ...) into the running machine.
 * Returns 0 on success, a link error code (1, 2 or 9 = the calculator didn't take it, 6 = its memory is
 * full, 8 = not a calculator file), or -2 if the file is a ROM, saved state or OS upgrade, never sent. */
int gt_send_file(const char *path);

/* Read the calculator's variable table. Returns how many variables there are, or -1 if the table
 * doesn't look valid (no OS running, or memory not as the OS keeps it). */
int gt_vars_read(void);
/* Name, type id, size in bytes and whether it is archived, for variable i of the last gt_vars_read. */
int gt_var_info(int i, char *name, int name_cap, int *type, int *size, int *archived);
/* Write variable i to a calculator file. Returns 0 on success. */
int gt_var_export(int i, const char *path);

/* Write the built-in demo ROM (1 MiB, an open key-test program, no TI code)
 * to a file. Returns 0 on success. */
int gt_write_demo_rom(const char *path);

#ifdef __cplusplus
}
#endif
#endif
