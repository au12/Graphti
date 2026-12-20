# Wabbitemu core (vendored)

The emulator core of [Wabbitemu](https://github.com/sputt/wabbitemu) by Spencer Putt, Chris Shappell and
James Montelongo, under the MIT licence (`LICENSE.txt`). Taken from commit
`48c2dc0e6d1d87bb5cf9611efbeb0d048b19c422`.

Only the parts Graphti uses are here: `core/` (Z80), `hardware/` (calculator hardware and LCD),
`interface/calc.*` and `state.*`, and from `utilities/` the saved-state, variable and link-transfer code.
The Windows app, debugger and GIF/AVI recording are left out.

## Changes from upstream

Keep this list complete; it is what makes updating from upstream possible.

1. `stdafx.h`: in the Linux/Android branch, defined the SAL annotations (`_In_`, `_In_z_`, `_In_opt_`,
   `_Out_`, `_Inout_`, `_Out_opt_`), `__pragma(x)` and `_tprintf`, which the code uses outside the Windows build.
2. `utilities/savestate.cpp`: `#include` paths written with backslashes changed to plain file names.

Graphti's own code talks to the core only through `core/src/graphti_core.h`.
