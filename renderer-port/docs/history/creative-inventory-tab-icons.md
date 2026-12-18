# Creative inventory tab icons

Minecraft 26.3's `CreativeModeInventoryScreen.extractTabButton` extracts
the tab sprite followed by the tab's item. `GuiRenderer` prepares the item
model in the GUI item atlas and submits a nearest-sampled blit in its layer.
Radiant uses the existing GUI item atlas and records each blit's position
among the screen background sprites. The unselected tabs and their icons
precede the panel, and the selected tab and its icon follow the scrollbar.
The legacy 28-pixel tab sprite places each icon six pixels from the left
edge and nine or seven pixels down on the top or bottom row, respectively.

The peony has a nearly opaque texel that differs after rounding in the
premultiplied RGBA8 atlas. In the initial production run (`run-ow1xck2a`),
four pixels at 2× GUI scale differed by one RGB level in each affected
frame. For an item with a single visible quad, the atlas now stores straight
alpha and applies the legacy source-alpha blend when it blits the item
over the tab. The back-face test uses the atlas's triangle indices and the
device's subpixel precision. Multiple visible quads and multiple item
draws continue to composite into the atlas using premultiplied alpha.

## Same-frame comparisons

At `3640a705`, the 743×481 fixture cycled through Building Blocks,
Decorations, Search with no results, and Inventory. It checked the sprite
and icon submission order, verified each icon's offset from its sprite,
and measured visible OpenGL pixels inside each 16×16 icon rectangle.
All 242 populated frames matched, including 107 with all 12 icons
visible, with zero differing RGB pixels and zero Vulkan validation
errors (`run-zk4sog_f`).

| Configuration | Exact populated frames | All 12 icons visible | Building Blocks | Decorations | Search | Inventory |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Display lists | 61/61 | 27 | 7 | 5 | 7 | 8 |
| Display lists with render regions | 59/59 | 27 | 7 | 6 | 7 | 7 |
| VBOs | 61/61 | 26 | 8 | 5 | 7 | 6 |
| VBOs with render regions | 61/61 | 27 | 7 | 5 | 7 | 8 |

Production `check.py` at `3640a705` matched 110/110 populated frames before
the fixtures (`run-ia4uxpfu`) and 103/103 after rebuilding production classes
(`run-sj57ie3a`). Both runs covered all four configurations with zero
differing RGB pixels and zero Vulkan validation errors.

The hotbar regression fixture at the same commit rendered nine icons in
all 348 samples across the four configurations (`run-rnt5yxz2`). Their
RGB regions matched in every sample, including 289 samples with the
pickup animation active. The full frame matched in 347 samples. At
sample 32 in display lists with render regions, 717 first-person hand
pixels differed by one green level. Vulkan reported zero validation
errors.

The runs used default assets with shader packs, antialiasing, and
anisotropic filtering off. Run the fixture and rebuild production classes
from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/creative-inventory-tab-icons.init.gradle --seconds 6
python renderer-port/local/parity/fixtures/verify-creative-inventory-tab-icons.py renderer-port/local/parity/runs/run-zk4sog_f
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/hotbar-items-tab-icon-regression.init.gradle --seconds 3
python renderer-port/tools/check.py
```
