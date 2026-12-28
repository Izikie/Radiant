# In-game furnace screen

Minecraft 26.3's `FurnaceScreen` supplies the panel and progress sprites to
`AbstractFurnaceScreen`, which extracts the panel, the flame when lit, and the
cook arrow in that order. Radiant's `GuiFurnace` submits those blits from the
1.8.9 furnace texture and uses the shared container extraction for labels,
slots, highlights, carried items and tooltips.

The panel, title, and slot positions use the 1.8.9 layout. The flame crops
upward using the legacy integer burn calculation and the 200-tick fallback for
an unset fuel duration. The arrow uses the legacy integer cook calculation plus
one column, including the first column at zero progress and the 25th at full
progress. The 1.8.9 screen has no recipe-book controls.

The 743×481 fixed-yaw fixture opens a custom-named furnace through the player
chest-screen entry point. It samples an idle panel, partial burn and cook
progress with an output tooltip, full progress with a carried stack, an unset
fuel duration during a two-slot drag split, and residual cook progress with the
flame out. The verifier checks the submitted sprite crops, overlay layers and
item counts, and compares the screen pixels changed in the main OpenGL
framebuffer with the same-frame reference.

At `6c6c0bf1` the fixture matched all 122 populated frames, including all 40
frames with the furnace visible. It covered display lists and VBOs, each with
render regions on and off, with zero differing RGB pixels and zero Vulkan
validation errors (`run-4jxym25q`).

Production `check.py` at `6c6c0bf1` matched 104/104 populated frames with zero
differing RGB pixels and zero Vulkan validation errors (`run-3g9uy6ao`).
The production rebuild after the fixture matched 107/107, also with zero
differing RGB pixels and zero Vulkan validation errors (`run-icpvp46e`).

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/furnace-screen.init.gradle --seconds 3
python renderer-port/local/parity/fixtures/verify-furnace-screen.py renderer-port/local/parity/runs/run-4jxym25q
```
