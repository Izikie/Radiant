# Creative inventory slot contents

Minecraft 26.3's `AbstractContainerScreen.extractSlot` emits an empty
slot sprite or an item model and its decorations. A quick-craft preview
adds a translucent fill before the model. `GuiRenderer` prepares the
models in the GUI item atlas and blits them in the GUI layer.

Radiant extracts slots from the creative screen after the panel and
player preview. The 1.8.9 slot logic supplies the block-atlas armor
sprites, quick-craft stacks and fill, item models, and decoration data.
The GUI uses the container translation for sprites, glyphs and fills.
It keeps the stack count and durability bar in the legacy draw order
when they overlap.

In `run-36xc_r4f`, the first mismatching frame in each configuration
had 202 differing RGB pixels inside the red stained-glass icon at
`x=304–331, y=213–239`. The maximum channel error was one. The GUI
item atlas stores straight alpha for models whose visible quads have
disjoint interiors. The projected face test uses the device's subpixel
precision and the atlas's quad diagonal. Straight alpha in RGBA8 reduced
the difference to 114 pixels per affected frame in `run-oh1cf2om`.
The straight-alpha attachment uses RGBA32 float to preserve the fragment
color through the nearest-sampled blit. The existing RGBA8 attachment
continues to composite overlapping quads and multi-draw models.

## Same-frame comparisons

The 743×481 fixture cycles through Building Blocks, Decorations,
Inventory and Inventory with a two-slot quick craft. It measures the OpenGL
pixels changed by each empty armor sprite, the catalog and inventory
models, the quick-craft fills, the stack counts and the durability bars.
The inventory includes a stack of apples, an enchanted damaged diamond
sword, a chest, red stained glass and a damaged bow with a stack count.
Shader packs, antialiasing and anisotropic filtering are off.

With the regular mouse-following preview, `run-5h7746o2` matched
281/282 populated frames at `5d467a8d`. Display-list render-regions
sample 76 differed at `(279, 166)` and `(279, 171)` inside the player
preview. Both pixels were outside the slot content. All four runs
reported zero Vulkan validation errors.

With the preview centered, `run-93uxsl3n` at `5d467a8d` matched all 305
populated frames with zero differing RGB pixels and zero Vulkan validation
errors. Slot content visibly rendered in 155 frames.

| Configuration | Exact populated frames | Building Blocks | Decorations | Inventory | Quick craft |
| --- | ---: | ---: | ---: | ---: | ---: |
| Display lists | 86/86 | 10 | 10 | 10 | 9 |
| Display lists with render regions | 72/72 | 10 | 10 | 10 | 9 |
| VBOs | 75/75 | 10 | 10 | 10 | 9 |
| VBOs with render regions | 72/72 | 10 | 10 | 9 | 9 |

The production check before the fixtures matched 109/109 frames at
`5d467a8d` with zero differing RGB pixels and zero Vulkan validation
errors (`run-osq1ik8z`). The production rebuild after the fixtures
matched 98/98 frames at the same commit with zero differing RGB pixels
and zero Vulkan validation errors (`run-25oc12ra`). Both checks covered
all four configurations.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/creative-slots.init.gradle --seconds 8
python renderer-port/local/parity/fixtures/verify-creative-slots.py renderer-port/local/parity/runs/run-93uxsl3n
python renderer-port/tools/check.py
```
