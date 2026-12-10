# Experience orbs and pickups

At `3f87954d`, `RenderXPOrb` submits its camera-facing quad with the resolved sprite, animated tint and lightmap coordinates. Vulkan executes it in the same order as the OpenGL reference, including when `EntityPickupFX` renders it during layer 3. Orb shadows and flames reuse the textured shadow and flame submissions.

All 148 populated frames in `run-ejd3emc7` matched with zero differing RGB pixels and zero Vulkan validation errors across display lists and VBOs with render regions off and on. The fixture exercised different XP icon sizes, bright and dim lightmap samples, animated tint on stationary orbs, partial occlusion by a sandstone post, a burning orb and an isolated pickup. The bright orb crops each showed three distinct tint samples in every mode. The isolated pickup changed 393 to 404 pixels in its crop compared with the expired phase.

Reproduce the fixture in this checkout with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/experience-orbs.init.gradle --warmup 1 --seconds 2`.

After restoring production classes with `python renderer-port/tools/check.py`, run `run-uogzm2ia` matched all 120 populated frames with zero validation errors.

### Next-session checks

Port arrows through `RenderArrow`, including pickups through `EntityPickupFX`. Compare the texture, orientation, shake animation and opaque terrain occlusion.

## RenderPearl submission

At `1c7ec151`, `ItemFeatureRenderer` submits world orbs and layer 3 pickups through RenderPearl with the captured sprite, tint, lightmap coordinates and fog. Minecraft 26.3 submits the billboard as custom geometry with the translucent entity render type. Radiant selects the opaque or source-alpha pipeline from the OpenGL blend state at submission time. Both pipeline variants use back-face culling, LEQUAL depth testing and depth writes to preserve Radiant's orb appearance and occlusion.

The production `check.py` run at `1c7ec151` matched all 106 populated frames in `run-u7cx2do7`. The orb fixture matched all 141 populated frames in `run-tkbmdbb5`, including 69 frames with world orbs and 36 with the isolated pickup. Both runs covered display lists and VBOs with render regions off and on and had zero differing RGB pixels and zero Vulkan validation errors.

After restoring the production classes, `check.py` matched all 104 populated frames in `run-008k_ptd` at the same renderer commit, with zero differing RGB pixels and zero Vulkan validation errors in all four configurations.

The fixture enabled source-alpha blending explicitly for the pickup and logged that state in every mode. The pickup changed 395 to 404 pixels in its crop compared with the expired phase. The world orbs exercised different sprite sizes, bright and dim lightmap samples, a burning orb and partial occlusion by sandstone. In every mode, the bright orb crops showed at least two tint samples.

Reproduce with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/experience-orbs-blend.init.gradle --warmup 1 --seconds 2`. The local fixture wraps the pickup draw with RGB blend factors `SRC_ALPHA, ONE_MINUS_SRC_ALPHA` and alpha factors `ONE, ZERO`.
