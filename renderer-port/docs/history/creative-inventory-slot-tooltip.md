# Creative inventory slot item tooltips

Minecraft 26.3's `AbstractContainerScreen.extractTooltip` selects the hovered
slot's tooltip after extracting the carried item. `GuiGraphicsExtractor`
submits the deferred tooltip in its own GUI stratum, with the background and
frame before the text.

Radiant supplies the legacy hovered stack, tooltip text and positioning. The
slot item tooltip is eligible while the cursor stack is empty. Search Items
keeps the legacy category line and advanced item details. Radiant draws the
tooltip background and frame as nine colored quads through the GUI fill
pipeline, using both endpoint colors for the vertical border. The glyphs
follow in the same stratum, above the carried-item layer.

## Same-frame comparisons

The 743×481 fixture hovers an occupied Building Blocks slot with an empty
cursor, then repeats that hover with 16 apples on the cursor. It also hovers a
long-named item on Search Items with advanced tooltips enabled and hovers an
empty slot. The fixture checks that the basic tooltip opens right of the
pointer, the wide tooltip opens left of it, and both visible tooltips submit a
background and glyphs and change OpenGL pixels. It checks for zero tooltip
draws and zero changed tooltip pixels in both hidden cases. Shader packs,
antialiasing and anisotropic filtering are off.

At `b57832bf`, `run-p307b9l2` matched all 312 populated frames with zero
differing RGB pixels and zero Vulkan validation errors. Tooltips were visible
in 85 frames and suppressed by the carried stack in 42 frames.

| Configuration | Exact populated frames | Basic | Advanced | Carried stack | Empty slot |
| --- | ---: | ---: | ---: | ---: | ---: |
| Display lists | 75/75 | 10 | 10 | 10 | 10 |
| Display lists with render regions | 72/72 | 11 | 10 | 10 | 10 |
| VBOs | 88/88 | 11 | 11 | 11 | 11 |
| VBOs with render regions | 77/77 | 11 | 11 | 11 | 10 |

The production check before the fixture matched 97/97 populated frames
(`run-b4by08ki`). The production rebuild after the fixture matched 119/119
(`run-s1cz6alq`). Both ran at `b57832bf` across all four configurations with
zero differing RGB pixels and zero Vulkan validation errors.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/creative-slot-tooltip.init.gradle --seconds 8
python renderer-port/local/parity/fixtures/verify-creative-slot-tooltip.py renderer-port/local/parity/runs/run-p307b9l2
python renderer-port/tools/check.py
```
