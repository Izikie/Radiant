# Player inventory background

Minecraft 26.3's `InventoryScreen.extractBackground` runs the screen
background extraction, blits the inventory panel through `GUI_TEXTURED`,
and submits the mouse-following player as a GUI entity. Radiant draws the
world-screen gradient and then submits the legacy `inventory.png` panel
to the screen-background stratum. The player preview uses the existing
picture-in-picture color and depth targets and composites over the panel.

Radiant supplies the 176×166 source rectangle, the preview anchor at
`left + 51, top + 75`, and the scale of 30 from its OpenGL inventory.
The existing preview helper supplies the model, equipment, lighting and
pose using the previous draw's mouse coordinates. The preview retains the
projected bounds used by the creative inventory pass so equipment can
extend past the backdrop.

## Same-frame comparisons

The 743×481 fixture opens and closes the real survival inventory in the
benchmark world. It samples a centered pose and two opposing yaw and pitch
poses. For each open sample, it checks that the panel changes pixels only
inside its scaled rectangle, the preview adds visible pixels, and each
layer agrees with the main OpenGL draw where it changes pixels. The suite
also compares the resulting Vulkan image against the same-frame OpenGL
reference. Shader packs, antialiasing and anisotropic filtering are off.

At `e64f8e3b`, runs `run-7bl0vuxt` and `run-l80u3cys` matched 626/629
populated frames, including 328/331 with the panel and preview visible.
All four configurations had exact samples for each of the three poses.
Both runs reported zero Vulkan validation errors.

| Configuration | Exact populated frames | Exact open inventory frames |
| --- | ---: | ---: |
| Display lists | 159/160 | 82/83 |
| Display lists with render regions | 159/159 | 82/82 |
| VBOs | 161/162 | 82/83 |
| VBOs with render regions | 147/148 | 82/83 |

Each differing frame had one pixel inside the player preview at mouse
offsets `(-120, -85)`. In the first run, VBO sample 84 differed at
`(313, 181)`, with OpenGL RGB `(199, 182, 160)` and Vulkan RGB
`(86, 74, 59)`. VBO render-regions sample 109 differed at `(320, 155)`,
with OpenGL RGB `(99, 100, 72)` and Vulkan RGB `(166, 147, 123)`.
The latter difference recurred in display-list sample 108 of the second
run at the same coordinate and RGB values. The preview discrepancy remains
open. The panel and preview each agreed with the main OpenGL draw at their
submission points for all sampled open frames.

Production `check.py` at `e64f8e3b` matched 93/93 populated frames before the
fixture (`run-3aw80tk5`) and 98/98 after rebuilding production classes
(`run-p0wo2v_4`). Both runs covered all four configurations with zero
differing RGB pixels and zero Vulkan validation errors.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/player-inventory-background.init.gradle --seconds 8
python renderer-port/local/parity/fixtures/verify-player-inventory-background.py renderer-port/local/parity/runs/run-7bl0vuxt vbo:84:1 vbo-regions:109:1
python renderer-port/local/parity/fixtures/verify-player-inventory-background.py renderer-port/local/parity/runs/run-l80u3cys list:108:1
python renderer-port/tools/check.py
```
