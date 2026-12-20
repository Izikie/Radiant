# Creative inventory active effects

Minecraft 26.3's `CreativeModeInventoryScreen.extractRenderState` calls
`EffectsInInventory` to submit the background, icon and text for each visible
effect. Radiant extracts the existing sprites and shadowed glyphs into the
Vulkan GUI renderer. The legacy data supplies the left-side position, fixed
140×32 background, active-effect iteration order, row spacing, optional status
icon, localized name and duration. The panel uses the same sprite for ambient
and non-ambient effects and adds Roman numerals for amplifiers 1 through 3.

Radiant draws the panel after the slot tooltip and before the tab and
destroy-slot tooltips. The item atlas blits write depth for creative screen
items while the panel is present. The panel tests that depth so the carried
item's model and the part of its count over the model stay visible. The panel
can cover the part of the count outside the model. The existing GUI pass clears
depth before composing the screen in these frames, matching the OpenGL screen
depth clear.

## Same-frame comparisons

The 1001×481 fixture centers the player preview and samples the Building Blocks
and Survival Inventory tabs with zero, one, five and seven effects. It includes
ambient effects, amplifier labels, Saturation without a status icon and a
stack of 16 apples over the seven-row panel. The verifier counts background
and icon sprites and glyphs per row and checks that the panel changes the
OpenGL image. It also compares those changes with the main OpenGL framebuffer.
Shader packs, antialiasing and anisotropic filtering are off.

In the first fixture at `476efce1`, all 24 overlap samples differed by 464
pixels within the apple and its count, with all other populated frames exact
(`run-x3l4f9sj`, 216/240). Putting the whole carried item above the panel at
`7b33e2b2` left 100 differing pixels per overlap sample in the count
(`run-i4hhp05h`, display lists, 50/56). Preserving the model's depth restores
the original occlusion.

At `b14758d5`, `run-zxshlkut` matched all 266 populated frames with zero
differing RGB pixels and zero Vulkan validation errors. The panel appeared
in 106 samples. All panel changes in the OpenGL comparison framebuffer matched
the main OpenGL framebuffer.

| Configuration | Exact populated frames | No effects | One effect | Five effects | Seven effects | Seven with carried stack |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Display lists | 62/62 | 7 | 7 | 7 | 6 | 6 |
| Display lists with render regions | 71/71 | 7 | 7 | 7 | 7 | 6 |
| VBOs | 61/61 | 7 | 7 | 7 | 6 | 6 |
| VBOs with render regions | 72/72 | 7 | 7 | 7 | 7 | 6 |

Production `check.py` at `b14758d5` matched 94/94 populated frames before the
fixture (`run-i5h0sapx`) and 109/109 after rebuilding production classes
(`run-zpfnlei0`). Both runs covered all four configurations with zero
differing RGB pixels and zero Vulkan validation errors.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/creative-effects.init.gradle --seconds 8
python renderer-port/local/parity/fixtures/verify-creative-effects.py renderer-port/local/parity/runs/run-zxshlkut
python renderer-port/tools/check.py
```
