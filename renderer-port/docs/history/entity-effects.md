# Entity shadows and fire

At `3c115be1`, the world entity render pass submits the shadow and fire meshes produced by `Render`. The shared feature draw preserves entity order, block-derived shadow geometry and light tint, flame billboarding and animated atlas UVs, and the depth behavior of each draw.

All 240 populated frames in `run-_scvlhix` matched same-frame OpenGL with zero differing RGB pixels and zero Vulkan validation errors across display lists and VBOs with render regions off and on. The fixture used two adult pigs and a baby pig at different heights and light levels, with a sandstone post in the scene. It toggled shadows, ignited and extinguished the pigs, and removed them. OpenGL changed between 26,664 and 26,705 pixels when enabling shadows, and the extinguished captures matched their shadows-only captures. Burning captures changed as the atlas animated. Two removal captures had 41 one-level differences along a terrain edge relative to the earlier baseline. Those pixels matched Vulkan in the same frame.

Reproduce the fixture in this checkout with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/entity-effects.init.gradle --warmup 2 --seconds 2`.

The production rebuild and comparison from `python renderer-port/tools/check.py` matched all 124 populated frames in `run-xsc8kq16` with zero differing RGB pixels and zero Vulkan validation errors.

### Next-session checks

Port the base living-entity model draw from `RendererLivingEntity.renderModel` and compare posed adult and child geometry, lightmap, and cutouts. Compare damage tint, translucency and render layers before claiming parity for living entities.

## RenderPearl entity shadows

In 26.3, `EntityRenderDispatcher` submits shadow pieces to
`ShadowFeatureRenderer`, which builds textured quads for the translucent
`entity_shadow` pipeline with depth testing enabled and depth writes disabled.
Radiant submits its captured 1.8.9 shadow quads through RenderPearl in the main
pass in the existing entity and layer 3 pickup order. The pipeline uses
Radiant's forward-depth comparison, alpha test, fog and source-alpha blend.
The captured vertices retain the 1.8.9 block bounds, opacity and 1/64-block lift.

The first RenderPearl draw at `dd7a988e` retained a missing pickup shadow in
`run-jt46yms_`, with a maximum channel error of 67. The trace in
`run-6yrtrgac` showed that enchanted glass foil re-enabled OpenGL lighting
while color material was disabled. OpenGL used a diffuse material alpha of
0.5 while the captured quads had vertex alpha near 27/255. That lower alpha
caused Vulkan's alpha test to discard the shadow. At `03c401fc`, Radiant
feeds the captured diffuse material alpha into the RenderPearl draw when
lighting is enabled and color material is disabled.

The shadow-enabled `dropped-items` fixture matched all 184 populated frames
in `run-mvklvxbj`, 46 per terrain configuration. During overlap or pickup
phases, saved shadows darkened 137 to 144 floor pixels beneath the enchanted
glass pickup. Those pixels matched Vulkan in every configuration.

The `item-shadows` fixture matched all 146 populated frames in
`run-9r4e2zi9`. Enabling shadows darkened 385 pixels near the floor seam,
504 beneath the gold stack and 104 beneath the raised chest. The isolated
pickup darkened 204 to 209 pixels, and the area behind the sandstone post
showed no darkening in any configuration.

The `entity-effects` fixture matched all 237 populated frames in
`run-lo2zsdjh`, including the burning and extinguished phases. For each
configuration, enabling the three pig shadows darkened 9,475 pixels
that were stable within both the baseline and shadows-only captures.
All three fixtures covered display lists and VBOs with render regions off
and on. They reported zero differing RGB pixels and zero Vulkan validation
errors.

After restoring production classes, `python renderer-port/tools/check.py`
at `03c401fc` matched all 102 populated frames in `run-fs2l88vc` across all
four configurations with zero differing RGB pixels and zero validation errors.

## RenderPearl entity fire

In 26.3, `EntityRenderDispatcher` queues flame submissions in the solid
feature collection. `FlameFeatureRenderer` builds layered, camera-facing
quads with alternating fire sprites and submits them to `entity_cutout_cull`
on the block atlas. At `8e579d56`, Radiant submits flame quads through
RenderPearl with an opaque color target, alpha cutout, back-face culling and
depth writes. It feeds the pipeline Radiant's captured billboard transform,
atlas UVs and mip state, fog, alpha reference and lightmap. That preserves
the 1.8.9 placement and lighting, including the lightmap used by layer 3
pickups, where 26.3 sets block light to 15 for flame vertices.

The `entity-effects` fixture matched all 238 populated frames in
`run-wxc9mzkr`. Each configuration sampled three burning pigs and repeated
the comparison after extinguishing them. The `item-fire` fixture matched
all 192 populated frames in `run-02q9kk0u`. Captures showed three distinct
animation frames in each configuration for the stationary flame below gold,
the partially occluded flame and the isolated pickup. The isolated pickup
crop differed from the expired crop by 1,071 to 1,217 pixels. Each mode also
logged a frame with item submissions and no terrain submissions.

Both fixtures covered display lists and VBOs with render regions off and on.
They reported zero differing RGB pixels and zero Vulkan validation errors.
Run each fixture with `python renderer-port/tools/terrain_parity.py run` and
`--init-script renderer-port/local/parity/fixtures/<fixture>.init.gradle --warmup 2 --seconds 2`.

After restoring production classes, `python renderer-port/tools/check.py`
at `8e579d56` matched all 101 populated frames in `run-5xt9ntyq` across all
four configurations with zero differing RGB pixels and zero validation errors.
