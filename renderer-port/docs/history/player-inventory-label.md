# Player inventory crafting label

Minecraft 26.3's `AbstractContainerScreen.extractContents` translates the
GUI pose to the panel origin and calls `InventoryScreen.extractLabels`
before submitting slots. The inventory screen submits the localized
`container.crafting` title as dark gray text with no shadow.

Radiant's `GuiInventory` feeds that text into the existing Vulkan
`extractLabels` hook with its 1.8.9 panel-relative coordinates `(86, 16)`
and color `0x404040`. The glyphs enter the screen label batch after the
background and before slot content and carried items. The hook also runs
the OpenGL font draw with the same text and parameters.

## Same-frame comparisons

The 743×481 fixture opens and closes the survival inventory with a centered
player preview, shader packs off, antialiasing off, and anisotropic filtering
off. It measures the pixels changed by the glyph draw in the main OpenGL
window and the OpenGL comparison reference, checks they fall within the
expected label bounds, and compares those pixels with the completed Vulkan
frame. The full frame comparison also checks every RGB pixel.

At `a50fafaf`, fixture `run-oy6rxj38` matched all 331 populated frames
with zero differing RGB pixels and zero Vulkan validation errors. The
eight glyphs changed 364 pixels in each of the 170 visible label samples.

| Configuration | Exact populated frames | Visible label samples |
| --- | ---: | ---: |
| Display lists | 80/80 | 43 |
| Display lists with render regions | 85/85 | 40 |
| VBOs | 89/89 | 43 |
| VBOs with render regions | 77/77 | 44 |

Production `check.py` at `a50fafaf` matched 90/90 populated frames before
the fixture (`run-_pr6xb4i`) and 106/106 after rebuilding production classes
(`run-kk7ut4sm`). Both runs covered all four configurations with zero
differing RGB pixels and zero Vulkan validation errors.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/player-inventory-label.init.gradle --seconds 8
python renderer-port/local/parity/fixtures/verify-player-inventory-label.py renderer-port/local/parity/runs/run-oy6rxj38
python renderer-port/tools/check.py
```
