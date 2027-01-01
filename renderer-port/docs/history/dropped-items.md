# Dropped items and pickup particles

**Current state.** At `f4d011e2`, RenderPearl submits baked, foil and built-in models for drops
and pickups. Across all four terrain configurations, the pickup fixtures
matched 247/247 baked-model frames with the pickup shadow disabled and
184/184 built-in-model frames with shadows enabled. Production `check.py`
matched 115/115 after restoring production classes. At `03c401fc`, the
shadow-enabled baked pickup fixture matched 184/184 frames with RenderPearl
shadows. The [entity effects history](entity-effects.md#renderpearl-entity-shadows)
records the diffuse material alpha fix for the enchanted pickup shadow.

Open: an exploratory shadow run had a one-level blue difference on 61 pixels of the baked apple model. The shadow
fixture avoided those locations with brick blocks, and this file records no later resolution.

At `ef20df06`, `RenderEntityItem` submits baked item draws with their resolved pose, tinted quads, lightmap coordinates and enchantment glint. Vulkan executes dropped-item submissions after opaque terrain and item pickups after block damage, using the same depth buffer for terrain occlusion. The comparison framebuffer replays the OpenGL model draw at its original point in the frame.

All 203 populated frames in `run-hizppayw` matched with zero differing RGB pixels and zero Vulkan validation errors across display lists and VBOs with render regions off and on. The fixture compared flat and 3D stacks at bright and dim light levels and placed a lapis stack behind an opaque sandstone post. The second phase added overlapping stacks, an enchanted sword and a glass pickup through `EntityPickupFX`. In the fixture area, the first group changed 4,501 to 4,542 OpenGL pixels and the second phase changed another 1,073 to 2,158. Removing the items and expiring the pickup restored the baseline in that area in all four modes.

Reproduce the fixture in this checkout with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/dropped-items.init.gradle --warmup 2 --seconds 2`.

After restoring production classes with `python renderer-port/tools/check.py`, run `run-w5fzxnz_` matched all 121 populated frames with zero validation errors.

## Built-in item models

At `4c49c25d`, stock built-in item renders through `TileEntityItemStackRenderer` submit textured model parts with their resolved transforms, lightmap coordinates and culling state. The OpenGL comparison replays each original display list. Baked and built-in models share the item submission order for dropped items and layer 3 item pickups.

All 148 populated frames in `run-bk77c48o` matched with zero differing RGB pixels and zero Vulkan validation errors. Display lists and VBOs each matched with render regions off and on. The fixture included normal, trapped and ender chests at different light levels, a patterned banner, a player head and a creeper skull pickup. An opaque sandstone post partly occluded the trapped chest. Removing the items and expiring the pickup restored the fixture area to the baseline in all four modes.

Reproduce the fixture in this checkout with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/special-items-visible.init.gradle --warmup 1 --seconds 2`.

After restoring production classes with `python renderer-port/tools/check.py`, run `run-fz628byy` matched all 119 populated frames with zero validation errors.

## Dropped-item shadows

At `174638b0`, `Render.renderShadow` submits its textured shadow quads immediately after each dropped-item or item pickup draw. Vulkan preserves the OpenGL draw order, alpha blend, depth test and disabled depth writes.

All 149 populated frames in `run-bukoi1pa` matched with zero differing RGB pixels and zero Vulkan validation errors. The fixture toggled entity shadows with the same items present, then kept only the pickup and finally removed it. OpenGL darkened 385 pixels near the floor seam, 504 beneath the gold stack, 104 beneath the raised chest and 203 to 207 under the isolated pickup. The area behind the sandstone post showed no darkening.

Reproduce the fixture in this checkout with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/item-shadows.init.gradle --warmup 1 --seconds 2`. In the exploratory run `run-ugfu7okg`, sample 18 differed by one blue level on 61 pixels inside the baked apple model. The shadow fixture uses brick blocks at those locations to isolate the shadow comparison.

After restoring production classes with `python renderer-port/tools/check.py`, run `run-6hkyvs6w` matched all 128 populated frames with zero validation errors.

## Dropped-item fire

At `8c16a9b0`, `Render.renderEntityOnFire` submits the posed flame quads in item draw order. Vulkan uses the animated block atlas and its captured mipmap setting, with alpha testing and depth writes matching OpenGL.

All 148 populated frames in `run-r4cwwvyr` matched with zero differing RGB pixels and zero Vulkan validation errors across display lists and VBOs with render regions off and on. The stationary flame below the gold stack showed three distinct animation crops in every mode. The fixture also showed a flame partly occluded by the sandstone post and a flame on an isolated pickup.

At `891d2c81`, the item pass gained a lightmap fallback for frames without terrain submissions. In `run-59xbsxjh`, VBO sample 6 showed black items while terrain was still loading. The final fixture withheld terrain submissions for one frame with visible items and verified an exact match in every mode.

Reproduce the fixture in this checkout with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/item-fire.init.gradle --warmup 1 --seconds 2`.

After restoring production classes with `python renderer-port/tools/check.py`, run `run-qaaciq9q` matched all 125 populated frames with zero validation errors.

### Next-session checks

Port `RenderXPOrb` for experience orbs and their pickups through `EntityPickupFX`. Compare the billboard, animated color, lightmap and terrain occlusion before moving on to arrow pickups and the remaining layer 3 effects.

## RenderPearl solid baked items

Minecraft 26.3 executes solid item features immediately after opaque terrain in
the main pass. Radiant submits the captured baked dropped-item quads there using
RenderPearl pipelines, buffers, bindings and indexed draws. The draws retain
Radiant's texture, tint, lighting, fog, back-face culling, alpha test, blend,
depth writes and submission order. Minecraft 26.3 applies foil through its item
material pipeline. Radiant preserves the two 1.8.9 foil draws with their
captured UV transforms, equal-depth tests and source-color additive blending.

At `4b914592`, the dropped-item fixture passed 195/195 populated same-frame
comparisons in `run-2a9fagda`, with zero differing RGB pixels and zero Vulkan
validation errors. Display lists passed 49/49 with regions off and 49/49 with
regions on. VBOs passed 48/48 with regions off and 49/49 with regions on.
The fixture showed flat and 3D stacks at bright and dim light levels, an
occluded stack, overlapping models and an enchanted sword. The first set of
drops changed 4,520 to 4,542 OpenGL pixels in the fixture area. The overlap
phase with the glass pickup changed another 2,027 to 2,742 pixels. Removing
the drops and pickup restored the baseline in that area in all four modes.

The first production run at this commit, `run-cqpjuawe`, matched 120/121
populated frames. In display-list sample 32, the right edge of the block
gallery showed blocks behind glass in Vulkan that were absent in OpenGL.
That sample differed at 13,023 pixels with a maximum RGB channel error of 246.
Both adjacent samples matched, and all modes reported zero validation errors.

The production `check.py` rerun at `4b914592` passed all 107 populated frames
across the four configurations in `run-u7h0_cax`, with zero differing pixels,
zero maximum RGB channel error and zero Vulkan validation errors.

## RenderPearl built-in dropped-item models

At `5f4e7d09`, built-in drops submit their textured model quads through
RenderPearl's solid main-pass draws after opaque terrain. In 26.3,
`ItemStackRenderState` delegates to `SpecialModelRenderer`, which submits to
`ModelFeatureRenderer`. Radiant feeds its resolved model parts, pose, lightmap,
alpha cutoff and culling into that slot. The item pipeline keeps Radiant's
source-alpha blend, and patterned banners use Radiant's precomposited texture
as model input. Skull models use the unculled pipeline.

The `special-items-visible` fixture in `run-5z9o1cm_` matched 36/36 display-list
frames and 36/36 VBO frames with render regions off, and 37/37 frames for each
submission mode with regions on. All 146 populated frames had zero differing RGB
pixels and zero Vulkan validation errors. The first group of chests changed
4,898 to 4,916 OpenGL pixels across the four configurations. The overlap phase
with the patterned banner, player head and creeper skull pickup changed
another 2,917 to 3,338 pixels. Removing the items and expiring the pickup
restored the baseline in all four modes.

Production `check.py` matched 104/104 populated frames in `run-2yyqc4zp`.
After restoring production classes following the fixture, `check.py` matched
102/102 in `run-dfq9_smp`. Both runs covered all four configurations with zero
differing pixels and zero Vulkan validation errors.

## RenderPearl pickup models

In 26.3, `ItemPickupParticleGroup` extracts the item render state and the
interpolated camera-relative position, then submits them through
`EntityRenderDispatcher` to the same feature collector as ordinary entities.
At `f4d011e2`, Radiant's layer 3 pickups use the dropped-item RenderPearl
pipelines for baked quads, foil and built-in models. Radiant keeps the two
legacy foil draws and submits the pickup draws after block damage, at their
1.8.9 comparison order. Pickup pose, lighting, blend, culling and depth state
are inherited from the captured item draw.

The local fixtures added a pickup-only phase and initialized each pickup
source's previous position because the source never joins the fixture world.
The `special-items-visible` fixture in `run-gfipo4gl` matched 184/184 frames
(46 per configuration). The isolated creeper skull phase changed 435 to 576
OpenGL pixels in the fixture area and expiry restored the baseline in every
mode. Vulkan validation reported zero errors.

The first `dropped-items` run, `run-vz32wt19`, showed two shadow differences
and two one-level differences on enchanted glass. With the source position
initialized, `run-23sphb_b` matched 213/246 frames across all four modes.
The saved mismatch pairs differ in the shadow beneath the pickup. The same
shadow difference reproduced with `5f4e7d09`'s native pickup renderer in
`run-4l6y71vp` (36/45 frames matched in display-list regions mode). Both
initialized runs reported zero Vulkan validation errors.

The `dropped-items-pickup-models` variant in `run-itqibg5v` disabled the
pickup's shadow in both backends and kept ordinary drop shadows. It matched
247/247 frames, with 62 each for display lists, display lists with regions and
VBOs, and 61 for VBOs with regions. The isolated enchanted glass pickup
changed 119 to 179 OpenGL pixels in the fixture area. Expiry restored the
baseline in every mode. The run reported zero differing RGB pixels and zero
Vulkan validation errors.

Production `check.py` at `f4d011e2` matched 101/101 populated frames in
`run-vph2z7jl` before the fixtures and 115/115 in `run-oca3nozy` after restoring
production classes. Both runs covered all four configurations with zero
differing pixels and zero Vulkan validation errors.
