# Ender Dragon

**Current state.** The dragon's normal body, depth-equal dissolve body and eyes, hurt overlay, dissolve mask, death rays and
healing beam use RenderPearl. The End Crystal base and animated inner and outer parts use the RenderPearl
opaque entity model pipeline. The depth-equal eyes match all four configurations in the fixed-pose sweep.
An eye on/off control isolated the historical 46-pixel difference and two dissolve differences to the body.
The normal body at `0x1.6p-3` matches after the normal matrix precision fix at `57a51a92`.
Both fixed dissolve poses match after preserving triangle order in the front-culled mask and body draws at
`ca021843`. The eye-toggle fixture skipped the OpenGL depth reset during dissolve. With the reset restored,
all 19 sampled frames after dragon removal matched across the four configurations.
At `7bdc79f4`, the normal wing and leg draws also preserve front- and back-face culling when spectator
outlines leave source-alpha blending enabled. All 143 frames in the spectator fixture matched.

### Original model and eyes parity

At `6842457e`, the dragon submits its model and additive eyes in legacy draw order. Vulkan preserves front and back
face culling for the mirrored wings and legs and uses depth equality for the eye layer.

The static and flapping dragon fixture (`run-bcl3s4xr`) matched all 200 populated frames across display lists and VBOs
with render regions off and on. Paired captures show the dragon partially occluded by terrain, with visible magenta
eyes and changing wing poses. The production rebuild and parity check (`run-jm6t5uuk`) matched all 119 populated
frames with zero differing pixels and zero Vulkan validation errors.

Reproduce the model fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/dragon-model.init.gradle --warmup 2 --seconds 2`.

### Hurt and death dissolve

At `5775030b`, the hurt overlay blends red over the depth-equal model. The death pass writes depth at the legacy
alpha threshold, then draws the base texture and additive eyes at equal depth.

The fixture (`run-2b4npuij`) matched all 308 populated frames across the four configurations. The paired captures show
the red hurt overlay and dissolve cutouts during wing animation. The production parity check (`run-d5cumxch`) matched
all 113 populated frames with zero differing pixels and zero Vulkan validation errors.

Reproduce the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/dragon-overlays.init.gradle --warmup 2 --seconds 2`.

### Death rays and healing beam

At `1505248c`, Vulkan draws the smoothly shaded death-ray fans and textured crystal healing strip in order with the
dragon's model. The fixture (`run-7vwwlisy`) matched all 359 populated frames across the four configurations. Paired
captures show the rays crossing foreground terrain and the healing beam passing behind an animated wing. The
production check (`run-qvcuydhv`) matched all 118 populated frames with zero differing pixels and zero Vulkan
validation errors.

Reproduce the effects fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/dragon-effects.init.gradle --warmup 2 --seconds 2`.

### End Crystal model

At `229c60f0`, the crystal submits its textured base and rotating nested parts at the healing beam endpoint. All 47
crystal-phase samples matched OpenGL across the four configurations in `run-1jg38zqm` and `run-a14h7h9s`. The
production check (`run-2w3mo5ph`) matched all 117 populated frames with zero differing pixels and zero Vulkan
validation errors.

Before the crystal spawned, the first run's VBO-with-regions sample 12 differed by one red and blue level on 46
dragon pixels. The matching captures are in `run/benchmarks/terrain-pair-16460793137962534359`. The repeat matched
all 87 VBO-with-regions populated frames. The [fixed-pose control](#depth-equal-eye-isolation) later reproduced
the same 46 differing pixel locations with the eye layer disabled.

Reproduce the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/ender-crystal.init.gradle --warmup 2 --seconds 2`.

### RenderPearl depth-equal eyes

At `caafd655`, the dragon's eyes use the RenderPearl model pipeline after the body. In 26.3,
`EnderDragonRenderer.submit` submits the same animated model with the `eyes` render type and no overlay.
The eyes render type binds the texture to `Sampler0` and supplies an OIT pipeline. Its direct pipeline uses
emissive shading, translucent blending and a reversed-depth greater-or-equal test with depth writes disabled.
Radiant keeps the captured 1.8.9 lighting, alpha and fog state, one-plus-one blending and depth equality.
Mirrored parts submit reversed triangle winding to RenderPearl's back-culling pipeline, preserving the quad
diagonal and provoking vertex. Unculled parts use
the same eyes pipeline state with culling disabled.

The `dragon-model` fixture (`run-rwvwli2t`) matched all 200 populated frames, 50 per configuration, with zero
Vulkan validation errors. The static and flapping phases contributed 101 populated frames. Paired captures show
matching magenta eyes in both phases in every configuration. The earlier intermittent one-level difference
did not recur in this run.

Production `check.py` matched 109/109 populated frames before the fixture (`run-97fairco`) and 116/116 after
the production rebuild (`run-2_6fcz6o`). Both runs covered all four configurations with zero differing pixels
and zero Vulkan validation errors.

### RenderPearl depth-equal dissolve body

At `c69d45db`, RenderPearl submits the textured body of the dying dragon. In 26.3,
`EnderDragonRenderer.submit` uses `ENTITY_CUTOUT_DISSOLVE` for a single opaque, unculled model submission.
The entity shader samples `Sampler0` for the body and compares `DissolveMaskSampler` alpha with the death
progress encoded in vertex alpha. Surviving fragments use the default reversed-depth test with depth writes enabled.

Radiant's 1.8.9 dissolve first draws the exploding texture at the `deathTicks / 200` alpha threshold
with a less-or-equal depth test. The mask and the depth it writes determine where the body can appear.
The RenderPearl body pipeline uses opaque color, depth equality and depth writes, with the captured texture,
alpha reference, lighting and fog. Mirrored parts use the same reversed quad winding as the eyes to preserve
front-face culling. The mask draw still uses the native Vulkan path.

The `dragon-overlays` fixture (`run-i2mn9lqv`) matched 292/292 populated frames, including 50/50
dissolve frames, across the four terrain configurations. Sample 66 shows matching dissolve cutouts on the
body and wings in paired captures from all four modes. The run reported zero Vulkan validation errors.

Production `check.py` matched 106/106 populated frames before the fixture (`run-gahwyfgr`) and 104/104
after rebuilding production classes (`run-6i2_ho4u`). Both runs covered all four configurations with
zero differing pixels and zero Vulkan validation errors.

### RenderPearl depth-equal hurt overlay

At `b4b2fe7c`, RenderPearl submits the dragon's hurt overlay between the body and the eyes. In 26.3,
`EnderDragonRenderer.submit` packs the hurt flag into the living body's overlay coordinates. The
`ENTITY_CUTOUT` shader fetches the red overlay from `Sampler1` and mixes it into the textured body before
applying lightmap and fog. The body uses opaque color, reversed-depth greater-or-equal testing and depth writes.

Radiant 1.8.9 blends a separate untextured red model draw at depth equality. The RenderPearl pipeline preserves
that draw's captured tint, lighting, fog, source-alpha blending and depth writes. It reverses triangle winding
for mirrored parts to preserve front-face culling and uses a separate pipeline with culling disabled for unculled parts.

The `dragon-overlays` fixture (`run-iajclzh0`) matched 283/283 populated frames, including 48/48 hurt-phase
frames, with zero Vulkan validation errors across all four terrain configurations. Sample 42 in display lists
and sample 50 in the other three configurations show the red body and wings in RGB-identical paired captures.

Production `check.py` matched 104/104 populated frames before the fixture (`run-m7wnzmlu`) and 94/94
after rebuilding production classes (`run-zpsf__0y`). Both runs covered all four configurations with zero differing
pixels and zero Vulkan validation errors.

### RenderPearl dissolve mask

At `34f1160d`, the dragon submits its dissolve mask through the opaque RenderPearl living-model pipeline.
Minecraft 26.3 submits a single unculled `ENTITY_CUTOUT_DISSOLVE` model with vertex alpha equal to
`1 - deathTime / 200` before packing. The shader discards when the sampled mask alpha exceeds that vertex
alpha and then sets the vertex alpha to one. The pipeline writes depth with a reversed-depth greater-or-equal test.

Radiant's 1.8.9 mask draws the exploding texture with alpha strictly greater than `deathTicks / 200`.
It writes color and depth with a less-or-equal test before the depth-equal body draw. The RenderPearl
submission preserves that sequence and uses the captured alpha reference, texture, tint, lighting and fog.
Mirrored parts reverse triangle winding to preserve front-face culling.

The `dragon-overlays` fixture (`run-u7lhpxda`) matched 286/286 populated frames, including 48/48 dissolve
frames at `deathTicks = 86`. Paired RGB captures show matching cutouts on the body and wings at sample 64
for VBOs without render regions and sample 66 for the other three configurations. Production `check.py` matched
94/94 populated frames before the fixture (`run-9aglcg89`) and 94/94 after rebuilding production classes
(`run-ngnfxatr`). All runs covered all four configurations with zero Vulkan validation errors.

### RenderPearl death rays

At `f73227a9`, the death rays use a RenderPearl triangle-list pipeline. In 26.3, `EnderDragonRenderer`
submits custom geometry with a copied pose and the `dragon_rays` render type. The custom feature renderer
emits three position-color triangles per ray. The direct pipeline uses source-alpha-plus-one blending and a
reversed-depth greater-or-equal test with depth writes enabled. The render type also supplies an additive OIT pipeline.

Radiant expands the captured 1.8.9 fans into three triangles each and submits them in the existing entity draw
order. It preserves the accumulated per-ray pose, generated positions, smooth white-to-magenta vertex colors,
lightmap and fog inputs, back-face culling and source-alpha-plus-one blending. The pipeline tests less-or-equal
against Radiant's depth buffer with depth writes disabled so overlapping rays and terrain occlusion match OpenGL.

The `dragon-effects` fixture (`run-riqmb15u`) matched 282/282 populated frames with zero Vulkan validation
errors, including 39/39 frames in the death-ray phase at `deathTicks = 86`. The paired RGB captures show the
white-to-magenta rays overlapping the dragon and clipped by foreground terrain. Sample 50 verifies this in
both display-list modes and in VBOs without render regions. Sample 56 verifies it in VBOs with render regions.

Production `check.py` matched 95/95 populated frames before the fixture (`run-fm_gqfyl`) and 88/88 after
rebuilding production classes (`run-xqdyfzwp`). Both runs covered all four configurations with zero differing
pixels and zero Vulkan validation errors.

### RenderPearl healing beam

At `de88cbaa`, the healing beam uses the RenderPearl textured entity quad pipeline. In 26.3,
`EnderDragonRenderer.submitCrystalBeams` queues custom geometry with a copied pose and the `end_crystal_beam`
render type. It emits eight tapered quads with a black near ring, a white far ring, U from 0 to 1 and V scrolling
at 0.01 per tick. The pipeline uses the lightmap, an alpha cutoff, opaque color output, no culling and reversed
depth with writes enabled.

Radiant converts the eight segments of the 1.8.9 strip into quads with the original triangle diagonals.
The submission preserves the legacy pose, positions, U seam reset, V direction and scroll, smooth vertex
colors, texture sampling, lightmap, fog and alpha reference. The pipeline tests less-or-equal and writes depth
in Radiant's depth buffer.

Production `check.py` (`run-4v9eydd0`) matched 86/86 populated frames. The `dragon-effects` fixture
(`run-wo1hgwql`) matched 302/302 populated frames, including 44/44 healing-beam frames. Both runs covered all
four configurations with zero differing pixels and zero Vulkan validation errors. Paired captures show the
beam partly occluded by the dragon in samples 64 (`list`), 72 (`list-regions`), 62 (`vbo`) and 64 (`vbo-regions`).

### RenderPearl End Crystal model

At `07b42394`, the End Crystal uses the existing RenderPearl opaque entity model submission. In 26.3,
`EndCrystalRenderer.submit` queues the textured model with its copied pose, packed light and no overlay.
`EndCrystalModel` sets base visibility and animates the nested glass and cube parts. `ModelFeatureRenderer`
emits their quads in the solid phase with `entity_cutout`, which samples the lightmap, discards alpha below 0.1,
disables culling, and writes depth using reversed greater-or-equal testing. The color target is opaque.

Radiant supplies the 1.8.9 model part poses and order, texture and UVs, diffuse lighting, lightmap, fog, alpha
test and cull state. Its pipeline writes depth with less-or-equal testing in Radiant's depth buffer. The model
uses the same textured quad path as the opaque living models.

Production `check.py` matched 98/98 populated frames before the fixture (`run-7xe5pas7`) and 90/90 after
rebuilding production classes (`run-ljr8p7oi`). The `ender-crystal` fixture (`run-572x9fjb`) matched 305/305
populated frames, including 45/45 crystal-phase frames. All runs covered all four configurations with zero
differing pixels and zero Vulkan validation errors. Paired captures show the rotating crystal at the healing
beam endpoint in samples 68 (`list`), 70 (`list-regions`), 66 (`vbo`) and 66 (`vbo-regions`).

### RenderPearl normal body

At `478cbfdb`, the normal dragon body uses the RenderPearl opaque living-model pipeline. In 26.3,
`EnderDragonRenderer.submit` queues the animated model with the dragon texture, packed light and overlay
coordinates. `ModelFeatureRenderer` applies the pose and emits the quads for `entity_cutout`, with an opaque
color target, a 0.1 alpha cutoff, culling disabled and reversed greater-or-equal depth testing with writes.

Radiant supplies the 1.8.9 part poses and draw order, texture, UVs, lighting, lightmap, fog and alpha reference.
The opaque pipeline tests less-or-equal and writes depth. The dying dragon draws the mask first and submits
the textured body with depth equality, preserving the legacy dissolve cutouts.

The two four-mode `dragon-overlays` runs (`run-i46_v2k0` and `run-brymxoid`) matched 589/592 populated
frames with zero Vulkan validation errors. The measured static and dissolve phases matched 48/48 and 51/51,
respectively. The first run matched all 74 frames in `list`, `vbo` and `vbo-regions`. The second matched
all 74 frames in `list-regions`. In those runs, sample 26 shows the normal body in every configuration.
Samples 64 (`list`) and 62 (the other three configurations) show matching dissolve cutouts.

Each differing frame was in the flapping phase and differed on one grayscale pixel. In `run-i46_v2k0`,
`list-regions` sample 42 at (441, 195) was 44 in OpenGL and 9 in Vulkan. In `run-brymxoid`, `list` sample
39 at (510, 139) was 6 in OpenGL and 4 in Vulkan, and `vbo-regions` sample 41 at (453, 201) was 41 in OpenGL
and 9 in Vulkan.

A paired pose sweep (`run-_i8xz1iz`, display lists with render regions) used the old native body and the
RenderPearl body on adjacent frames with the same pose. At animation time `0.48F`, native sample 239 matched,
and RenderPearl sample 240 differed on two pixels near the feet by up to two RGB levels. Holding that pose
(`run-pzchf7qi`) reproduced the difference in all 13 paired RenderPearl samples while the native samples matched.

At `06374212`, the opaque living-model pipeline uses front-face culling for mirrored parts and retains the
original triangle indices, preserving the order used for interpolation. The front-culling prototype
(`run-w93sih3m`) matched all 28 populated frames at the fixed pose with zero validation errors.

The final four-mode `dragon-overlays` fixture (`run-vgd5_ba1`) matched 296/296 populated frames with
zero differing RGB pixels and zero Vulkan validation errors. It matched all 24 measured static frames,
26 flapping frames and 25 dissolve frames. Sample 26 shows the normal body in every mode. Sample 64 in
`vbo` and sample 62 in the other three modes show matching dissolve cutouts. The earlier flapping
differences did not recur in this run.

Production `check.py` at `06374212` matched 105/105 populated frames before the fixture
(`run-80ungg2m`) and 116/116 after rebuilding production classes (`run-_bavx84n`). Both runs covered
all four configurations with zero differing RGB pixels and zero Vulkan validation errors.

### Depth-equal eye isolation

The live-pose fixture (`run-bgtnaocj`) recorded the exact interpolated animation time and partial tick for
each sampled eye draw. It matched 786/788 populated frames. Display lists with render regions differed on
one pixel each in dissolve samples 149 and 161. The affected poses were `0x1.2d23b2p4` and `0x1.5d23dcp4`.

The isolated fixture (`run-dtguis_0`) suppressed the dragon's death rays, stepped through flapping poses
and replayed both dissolve poses at death tick 86. It measured the RGB pixels changed by the OpenGL eye layer
and compared them with Vulkan. All 25,259 eye pixels matched in 237 measured frames with visible eyes across
the four configurations. Those frames include 36 static, 147 flapping, 20 hurt and 34 dissolve frames.
The full-frame result was 542/573 exact with 211 differing pixels. Both runs had zero Vulkan validation errors.

Sample 76 at pose `0x1.6p-3` had the same 46 differing pixel locations and Vulkan colors as the historical
`run-1jg38zqm` sample 12 in all four configurations. In the replay, OpenGL showed `(20, 20, 20)` and Vulkan
showed `(20, 19, 20)` at those locations. The original OpenGL value was `(19, 19, 19)`. All 152 sampled eye
pixels matched in each configuration.

In `run-25rnf1cg`, the VBO-with-regions control alternated eyes on and off on both backends at each of the
three fixed poses. The 46 flapping differences were identical in samples 33 and 32. Both dissolve differences
also persisted with the rays and eyes disabled. At `0x1.2d23b2p4`, pixel `(451, 237)` was `(19, 19, 19)` in
OpenGL and `(20, 20, 20)` in Vulkan in samples 57 and 54. At `0x1.5d23dcp4`, pixel `(446, 237)` was
`(21, 21, 21)` in OpenGL and `(19, 19, 19)` in Vulkan in samples 55 and 56. The eye draws changed the same
152 flapping pixels and 20 dissolve pixels per pose by identical RGB amounts on both backends.
The control had zero Vulkan validation errors.

The production rebuild and `check.py` at `f1e24803`, which has the renderer from `06374212`, matched
110/110 populated frames across all four configurations (`run-alna61ep`) with zero differing RGB pixels
and zero Vulkan validation errors.

Run the isolated comparison with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/dragon-eyes-isolated.init.gradle --warmup 2 --seconds 3`.
Run the on/off control with `python renderer-port/tools/terrain_parity.py run --mode vbo-regions --init-script renderer-port/local/parity/fixtures/dragon-eyes-control.init.gradle --warmup 1 --seconds 3`.

### Fixed-pose normal body color

The normal body at `0x1.6p-3` showed the same 46 differing pixels through RenderPearl and the native
Vulkan draw (`run-grpuu_c_`). Disabling fog on both draws made those pixels match. Disabling OpenGL
dithering left the difference (`run-hk1u8md3`).

The floating-point OpenGL reference probe (`run-7wrnzoqk`) isolated the primary diffuse value by
bypassing fog and RGB modulation by the texture and lightmap. At pixel (409, 118), OpenGL produced
`0x1.79348p-1` and Vulkan produced `0x1.79347ep-1`. In the same probe, axis-aligned diagnostic lights
measured the normal's Y and Z components as `-0x1.dc36c4p-5` and `0x1.ff225cp-1`. The float inverse
used by Vulkan produced `-0x1.dc36c2p-5` and `0x1.ff225ap-1` after rescaling. The fog mix made this
one-step lighting difference visible in the 8-bit output.

At `57a51a92`, model lighting inverts the model-view matrix in double precision and rounds the
inverse to float before applying the legacy normal rescale. That order reproduces the two measured
OpenGL components and supplies the corrected diffuse value to RenderPearl. Production `check.py`
matched 104/104 populated frames across all four configurations (`run-m2ukmbd5`) with zero differing
RGB pixels and zero Vulkan validation errors.

The normal-body fixture (`run-lvnvqyht`) matched 177/177 populated frames with zero differing RGB
pixels and zero Vulkan validation errors. The fixed pose contributed 56 exact frames, seven with
eyes enabled and seven with eyes disabled in each of the four configurations. In the paired sample
38 captures, both backends produced (20, 20, 20) at the former mismatch at (409, 118).

Reproduce with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/dragon-normal-verified.init.gradle --warmup 2 --seconds 3`.

The full VBO-with-regions control (`run-94ehvz6b`) also matched all 12 fixed normal frames. Both
dissolve poses still differed on the original single pixels in all six frames per pose. Eyes-off
sample 56 shows (21, 21, 21) in OpenGL and (19, 19, 19) in Vulkan at (446, 237) for `0x1.5d23dcp4`.
Sample 58 shows (19, 19, 19) in OpenGL and (20, 20, 20) in Vulkan at (451, 237) for `0x1.2d23b2p4`.
The run had zero Vulkan validation errors. The fixture's expired phase captured only the OpenGL clear color
while Vulkan still showed terrain, also seen before the fix in `run-grpuu_c_`.

### Fixed-pose dissolve body

With the mask omitted and the textured body drawn with a less-or-equal depth test, both original pixels
matched in all four sampled frames of the VBO-with-regions diagnostic (`run-egz6x66r`, samples 21–24).
At `ca021843`, the mask and the depth-equal body select front-face culling for mirrored parts and keep the
OpenGL triangle vertex order, as the opaque body already does. The mask shares the opaque model pipeline,
and the textured body uses a front-culled variant of its depth-equal pipeline.

The fixed-pose fixture (`run-logdyf7z`) matched 77/77 populated frames, including 37 dissolve frames at
death tick 86 across all four configurations. Each mode sampled both poses with eyes on and off and death
rays disabled. In the eyes-off pairs, sample 14 at (451, 237) was (19, 19, 19) and sample 16 at (446, 237)
was (21, 21, 21) on both backends in every mode. All 340 visible eye pixels matched, with zero differing
RGB pixels and zero Vulkan validation errors in the run.

Production `check.py` at `ca021843` matched 45/45 populated frames across all four configurations
(`run-t8qmcl7q`) with zero differing RGB pixels and zero Vulkan validation errors.

Reproduce with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/dragon-dissolve-fixed.init.gradle --warmup 1 --seconds 8`.
This fixture samples the baseline and dissolve phases.

### Terrain after dragon removal

The VBO-with-regions control (`run-94ehvz6b`) matched all 13 populated baseline frames with 265,384 visible
pixels each. After dragon removal, samples 67–78 each had zero visible OpenGL pixels and 372,472 differing RGB
pixels. The OpenGL PNGs for samples 67 and 78 each contain a single color. The paired Vulkan PNGs still show
terrain.

The dissolve draw in `RenderDragon.renderModel` leaves OpenGL at `GL_EQUAL` for the eyes. The normal
`LayerEnderDragonEyes` path restores `GL_LEQUAL` after drawing. The eye-toggle fixture returned early when
eyes were off, skipping that restore. Sample 66 was the last dissolve frame and had eyes off. The next
frame cleared depth and drew sky and terrain with the stale `GL_EQUAL` test, which rejected their fragments.
Vulkan used the depth state specified by its own pipelines.

An ignored copy of the full fixture, `dragon-expiry-depth.init.gradle`, restores `GL_LEQUAL` before its
eyes-off return. The probe logged `GL_EQUAL` on that path during dissolve and `GL_LEQUAL` immediately before
dragon removal in all four configurations. The corrected run (`run-1fp21p76`) matched 104/104 populated
frames, including all 19 expired frames. Each mode's expired frames had the same visible-pixel count as
its baseline. Vulkan reported zero validation errors.

Reproduce with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/dragon-expiry-depth.init.gradle --warmup 1 --seconds 3`.

A VBO-with-regions repeat with every populated pair saved (`run-nx4_ffhx`) matched 25/25 populated frames.
The four saved expired pairs, samples 25–28, matched pixel for pixel with 265,384 visible pixels each.
Compared with the last baseline PNG, the expired PNGs had 8,104 one-level red or green differences in
the top 180 rows, identical in OpenGL and Vulkan.

The production rebuild and `check.py` (`run-hfh1bk_w`) matched 46/46 populated frames across all four
configurations with zero differing RGB pixels and zero Vulkan validation errors. The rebuild ran at
`eb6601e6`, which has the same renderer code as `ca021843`.

### Normal wings and legs under spectator blending

The entity sequence trace at `71b431ec` (`run-y_fkayy0`, VBOs) recorded an active guardian beam
followed by a boat, and a saddled pig after a translucent slime shell. The unlit boat inherited
disabled blending with SRC_ALPHA/ONE RGB factors and ONE/ZERO alpha factors from the beam. The
pig inherited disabled blending with SRC_ALPHA/ONE_MINUS_SRC_ALPHA for both RGB and alpha.
Both had a bound texture, LEQUAL, depth writes and culling disabled. Both selected
`OPAQUE_LIVING_MODEL`. The slime shell selected `BLENDED_LIVING_MODEL` while its blend was enabled.
The guardian attack beam itself has no comparison submission.

The spectator trace (`run-g52vwh2d`, VBOs) then showed the dragon's wing and leg submissions rejected
by the layer capture guard with either GL_BACK or GL_FRONT active. Both used a bound texture,
LEQUAL with depth writes, a GREATER 0.1 alpha test, and FUNC_ADD with SRC_ALPHA/ONE_MINUS_SRC_ALPHA
for RGB and alpha. The ordinary comparison replay shared the rejected draw's guard, so its exact
frames omitted the affected pixels on both sides.

In 26.3, `EnderDragonRenderer` submits the normal model body to the model feature renderer, and
`EnderDragonModel` has separate left and right parts. At `7bdc79f4`, the legacy mirrored parts retain
their front-face culling and original quad order while using a RenderPearl variant with the inherited
source-alpha blend and depth state. Back-culled parts use the existing blended model pipeline.

Production `check.py` matched 117/117 populated frames (`run-9ze85z0r`). The spectator fixture
(`run-lvc2ao9k`) matched 143/143 populated frames. Both runs had zero differing RGB pixels and zero
Vulkan validation errors across display lists and VBOs with render regions off and on. The fixture
logged both cull directions using `BLENDED_LIVING_MODEL` in each configuration. Compared with the
earlier VBO capture, the restored draws changed 31,500 RGB pixels in the fixed VBO pose. Same-frame
alpha also matched over the pixels changed relative to that capture in 12 saved spectator frame
pairs across the four configurations.

Reproduce with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/spectator-dragon.init.gradle --warmup 1 --seconds 2`.
