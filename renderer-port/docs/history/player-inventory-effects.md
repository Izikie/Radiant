# Player inventory active effects

Minecraft 26.3's `InventoryScreen.extractRenderState` calls
`EffectsInInventory.extractRenderState` to submit a background, text and icon
for each visible effect. Both Radiant inventories now use the same effects
extraction through `InventoryEffectRenderer`. The survival inventory supplies
the legacy left-side layout, fixed 140×32 sprite, active-effect iteration order,
compressed spacing above five rows, optional status icon and shadowed name and
duration. Ambient and non-ambient effects share the background sprite.

Radiant's OpenGL path draws the panel after the container and its slot tooltip.
The shared Vulkan GUI stratum preserves that order, so the panel covers the
overlapping tooltip pixels. The item atlas writes depth for the carried model.
The panel tests that depth, preserving the model and the count where it covers
the model while obscuring the part of the count outside it.

## Same-frame comparisons

The 1001×481 survival inventory fixture holds the player preview facing forward
and samples zero, one, five and seven effects. It includes ambient effects,
amplifier labels, Saturation without a status icon, a stack of 16 apples over
the panel and a long crafting-result tooltip that opens to the left across the
panel. The verifier counts sprites and glyphs for the effect rows, checks for
changed pixels in the overlap with the carried count and the slot tooltip, and
compares the panel's changes with the main OpenGL framebuffer. Shader packs,
antialiasing and anisotropic filtering are off.

At `e8a9f1c0`, `run-zy3v_a9m` matched 245/246 populated frames with zero
Vulkan validation errors. All 112 frames with visible effects matched, including
20 with an overlapping carried stack and 20 with an overlapping slot tooltip.
The lone mismatch was VBO sample 56 with zero active effects. At `(442, 173)`,
OpenGL drew a sleeve pixel `(156, 140, 122)` and Vulkan showed the black preview
background `(0, 0, 0)`.

| Configuration | Exact populated frames | No effects | One effect | Five effects | Seven effects | Carried overlap | Tooltip overlap |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Display lists | 62/62 | 6 | 6 | 6 | 6 | 5 | 5 |
| Display lists with render regions | 61/61 | 6 | 6 | 6 | 6 | 5 | 5 |
| VBOs | 60/61 | 6 | 6 | 6 | 6 | 5 | 5 |
| VBOs with render regions | 62/62 | 6 | 6 | 6 | 6 | 5 | 5 |

The VBO rerun (`run-eqq67fqd`) matched all 60 populated frames, including
27 with visible effects and five of each overlap. It reported zero Vulkan
validation errors and the preview pixel difference did not recur.

Production `check.py` at `e8a9f1c0` matched 106/106 populated frames before the
fixture (`run-ih5263p7`) and 95/95 after rebuilding production classes
(`run-j0icnhps`). Both runs covered all four configurations with zero differing
RGB pixels and zero Vulkan validation errors.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/player-effects.init.gradle --seconds 8
python renderer-port/local/parity/fixtures/verify-player-effects.py renderer-port/local/parity/runs/run-zy3v_a9m
python renderer-port/tools/terrain_parity.py run --mode vbo --init-script renderer-port/local/parity/fixtures/player-effects.init.gradle --seconds 8
python renderer-port/local/parity/fixtures/verify-player-effects.py renderer-port/local/parity/runs/run-eqq67fqd --mode vbo
python renderer-port/tools/check.py
```
