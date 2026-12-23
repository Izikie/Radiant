# In-game Statistics

Minecraft 26.3's `StatsScreen` registers category tabs and a Done button
around the active statistics list. Rows extract text, item slots, models
and sortable column headers as GUI elements.

Radiant extracts the loading message or the active list, title, category
buttons and Done button after the in-world background. It supplies the
1.8.9 General, Blocks, Items and Mobs categories, including the original
statistics sprites and item lighting. The tiled list bands and edge fades
cover rows that extend past the viewport. Statistics tooltips are emitted
in the list's content layer so they retain their legacy position in the
draw order before the title and footer.

## Same-frame comparisons

The 743×481 fixed-yaw fixture opens Statistics from the pause menu. It
holds the stats-ready callback until it samples the loading screen, then
seeds statistics for each category. It checks the title and category
buttons, the General list before and after scrolling, the Blocks sort
arrow and column tooltip, the item models and tooltip in Items, scrolling
in Items and Mobs, and the Done hover state. It checks the screen against
the main OpenGL framebuffer on each sampled Statistics frame. Shader
packs, antialiasing and anisotropic filtering are off.

Production `check.py` at `300f450e` matched 95/95 populated frames
before the fixture (`run-5ozy1x8p`) and 52/52 after rebuilding production
classes (`run-1tppfa6y`). Both runs covered all four configurations with
zero differing RGB pixels and zero Vulkan validation errors.

Fixture `run-_xpkyv0j` matched 127/127 populated frames, including 61
with Statistics visible, with zero differing RGB pixels and zero Vulkan
validation errors.

| Configuration | Exact populated frames | Statistics visible |
| --- | ---: | ---: |
| Display lists | 33/33 | 15 |
| Display lists with render regions | 32/32 | 17 |
| VBOs | 33/33 | 15 |
| VBOs with render regions | 29/29 | 14 |

Run the fixture from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/statistics.init.gradle --seconds 5
python renderer-port/local/parity/fixtures/verify-statistics.py renderer-port/local/parity/runs/run-_xpkyv0j
python renderer-port/tools/check.py
```
