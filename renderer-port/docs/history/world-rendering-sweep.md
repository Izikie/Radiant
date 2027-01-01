# World rendering sweep

## Current state

Production `check.py` at `5f692439` matched 140/140 populated frames across all four configurations
(`run-v8dxw6k8`). The entity and block-entity gallery matched 124/124 frames with ordinary poses and
124/124 with the hurt-state control. The three model fallback branches matched 112/112 frames.
The fishing fallback matched 47/47 frames at both widths with the extension disabled.
All these runs reported zero Vulkan validation errors.

The isolated F3 fallback matched 442/442 frames and the main hitbox fixture matched 144/144.
The selection-outline fixture matched all 55 populated frames and differed at four pixels on
one warmup frame. The corrected wide gizmo fallback matched 218/218 populated frames with line rasterization disabled.
The live player rerun matched 211/224 frames. A plain-sword control matched 224/225 and captured a separate
41-pixel player model difference. A frozen front F5 pose reproduced a one-level sword difference at (375, 196).
At that pixel, the first glint layer's interpolated U differed by one float step in a probe that also
sampled the texture. It put the two filtered blue samples on opposite sides of a rounding threshold.

The gallery and player fixtures copy the native OpenGL draw framebuffer at the end of the world pass and compare it
with Vulkan from the same frame. The gallery covers four groups of entity renders and one group of block entities.
The player fixture introduces a fake player through the integrated server's player-list, spawn, equipment, movement
and animation packets. It samples the remote player from first person and the local player from both F5 views.

## Entity attachments

Minecraft 26.3 submits mooshroom mushrooms, the iron golem's flower and the enderman's carried block through
`BlockModelRenderState`. At `3bf8e3dd`, Radiant submits its corresponding baked block quads through the existing
RenderPearl block model pipeline at each layer's legacy pose. At `7c43b6be`, the mooshroom's mirrored transform uses
the existing reversed quad indices to preserve OpenGL's front-face culling. The optional mooshroom texture follows
the existing model-part capture.

26.3's `ItemInHandLayer` submits the held item's render state after applying the arm pose. Its snow golem head
layer uses block model render state. At `df22e8fc` and `82cd5f1b`, Radiant submits its baked third-person held
items and headgear at the original layer location through the transformed item path, including depth-write state
and both foil layers. The snow golem pumpkin uses the original 1.8.9 item model.

The initial native-frame capture (`run-b70xx2v9`) showed the missing mushrooms, pumpkin and mob weapons. The
first rerun (`run-l6lymla_`) matched the weapons and pumpkin. It still showed incorrect visible mushroom faces,
which led to the winding correction.

At `7c43b6be`, the native-frame gallery (`run-zd52zm53`) matched 31/31 populated frames in each configuration,
124/124 overall, with zero Vulkan validation errors. It included the mooshroom, raised golem flower, enderman
carried block, snow golem pumpkin, and held weapons, alongside the other gallery entities. The block-entity phase
included chests, enchanting table, sign, spawner, banner, skull, beacon, end portal and moving piston.
Production `check.py` (`run-nc569bca`) matched 102/102 populated frames with zero validation errors.

A separate hurt-state probe (`run-m9helvqq`) reproduced missing damage tint on the mushrooms and pumpkin.
The paired captures bounded the differences to those attachments. At `5d225e88`, textured block and transformed
item submissions capture the current overlay color just as the living model submissions do.
The hurt-state rerun (`run-l6go664y`) matched 124/124 populated native frames with zero validation errors across
all four configurations. It held the two entities in their hurt state while the corresponding phases ran.

## Living-model fallback submissions

At `3168ed00`, `MODEL_BLEND`, `OPAQUE_MODEL` and `LIVING_TRANSLUCENT` submit through RenderPearl with
their existing model textures, per-draw uniforms and ordered quad data. The opaque branch preserves its
cull variants. Both source-alpha branches remain unculled, with depth writes enabled for `MODEL_BLEND`
and disabled for `LIVING_TRANSLUCENT`.

The forced-branch fixture uses the guest's posed base model in all three states. It records `OPAQUE_MODEL`
in the remote first-person phase, `MODEL_BLEND` in rear F5 and `LIVING_TRANSLUCENT` in front F5.
With plain weapons it matched 28/28 populated native-frame comparisons in each configuration, 112/112 overall
with zero Vulkan validation errors (`run-q6y2mv_l`).

## Local and remote players

The packet-spawned guest used the Steve skin, a gold helmet, iron boots and a diamond sword. The local player
used the Alex skin, a diamond helmet, gold boots and an iron sword. The fixture logged swings for both players,
both local F5 views, and the guest's name tag. The normal live-foil run (`run-g9ac5o5z`) matched 97/111 populated
frames. The other 14 frames had 18 differing pixels in total and a maximum channel difference of one.
All four configurations reported zero Vulkan validation errors.

The OpenGL feedback probe (`run-8c0b9zec`) measured 40,000 third-person glint texture coordinate components.
Accumulating X first for every slot matched 35,049 components. Changing the accumulation order in slots 1 and 2
matched all 40,000. At `648383b9`, third-person foil uses that slot order, which the item-frame path already uses.
The follow-up native capture (`run-62ske8sj`) matched 144/148 frames. Both render-region configurations
matched 37/37. With render regions off, display lists differed on 32 sleeve pixels during rear F5 warmup
and two sword pixels during front F5. VBOs differed on two sword pixels across two frames.
Every delta was one channel level, and all four configurations reported zero validation errors.

The live rerun (`run-vwupchl4`) reproduced one changed pixel in each of 13 frames across all four
configurations. The sword differences occurred in remote first person and both F5 views. Sample 55 in display
lists changed red from 53 to 54 at (642, 246). The other 12 differences were one red or blue level.

The plain-sword control (`run-i7xe45j6`) had zero sword differences across the same camera views. Sample 51
in VBOs with render regions showed 41 player model pixels at x=402–406, y=256–273 in front F5, changing from
RGB (131, 115, 97) to (131, 115, 96). The original rear F5 sleeve patch in display-list sample 21 at
x=446–450, y=257–265 changed from RGB (94, 139, 92) to (94, 140, 92). The two patches were captured
at different poses and both had a single RGB pair throughout.

A display-list control forced nearest filtering for both backends on the glint texture only
(`run-omf4xvl_`). It matched 83/84 populated frames. Front F5 sample 81 changed one sword pixel at
(429, 281) from RGB (52, 40, 79) to (58, 41, 93). A nearest-sampled difference is consistent with
the fragment UVs selecting different texels. Compare the UVs and sampled texels at a fixed pose and
logged foil phases before changing the live pipeline.

All three runs reported zero Vulkan validation errors. Run `world-players.init.gradle` with
`--warmup 2 --seconds 3` for live foil. Set `RADIANT_PARITY_PLAIN_PLAYER_ITEMS=1` for the plain-sword
control. The nearest control adds `world-players-nearest.init.gradle` and uses
`--mode list --warmup 2 --seconds 6`.

After the fixture overrides were removed, production `check.py` at docs commit `1b37612a` with
renderer code from `5f692439` matched 142/142 populated frames with zero differing pixels and
zero Vulkan validation errors across all four configurations (`run-39grrwnc`).

### Fixed front F5 sword replay

The [fixed-player fixture](../../fixtures/world-players-fixed/replay.init.gradle) holds the local Alex model in front F5 at quarter swing.
The guest holds a plain sword. In display lists, the fixed-pose nearest-filter sweep matched 98/98 populated
frames (`run-2gfwa26m`). With linear filtering and live foil phases, 124/129 matched. Each of the five
differing frames had a single one-level RGB difference (`run-us1qrm_m`). Sample 46 logged phase offsets
1282 and 2790 and changed blue from 171 to 172 at (375, 196). Pinning both offsets reproduced that pixel
in the six captured frames after warmup (`run-_a4v_yxz`, samples 23–28).

| Live sample | Pixel | Phase offsets | OpenGL → Vulkan |
| --- | --- | --- | --- |
| 46 | (375, 196) | 1282, 2790 | blue 171 → 172 |
| 91 | (379, 199) | 325, 2214 | blue 134 → 133 |
| 103 | (391, 242) | 1133, 1149 | blue 109 → 110 |
| 110 | (388, 249) | 312, 3328 | blue 135 → 134 |
| 129 | (399, 278) | 233, 4376 | green 22 → 21 |

Fragment probes replayed each layer separately. The UV-only outputs below are wrapped, with 24 fractional bits.
Blue texture samples are on the 0–255 scale before tint and blending. The 8-bit RGB sample rounded to
(156, 156, 156) in the first layer and (138, 138, 138) in the second layer on both backends.

| Layer | OpenGL and Vulkan U | OpenGL and Vulkan V | OpenGL blue | Vulkan blue |
| --- | ---: | ---: | ---: | ---: |
| First | 0.286956787 | 0.875941157 | 155.617184 | 155.828118 |
| Second | 0.830732584 | 0.646527529 | 137.664059 | 137.664059 |

The first-layer U, V and blue captures are sample 20 of `run-gna5vde2`, `run-uozeh71p` and
`run-i5slf9dv`. The corresponding second-layer captures are in `run-o85uifio`, `run-z7a97p_3`
and `run-emc30lw9`. All reported zero Vulkan validation errors.

The native isolation run (`run-t0okhrsy`, samples 22–25) matched at this pixel with no foil and with the
second layer alone. The first layer alone changed blue from 125 to 126. The bound 64 × 64 texture had
linear minification and magnification. Its two tap rows at (17, 55) and (17, 56) both contained blue values
109 and 163. The measured U placed the horizontal weight at 221.5/256. Using weights 221/256 and 222/256
reproduced the OpenGL and Vulkan samples, respectively.

The UV-only probe exported the same unwrapped U of 5.286956787109375 on both backends
(`run-80v3y9lp`, sample 20). A probe that exported U and classified the texture sample in the same shader
(`run-olugc9h_`, sample 20) measured OpenGL one float step below Vulkan. OpenGL reported U bits
`0x40a92ebf` and weight 221/256. Vulkan reported `0x40a92ec0` and weight 222/256.
Both backends selected 222/256 when fed the wrapped literal (`run-_vd5s943`, sample 20) or the unwrapped
literal (`run-olugc9h_`, sample 20). The interpolated value has to be measured in a shader that consumes
it for sampling to reproduce this difference.

Replay the first pair from the repository root in a fresh PowerShell session:

```powershell
$env:RADIANT_GLINT_NEAREST = '0'
$env:RADIANT_GLINT_PHASE_0 = '1282'
$env:RADIANT_GLINT_PHASE_1 = '2790'
python renderer-port/tools/terrain_parity.py run --mode list --warmup 4 --seconds 6 --init-script renderer-port/fixtures/world-players-fixed/replay.init.gradle
```

The runner reports FAIL when it captures the expected mismatch. Check the logged phase offsets and the paired
images at the pixel listed above. Set the two phase variables to another pair from the table to replay it.
The tracked fixture reproduced blue 171 in OpenGL and 172 in Vulkan at (375, 196) in samples 20, 23 and 28 of
`run-8nl1gj_x`, with zero Vulkan validation errors.
For a diagnostic run, set `RADIANT_PLAYER_GLINT_LAYER` to 0 or 1 and `RADIANT_PLAYER_GLINT_PROBE` to select the
fragment output. The `raw-and-sample` probe's blue threshold and literal U are calibrated to the first pair.
`RADIANT_PLAYER_FOIL_ISOLATE=1` cycles through the two native foil draws and dumps the bound texture.
Generated overrides stay under `renderer-port/local/parity/fixtures/`. Run `python renderer-port/tools/check.py`
afterward to rebuild and compare the production client.

Production `check.py` at docs commit `a42e8fad` with renderer code from `5f692439` matched 139/139
populated frames after removing the fixture overrides. All four configurations reported zero differing
RGB pixels and zero Vulkan validation errors (`run-bihidf3m`).

## Line rasterization without the extension

The fixtures disable the optional Vulkan line-rasterization feature on the RX 7900 XT. At `6c46850e`, the
entity gizmo fallback uses the selection outline's two one-pixel lines offset along the minor window axis.
At `eceddc31`, fishing preserves the OpenGL line width inherited from block selection. The wider pipeline uses
the same expansion with fishing's depth writes enabled.
With the extension enabled, the fishing fixture (`run-d_49cxrm`) matched 70/70 populated frames with zero
validation errors across all four configurations. It exercised both widths with both bobbers and lines visible.

The [initial line fallback comparisons](archive/world-rendering-sweep.md#initial-line-fallback-comparisons) record
the original endpoint differences, the failed offset probes and the OpenGL feedback that identified the center-line rule.

All 198 differing pixels in saved images from the initial F3 fixture (`run-x45vl8cf`) had the selection
outline's 40% black blend. The F3 control suppresses block selection outlines on both backends while
exercising the direction axes and their visibility settings.
The control showed visible axes in 159 frames at three first-person camera angles. Its separate PNG
comparison matched all 67 saved pairs.

At `78e161d5`, the two-pixel fallback expands each segment to a quad. The fragment shader tests
the original line's diamond exit along the major axis and computes the two minor-axis pixels at
that position. It clamps minor-axis interpolation at a segment endpoint and preserves perspective
fog and projected depth. The same shader serves entity gizmos, selection outlines and fishing lines.
The entity gizmo fixture (`run-0591_py7`) matched 144/144 populated frames across all four configurations,
including one- and two-pixel lines in clear, partially occluded and covered poses. An independent
comparison matched all 40 saved PNG pairs. Production `check.py` matched 101/101 populated frames
(`run-jrwjs4k5`). Both runs reported zero Vulkan validation errors.

The selection-outline sweep (`run-c20wnzep`) matched all 55 populated frames. One display-list
warmup sample with zero visible terrain differed at four outline pixels as the selection fixture
settled. The run therefore reported FAIL for display lists without render regions.

The fishing fixture at `78e161d5` (`run-49mr20by`) matched all 23 one-pixel frames. Each of the
24 wide frames had two extra Vulkan pixels. OpenGL feedback (`run-q45owlos`) placed both pixels
in columns whose centers still lay on the previous strip segment. At `8ddbd936`, the fishing
fallback used the preceding segment for the minor-axis position in those columns. The rerun
(`run-fheopwvd`) moved the extra pixels to the opposite side of the line. OpenGL drew the
pixel common to both spans. At `c63588f4`, the fallback intersects the spans at these joins.
At `3b11275a`, the shader also uses the viewport origin for the world and outline-mask targets.
With the line-rasterization extension disabled, the fishing rerun (`run-2xyow7at`) matched all
47 populated frames across all four configurations, including the one-pixel and inherited two-pixel
phases with both bobbers and lines visible. Vulkan reported zero validation errors.

The VBO spectator control (`run-r7wkj4au`) logged the two-pixel gizmo draw in the outline mask
and matched all 13 frames with that mask active. The overall run matched 19/30 populated frames
with zero validation errors. The other 11 frames each missed the same 70 white pixels on floor-level
edges in the ordinary world view.
A one-unit D24 depth bias reduced the remaining difference to eight missing pixels in each
of the same 11 frames (`run-_537nvna`). The native line extension control matched 29/29 frames
(`run-2afsegni`). The bias stayed in the fixture.

Production `check.py` at `3b11275a` passed both before and after the controls. The runs matched
97/97 (`run-y7z8vrqb`) and 96/96 (`run-4nxxo37l`) populated frames across all four configurations,
each with zero differing RGB pixels and zero Vulkan validation errors.

At `b4e401ba`, the forced VBO fallback (`run-ya2jtmgu`) reproduced the same 70 missing
floor-edge pixels in 60 frames. In sample 42, the affected rectangle spans columns 502–570
and rows 295–317. Every missing pixel was RGB (250, 250, 250) in OpenGL, with terrain
visible in Vulkan. The longer run also picked up a separate 3,976-pixel difference in the
inventory tutorial toast during the spectator phases. Vulkan reported zero validation errors.

The depth control (`run-gg93wbzh`) forced the Vulkan depth comparison to pass for wide
world gizmos. All 70 pixels matched OpenGL in samples 18 and 22. The control also exposed
occluded geometry and reported zero Vulkan validation errors.

With the inventory tutorial toast disabled in the fixture, the repeat (`run-yl5_8cfl`) matched
25/37 populated frames. Each of the other 12 frames differed at exactly 70 floor-edge pixels,
for 840 differences total. All seven saved mismatch pairs differed at the same coordinates.
Both spectator phases matched, and Vulkan reported zero validation errors.
Run the clean VBO comparison with `--warmup 1 --seconds 2` and the local init scripts
`world-gizmo-floor.init.gradle` and `no-line-extension.init.gradle`.

The production rebuild at docs commit `a1d75fe2`, with renderer code from `b4e401ba`,
passed `check.py` with 97/97 exact populated frames across all four configurations and zero
Vulkan validation errors (`run-2w3npzwb`).

The D32 readback (`run-lo_u3mtf`) compared VBO sample 25, which had the floor and no gizmos, with
sample 26 at the same pose, which forced wide world gizmos to write depth with an always-pass comparison.
Of the 70 missing floor-edge pixels, 62 had line depth one float step behind the floor and eight had line
depth two steps behind it. Vulkan reported zero validation errors.

At `5f692439`, the AMD D32 fallback moves the wide world gizmo fragment depth toward the camera by
two 24-bit depth steps. The pipeline still uses the less-or-equal comparison with depth writes disabled.
The floor fixture with the line extension disabled matched 218/218 populated frames across all four
configurations (`run-vyqx3lq2`). It exercised the world and spectator gizmos. The VBO player-phase
pairs with render regions off recovered all 70 floor-edge pixels. Production `check.py` matched 140/140
populated frames (`run-v8dxw6k8`). Both runs had zero differing RGB pixels and zero Vulkan
validation errors.

## Previously recorded differences

| Run and sample | Observed difference in the saved PNGs |
| --- | --- |
| `run-9anl19ad`, list with regions, 20 | Nine target pig pixels changed from RGB (130, 77, 76) to (130, 78, 76). |
| `run-dsqtsru4`, list, 10 | 774 arm pixels shared a one-level green decrease, before terrain was populated. |
| `run-tsuk_x8z`, list, 20 | 1,833 arm pixels shared a one-level blue decrease during the block gallery. |
| `run-dfa4wuau`, VBO, 22 | 135 banner pixels increased by one green level across two source colors. |
| `run-wh1oi4h7`, list with regions, 19, and `run-o0dqj7_g`, VBO, 43 | The same enchanted sword pixel at (468, 248) changed from RGB (81, 89, 230) to (82, 89, 230). |
| `run-6kpc7yf7`, VBO with regions, 17 | 54 pixels on the hurt pig dropped one red level across several source colors. |
| `run-swdyiwm8`, list, 7, and `run-jvdq04u4`, list, 17 | The same log texture pixel at (479, 254) changed from RGB (25, 20, 13) to (42, 34, 22). Both runs captured it in the production block gallery. |
| `run-2a9r3e_u`, list with regions, 26 | 27 local-player forearm pixels in rear F5 changed from RGB (226, 208, 187) to (226, 208, 186). This replay fixture predates third-person item submission. |
| `run-g9ac5o5z`, list, 27 | One pixel on the guest's foil-covered sword during the front F5 warmup changed from RGB (65, 137, 202) to (65, 137, 203). |

The one-level differences on individual lit surfaces are consistent with a color rounding threshold.
The log pixel's channels follow the exact 40% black blend, which points to block selection-outline coverage. The item-frame
glint delta occurred at the same screen coordinate in two configurations. The PNGs establish the patterns,
and the exact arithmetic or sampling choice responsible remains open for each case.
