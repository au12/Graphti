// Small pieces of Wabbitemu's desktop app that the core refers to but Graphti does not use.
#include "stdafx.h"
#include "calc.h"
#include "gif.h"

// GIF recording lives in Wabbitemu's desktop UI; the core only checks these.
int gif_write_state = GIF_IDLE;
TCHAR screenshot_file_name[512] = { 0 };
