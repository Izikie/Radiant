# Creative inventory carried item

Minecraft 26.3's `AbstractContainerScreen.extractCarriedItem` starts a new GUI
stratum after the container contents and submits the floating item model and
decorations before extracting tooltips. Radiant uses the existing GUI item
atlas and decoration pipelines in that stratum, above the slot highlights.

Radiant supplies the legacy cursor stack and draw coordinates. The regular
carried item is centered on the pointer. A touchscreen drag places the model
8 pixels higher and places the decorations another 8 pixels higher. A
right-button touchscreen drag displays half the stack, rounded up. When quick
crafting uses the whole stack, Radiant draws the model with a yellow `0` count.

## Same-frame comparisons

The 743×481 fixture samples cursor states with an empty hand, a single stone
block, 37 apples, a quick-craft remainder of zero and a right-button touchscreen
drag showing 10 from a stack of 19. The carried models overlap the highlighted
creative slot. The fixture checks model and decoration pixels in the OpenGL
reference and counts the shadowed glyphs submitted for the count. Shader packs,
antialiasing and anisotropic filtering are off.

At `565a7291`, `run-qj969chr` matched all 318 populated frames with zero
differing RGB pixels and zero Vulkan validation errors. The carried item
was visible in 130 frames, including 96 with a visible count.

| Configuration | Exact populated frames | Empty | Single | Count | Quick-craft zero | Touchscreen drag |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Display lists | 70/70 | 8 | 8 | 8 | 8 | 7 |
| Display lists with render regions | 76/76 | 9 | 9 | 8 | 8 | 8 |
| VBOs | 84/84 | 8 | 8 | 8 | 8 | 8 |
| VBOs with render regions | 88/88 | 9 | 9 | 9 | 8 | 8 |

The production check before the fixture matched 109/109 populated frames
(`run-896o4uih`). The production rebuild after the fixture matched 110/110
(`run-vmdj15jo`). Both ran at `565a7291` across all four configurations with
zero differing RGB pixels and zero Vulkan validation errors.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/creative-carried-item.init.gradle --seconds 8
python renderer-port/local/parity/fixtures/verify-creative-carried-item.py renderer-port/local/parity/runs/run-qj969chr
python renderer-port/tools/check.py
```
