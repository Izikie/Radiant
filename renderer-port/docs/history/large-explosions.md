# Layer 3 explosion billboards

At `e1199593`, `EntityLargeExplodeFX` submits its textured quad with the resolved texture frame, tint and packed lightmap coordinates. Vulkan draws it in the existing layer 3 submission order with pickup effects, preserving the reference depth test and alpha test.

All 150 populated frames in `run-obbab7mr` matched with zero differing RGB pixels and zero Vulkan validation errors across display lists and VBOs with render regions off and on. The fixture sampled three differently tinted billboards at two ages and let normal particle updates expire them. The sandstone post partly occluded one billboard. The first age changed 3,737 to 4,939 OpenGL pixels in the fixture area, the later age changed 8,525 to 11,075 more pixels relative to the first, and expiry restored the baseline in that area in all four modes.

Reproduce the fixture in this checkout with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/large-explosions.init.gradle --warmup 1 --seconds 2`.

After restoring production classes with `python renderer-port/tools/check.py`, run `run-5t7sn0t7` matched all 121 populated frames with zero validation errors.

## RenderPearl

At `1fd4a73c`, layer 3 explosions use RenderPearl sampled textures and indexed quads. Minecraft 26.3's `HugeExplosionParticle` selects its sprite by age and submits to the opaque particle layer. `QuadParticleFeatureRenderer` stages the vertices and binds the particle texture and lightmap for the indexed draw. Radiant keeps the legacy layer 3 order before translucent terrain, the explosion sheet and UVs, and the captured alpha test. It reuses the RenderPearl pipelines with depth writes and back-face culling, selecting the blended variant when OpenGL has blending enabled. The legacy vertex format stores `.lightmap(0, 240)` as the sampled coordinates `(240, 0)`.

The daylight fixture (`run-0axtk5fj`) matched 52/52 populated frames, including 20 with visible explosions. It showed three tinted billboards at two animation ages, alpha cutouts and normal expiry. The second age left enclosed background pixels in all four configurations, and expiry restored the fixture area to baseline.

The controlled lightmap fixture (`run-poromg89`) matched 148/148 populated frames, including 51 with visible explosions. It set lightmap texel `(240, 0)` to RGB `(55, 111, 175)`. At both ages, every pixel that changed from baseline in the sampled fixture area carried that tint within rounding. The fixture logged an alpha cutoff of `0.1` and exercised opaque draws at the first age and blended draws at the second. Both fixture runs had zero differing RGB pixels and zero Vulkan validation errors across display lists and VBOs with render regions off and on.

Reproduce the controlled lightmap fixture in this checkout with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/large-explosions-night.init.gradle --warmup 1 --seconds 2`.

After restoring production classes, `check.py` passed at `1fd4a73c` (`run-xuv_4o18`). All 102 populated frames matched across the four configurations with zero differing RGB pixels and zero Vulkan validation errors.
