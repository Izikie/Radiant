# In-game hopper screen

Minecraft 26.3's `HopperScreen` submits one textured GUI blit for the centered 176×133 panel.
Radiant uses the same layout with the 1.8.9 hopper texture and slot positions. The shared
container extraction submits the inventory labels, slots, highlight, carried item and tooltip.

The 743×481 fixed-yaw fixture opened a custom-named five-slot hopper through the player
chest-screen entry point. It exercised an empty hopper, a tooltip and highlight on the last
hopper slot, a carried stack overlapping a hopper item, and a two-slot drag-split preview.
It verified the submitted layers and item models and compared the changed pixels with the
main OpenGL framebuffer.

At `11907e30` the fixture matched 117/117 populated frames, including 32 with the hopper visible,
across display lists and VBOs, each with render regions on and off. The run reported zero
differing RGB pixels and zero Vulkan validation errors (`run-p0_ovl7b`).

Production `check.py` at `11907e30` matched 103/103 populated frames across all four configurations,
with zero differing RGB pixels and zero Vulkan validation errors (`run-nbtjhnm2`).
The production rebuild after the fixture matched 102/102, also with zero differing RGB pixels
and zero Vulkan validation errors (`run-3646kgor`).

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/hopper-screen.init.gradle --seconds 3
python renderer-port/local/parity/fixtures/verify-hopper-screen.py renderer-port/local/parity/runs/run-p0_ovl7b
```
