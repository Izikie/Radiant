# Arrows and pickups

At `17eea5b9`, `RenderArrow` submits the two end faces and four shaft faces with their current poses, texture, normals and lightmap coordinates. Vulkan preserves their OpenGL order for world arrows and for arrow pickups rendered by `EntityPickupFX`. Burning arrows use the shared flame submissions.

All 149 populated frames in `run-viso4g70` matched with zero differing RGB pixels and zero Vulkan validation errors across display lists and VBOs with render regions off and on. The fixture exercised distinct yaw and pitch, dim and bright lighting, shake animation, an arrow behind a sandstone post, a burning arrow and an isolated pickup. The two shake crops showed three to four distinct samples in every mode. The isolated pickup changed 637 to 675 pixels in its crop compared with the expired phase.

Reproduce the fixture in this checkout with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/arrows.init.gradle --warmup 1 --seconds 2`.

After restoring production classes with `python renderer-port/tools/check.py`, run `run-mu41711x` matched all 122 populated frames with zero validation errors.

### Next-session checks

Port the layer 3 explosion billboards from `EntityLargeExplodeFX` and compare their animation, tint, lightmap and depth through expiry. Footsteps, mob appearance and other entity renderers still need parity.

## RenderPearl submission

At `358858e3`, `ItemFeatureRenderer` submits world arrows and layer 3 pickups through RenderPearl. Minecraft 26.3 submits the animated arrow through `ModelFeatureRenderer` with the culled entity cutout pipeline. Radiant feeds its six legacy faces and their captured poses, texture, normal-derived lighting, lightmap coordinates and fog into the shared cutout pipeline. When OpenGL blending is enabled at submission, Radiant uses the source-alpha variant. Both pipelines use back-face culling, LEQUAL depth testing and depth writes.

The production `check.py` run at `358858e3` matched all 100 populated frames in `run-aqhcs0y5`. The arrow fixture matched all 141 populated frames in `run-h5fw51fu`, including 48 measured frames with world arrows and 24 with the isolated blended pickup. Both runs covered display lists and VBOs with render regions off and on and had zero differing RGB pixels and zero Vulkan validation errors.

The fixture exercised distinct yaw and pitch, bright and dim lightmap samples and a burning arrow. The two shake crops each showed three distinct samples in every configuration. The sandstone post crop over the occluded arrow stayed identical to the empty scene. The isolated pickup changed 657 to 680 pixels in its crop compared with the expired phase.

Reproduce with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/arrows-blend.init.gradle --warmup 1 --seconds 2`. The local fixture enables RGB blend factors `SRC_ALPHA, ONE_MINUS_SRC_ALPHA` and alpha factors `ONE, ZERO` during the isolated pickup phase.

After restoring the production classes, `check.py` matched all 99 populated frames in `run-fym_k3c1` at the same renderer commit, with zero differing RGB pixels and zero Vulkan validation errors in all four configurations.
