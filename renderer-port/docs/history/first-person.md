# First-person hands, items and screen effects

**Current state.** Vulkan submits first-person hands, held items and maps after the world draws. At `1c0eb3b2`, opaque-block,
water and fire screen effects follow the hand and match same-frame Radiant OpenGL across display lists and VBOs with render
regions on and off. Each effect matched 48/48 populated frames (`run-qxxl5t5i`). The production check passed 113/113
populated frames at the same commit (`run-vuo_4kg8`).

- Hand and items (`aac3301f`, `a7312800`): both backends clear depth before the arm. Held items share the hand pass and
  use the captured culling and depth-write state.
- Held glint (`758c9f8a`, `3080ceea`): the coordinates start with the texture translation and accumulate in quad slot
  order, with the X product fused before Y. Other orders left one-level differences. 233/233 populated frames matched
  with frozen and live glint phases (`run-ge45xp3x`).
- Maps (`fa5a8fab`): both arms, paper background, map pixels and decorations draw in OpenGL order with the legacy
  premultiplied blend and preserved destination alpha. A map update invalidates its cached texture snapshot. 116/116
  populated frames matched (`run-g4oaenne`).
- Fixtures in the ignored `renderer-port/local/parity/fixtures/`: `first-person-plain` (`--warmup 2 --seconds 1`),
  `first-person-glint-x-first-sweep` (`--warmup 1 --seconds 3`) and `first-person-map` (`--warmup 2 --seconds 2`).
  Run with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/<name>.init.gradle`.
- Run IDs, capture directories and rejected experiments are in [the probe record](archive/first-person.md).

## Screen effects

Minecraft 26.3's `GameRenderer.render3dHud` clears HUD depth, draws the hand, then dispatches the custom textured geometry
from `ScreenEffectRenderer` into the same color and depth attachments. Radiant submits a separate screen-effect batch
after the hand, using the quads, projection, UVs and tint from `ItemRenderer.renderOverlays`. Block and fire sample the
live block atlas, and water uses the bound standalone texture with repeating UVs.

The Vulkan pipelines retain Radiant's fixed-function state for parity. Block overwrites color with the darkened sprite.
Block and water test against the hand depth and write depth. Water and fire blend RGB with source alpha and replace
destination alpha. Fire uses an always-pass depth test with writes disabled. The OpenGL reference clears depth at the
start of the first-person pass, including frames with a hidden HUD and no hand draw.

Same-frame RGB comparisons at `1c0eb3b2` on the Radeon RX 7900 XT used the ignored
`first-person-screen-effects.init.gradle` fixture with `--warmup 2 --seconds 2`. Shader packs, antialiasing and
anisotropic filtering were off, and Vulkan validation reported zero errors. The fixture placed the player beside an
opaque brick block with the HUD hidden, submerged the player's eyes in water, then set the player on fire with a
sword equipped. It measured pixels changed by each OpenGL draw in the same sample as the final comparison. Block and
water each changed all 409,920 pixels per sample. Both animated fire quads contributed in every fire sample.

| Terrain configuration | Opaque block | Water | Fire | All populated frames |
| --- | ---: | ---: | ---: | ---: |
| Display lists | 12/12 | 12/12 | 12/12 | 36/36 |
| Display lists with render regions | 12/12 | 12/12 | 12/12 | 40/40 |
| VBOs | 12/12 | 12/12 | 12/12 | 36/36 |
| VBOs with render regions | 12/12 | 12/12 | 12/12 | 36/36 |

All 75 saved overlay PNG pairs matched in RGB. Logs are in `renderer-port/local/parity/runs/run-qxxl5t5i/`.

`python renderer-port/tools/check.py` rebuilt the production client at `1c0eb3b2` and passed 113/113 populated frames
across the four configurations, with zero differing pixels, zero maximum channel error and zero Vulkan validation
errors. Logs are in `renderer-port/local/parity/runs/run-vuo_4kg8/`.

## Primed TNT checkpoint

At `2953da29`, I measured 58/58 exact same-frame RGB comparisons of the primed TNT pass across
display lists and VBOs with render regions on and off. Both fuse flashes and all four base
models contributed visible pixels in 57 samples. The production rebuild passed 113/113 populated
frames with zero differing pixels and zero Vulkan validation errors. The fixture and run details
are in [the primed TNT history](primed-tnt.md).
