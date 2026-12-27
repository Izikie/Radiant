# In-game crafting table screen

Minecraft 26.3's `CraftingScreen` submits the crafting table panel as a textured GUI blit.
Radiant uses that extraction with the 1.8.9 panel texture, centered position and localized
labels. The title starts 28 pixels from the left in 1.8.9. The shared container extraction
submits the crafting grid, result, player inventory, highlights, carried items and tooltips.
The 1.8.9 workbench menu supplies the recipe result and slot contents.

The 743×481 fixed-yaw fixture opened the screen through the player interaction entry point.
It exercised an empty table, a populated grid that produces four sticks, a result tooltip and
highlight, a carried stack overlapping a grid item, and a two-slot drag-split preview. It checked
the submitted layers and item models and compared the changed pixels with the main OpenGL framebuffer.
At `ba95264d` it matched 137/137 populated frames across all four configurations, including 40
with the table visible, with zero differing RGB pixels and zero Vulkan validation errors
(`run-ehp20r9c`).

Production `check.py` at `ba95264d` matched 105/105 populated frames after the fixture rebuild
across all four configurations with zero differing RGB pixels and zero Vulkan validation errors
(`run-l5sosygm`).

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/crafting-table.init.gradle --seconds 3
python renderer-port/local/parity/fixtures/verify-crafting-table.py renderer-port/local/parity/runs/run-ehp20r9c
```
