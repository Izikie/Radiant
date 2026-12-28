# In-game brewing stand screen

Minecraft 26.3's `BrewingStandScreen` extracts the panel, fuel bar, progress
arrow and bubbles in that order. Radiant's `GuiBrewingStand` submits the panel,
arrow and bubbles from the 1.8.9 texture and uses shared container extraction
for labels, slots, highlights, carried items and tooltips.

The 1.8.9 layout has no fuel bar. The progress arrow uses the legacy 400-tick
duration and keeps the top rows. The bubbles use the seven legacy animation
heights, keep the bottom rows and sit at x=65 within the panel. Title centering
uses the legacy integer rounding.

The 743×481 fixed-yaw fixture opens a custom-named brewing stand through the
player's chest-screen entry point. It samples an idle panel, partial progress
with a potion tooltip, the first brew tick with a carried stack, the zero-height
bubble phase during a two-slot drag split, and the final brew tick with full-height
bubbles. The verifier checks the submitted sprite crops, overlay layers and item
counts, and compares the screen pixels changed in the main OpenGL framebuffer
with the same-frame reference.

At `fd4bf458` the fixture matched 128/128 populated frames and all 40 frames
with the brewing stand visible. It covered display lists and VBOs, each with
render regions on and off, with zero differing RGB pixels and zero Vulkan
validation errors (`run-y_6uaqb_`).

Production `check.py` at `fd4bf458` matched 108/108 populated frames with zero
differing RGB pixels and zero Vulkan validation errors (`run-qi79zc2n`).
The production rebuild after the fixture matched 104/104, also with zero
differing RGB pixels and zero Vulkan validation errors (`run-ax58l1aa`).

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/brewing-stand-screen.init.gradle --seconds 3
python renderer-port/local/parity/fixtures/verify-brewing-stand-screen.py renderer-port/local/parity/runs/run-y_6uaqb_
```
