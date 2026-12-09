# First-person hands, items and screen effects

**Current state.** At `d23d0bf8`, the hand pass draws first-person arm models, baked held items, built-in item
models and both glint layers through RenderPearl. The arm fixtures matched 141/141 plain and 135/135 held-map
frames across display lists and VBOs with render regions on and off. The empty right arm and both map arms
were each visible in 33 matched frames. At `1903fe02`, the plain and animated glint fixtures matched 146/146
and 301/301 populated frames, with both glint layers visible in 57 frames. The hand pass clears HUD depth,
and screen effects load that depth in a separate pass.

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

## RenderPearl held items and glint

In 26.3, `GameRenderer.render3dHud` clears HUD depth after level rendering.
`FirstPersonHandsAndItemsRenderer` submits the transformed `ItemStackRenderState` with the player's packed light.
Its baked layers submit quads to `ItemFeatureRenderer`, which selects a render type from the quad material and foil type.
Special item renderers submit their own geometry. `GameRenderer.renderItemInHand` dispatches the prepared features
into the existing color target and the cleared HUD depth, then screen effects use the same attachments.

Radiant's frame graph records the hand after the world, clears depth on the first HUD pass, and loads that depth
for the subsequent screen effects. Baked items and built-in models use RenderPearl's indexed item feature path.
It carries Radiant's captured light, alpha test, and culling state, including the depth-write toggle for translucent
held blocks. Front culling uses reversed indices with the same quad diagonal. Radiant retains the two legacy
glint draws, their animated texture coordinates, and source-color additive blending with an equal-depth test
and depth writes disabled. This reproduces 1.8.9's glint where 26.3 attaches foil to the item's material render type.

At `1903fe02`, production `check.py` matched 104/104 populated frames (`run-6t4p54a1`). The plain fixture matched
146/146 populated frames (`run-xaoad3e9`), including 98 frames with a visible held model. The iron sword, stone and
translucent ice were visible in each configuration. The fixture's 75 saved OpenGL and Vulkan PNG pairs matched in RGB.

The animated glint fixture matched 301/301 populated frames (`run-blb0r_74`), including 57 frames where both
glint draws changed the OpenGL reference. All 154 saved RGB pairs matched. The fixture used the production
glint timing and shaders. It measured visibility by reading the OpenGL reference around each held-item draw.

| Terrain configuration | Plain fixture | Animated glint fixture | Frames with both glint layers |
| --- | ---: | ---: | ---: |
| Display lists | 35/35 | 79/79 | 14 |
| Display lists with render regions | 40/40 | 74/74 | 14 |
| VBOs | 36/36 | 74/74 | 15 |
| VBOs with render regions | 35/35 | 74/74 | 14 |

Run the ignored `first-person-visibility.init.gradle` fixture with `--warmup 2 --seconds 1` for the plain
fixture. Set `RADIANT_HELD_FIXTURE=first-person-items` and use `--warmup 2 --seconds 3` for animated glint.
Shader packs, antialiasing and anisotropic filtering were off, and Vulkan validation reported zero errors.

The screen-effect regression matched 156/156 populated frames (`run-_w835q5x`). The opaque block changed visible
pixels in 47 frames, water in 48, and both fire quads in 48. This exercised both the screen-only depth clear
and the fire overlay over a held sword across all four configurations.

The full item-frame regression matched 131/131 populated frames (`run-_9uh8ney`). Its baked items share the
RenderPearl pipelines used by the hand. Both framed-sword glint layers were visible in every populated frame,
and all 68 saved RGB pairs matched.

The initial built-in fixture (`run-a_6fb8wk`) replayed the models into the main OpenGL framebuffer and omitted
them from the comparison image. The corrected fixture measures the chest and skull through the comparison
framebuffer's normal display-list replay. It matched 73/73 populated frames (`run-nkh_rwhp`), with the Ender Chest
and skeleton skull each visible in all four configurations. The models contributed pixels in 62 matched frames,
and all 38 saved RGB pairs matched. Run the ignored `first-person-built-in-visibility.init.gradle` fixture with
`RADIANT_HELD_FIXTURE=first-person-built-in` and `--warmup 2 --seconds 1`.

Production `check.py` matched 114/114 populated frames after rebuilding from the item-frame regression
(`run-7ydduxxh`) and 105/105 after rebuilding from the corrected built-in fixture (`run-klkn94mr`).
Both rebuilds ran at `1903fe02` with zero differing RGB pixels and zero Vulkan validation errors.

## RenderPearl arm models

In 26.3, `FirstPersonHandsAndItemsRenderer` poses the empty hand and the two map hands.
`AvatarRenderer.renderHand` sets sleeve visibility and submits the arm model part with the player's skin
and packed light. `OrderedSubmitNodeCollector.submitModelPart` wraps the part in a model submission, and
`ModelFeatureRenderer` prepares its geometry for `entityTranslucent` in the item-in-hand pass. That render
type uses alpha cutout and source-alpha blending.

At `d23d0bf8`, Radiant submits the arm and sleeve model parts through the existing RenderPearl living-model
path in the item-in-hand pass. The capture preserves the 1.8.9 pose and draw order and supplies the bound
skin, fixed-function lighting and alpha reference. It selects the unculled, unblended pipeline with LEQUAL
depth testing and depth writes to reproduce the legacy cutout state.

Run the ignored `first-person-arms.init.gradle` fixture with `--warmup 2 --seconds 1` for the plain
item scene. Set `RADIANT_ARM_FIXTURE=first-person-map` and use `--warmup 2 --seconds 2` for the
three held-map poses. The fixture measures pixels changed by the OpenGL arm model parts that remain
visible in the final comparison image. Both map arms contributed in the steep pose. The default skin's
sleeve draws contributed no visible pixels.

| Terrain configuration | Plain fixture | Empty right arm visible | Held-map fixture | Both map arms visible |
| --- | ---: | ---: | ---: | ---: |
| Display lists | 35/35 | 8 | 35/35 | 8 |
| Display lists with render regions | 35/35 | 8 | 35/35 | 8 |
| VBOs | 35/35 | 8 | 34/34 | 8 |
| VBOs with render regions | 36/36 | 9 | 31/31 | 9 |

The plain fixture matched 141/141 populated frames (`run-351xyi5z`), and the held-map fixture matched
135/135 (`run-wtme9sd6`). Independent PNG comparisons matched all 73 plain and 69 held-map RGB pairs.
Both fixtures ran with shader packs, antialiasing and anisotropic filtering off and reported zero
Vulkan validation errors.

The initial production `check.py` matched 105/105 populated frames (`run-dsqtsru4`). In display-list
sample 10, before terrain became visible, 774 arm pixels had a green channel one level below OpenGL.
The difference was confined to the rectangle from (626, 391) to (647, 441) in the 854 × 480 capture.
The production rebuild after the fixtures passed 107/107 populated frames at `d23d0bf8` (`run-a6m0em4k`).
The startup difference did not recur. The rerun reported zero differing RGB pixels and zero Vulkan
validation errors.
