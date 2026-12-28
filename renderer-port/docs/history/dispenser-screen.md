# In-game dispenser and dropper screens

Minecraft 26.3 registers `DispenserScreen` for the generic 3×3 menu. It extracts one
textured blit for the centered 176×166 panel and uses the shared container extraction
for labels, slots, highlights, carried items and tooltips. Radiant routes both blocks
through `GuiDispenser` and uses the 1.8.9 panel texture and slot positions. The title
uses the 1.8.9 centering calculation, which places odd-width titles one pixel to the
right of the 26.3 calculation.

The 743×481 fixed-yaw fixture opened custom-named dispenser and dropper inventories
through the player chest-screen entry point. For each block it sampled the empty
panel, the last-slot tooltip and highlight, a carried stack overlapping the first
slot, and a two-slot drag split. It checked extracted layers and item counts and
compared changed screen pixels against the main OpenGL framebuffer.

At `2c246a16` the fixture matched 142/142 populated frames across display lists and
VBOs, each with render regions on and off. All 64 frames with either screen open
matched, including one dispenser frame with a benchmark visibility count of zero.
The run reported zero differing RGB pixels and zero Vulkan validation errors
(`run-na5rz47l`).

Production `check.py` at `2c246a16` matched 105/105 populated frames with zero
differing RGB pixels and zero Vulkan validation errors (`run-9_x8opb0`).
The production rebuild after the fixture matched 107/107, also with zero differing
RGB pixels and zero Vulkan validation errors (`run-uh92gx31`).

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/dispenser-screen.init.gradle --seconds 3
python renderer-port/local/parity/fixtures/verify-dispenser-screen.py renderer-port/local/parity/runs/run-na5rz47l
```
