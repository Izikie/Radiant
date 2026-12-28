# In-game chest screen

Minecraft 26.3's `ContainerScreen` submits two textured GUI blits for the chest and player
inventory panels. Radiant uses the same layout with the 1.8.9 `generic_54.png` texture
and chest row count. The shared container extraction submits the inventory labels, slots,
highlights, carried items and tooltips.

The 743×481 fixed-yaw fixture opened a custom-named single chest and a double chest through
the player chest-screen entry point. For each size it exercised an empty inventory, a tooltip
and highlight on the last chest slot, a carried stack overlapping a chest item, and a two-slot
drag-split preview. It verified the submitted layers and item models and compared the changed
pixels with the main OpenGL framebuffer.

At `89489a3f` the fixture matched 137/137 populated frames across display lists and VBOs,
each with render regions on and off. These included 32 single-chest and 32 double-chest frames.
The run reported zero differing RGB pixels and zero Vulkan validation errors (`run-hcc8zfnt`).

Production `check.py` at `89489a3f` matched 103/103 populated frames across all four configurations
after the fixture rebuild, with zero differing RGB pixels and zero Vulkan validation errors
(`run-199ig6yl`).

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/chest-screen.init.gradle --seconds 3
python renderer-port/local/parity/fixtures/verify-chest-screen.py renderer-port/local/parity/runs/run-hcc8zfnt
```
