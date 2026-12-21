# Player inventory carried item

Minecraft 26.3's `AbstractContainerScreen.extractCarriedItem` starts a GUI
stratum after the container contents and submits the floating item model and
decorations before extracting tooltips. The player inventory uses the same
stratum as creative inventory. The GUI item atlas and decoration pipelines
draw the cursor stack above the slot contents and hover highlight.

Radiant supplies the legacy stack and coordinates. The normal stack is
centered on the cursor. A touchscreen drag places the model 8 pixels higher
and the decorations another 8 pixels higher. A right-button touchscreen
drag displays half the stack, rounded up. A quick-craft remainder of zero
keeps the model visible with a yellow `0`.

## Same-frame comparisons

The 743×481 fixture holds the player preview facing forward and samples an
empty cursor, a single stone block, 37 apples, a zero quick-craft remainder,
a right-button touchscreen drag showing 10 from a stack of 19, and a damaged
iron pickaxe. It measures visible model and decoration pixels, checks the
count glyphs or durability bar draws, and compares the changed pixels with
the main OpenGL framebuffer. Shader packs, antialiasing and anisotropic
filtering are off.

At `34efd726`, fixture `run-cwapzvuy` matched all 299 populated frames with
zero differing RGB pixels and zero Vulkan validation errors. The cursor
stack was visible in 140 frames, including 112 with a count or durability
bar. The pixels changed by the carried draw matched the OpenGL main window
in all sampled cases.

| Configuration | Exact populated frames | Empty | Single | Count | Quick-craft zero | Touchscreen drag | Durability |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Display lists | 74/74 | 7 | 7 | 7 | 7 | 7 | 7 |
| Display lists with render regions | 75/75 | 8 | 7 | 7 | 7 | 7 | 7 |
| VBOs | 74/74 | 8 | 7 | 7 | 7 | 7 | 7 |
| VBOs with render regions | 76/76 | 8 | 7 | 7 | 7 | 7 | 7 |

The production check before the fixture matched 98/98 populated frames
(`run-bxgrf4bi`). The production rebuild after the fixture matched 112/112
(`run-4ev46mi9`). Both ran at `34efd726` across all four configurations
with zero differing RGB pixels and zero Vulkan validation errors.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/player-carried-item.init.gradle --seconds 8
python renderer-port/local/parity/fixtures/verify-player-carried-item.py renderer-port/local/parity/runs/run-cwapzvuy
python renderer-port/tools/check.py
```
