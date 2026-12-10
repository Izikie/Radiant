# Boat hull, minecart body, and wither skull models

At `792b5c89`, the boat hull, minecart body, and wither skull submit through the existing textured model path.
The submission uses the legacy pose, bound texture, lightmap, and cull state at each draw.

The focused fixture (`run-4rp5yg2i`) matched all 27 populated frames across display lists and VBOs with render
regions on and off. The captures show a boat hull, an empty minecart on rails, and regular and invulnerable wither
skulls. The four runs reported zero differing pixels and zero Vulkan validation errors.

Reproduce with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/vehicle-skull.init.gradle --warmup 2 --seconds 4`.

The production check (`run-gi9u8fff`) rebuilt the production client and matched all 44 populated frames across the
four configurations with zero differing pixels and zero Vulkan validation errors.

At `4fcbca08`, baked minecart display blocks submit the same quads, pose, brightness, and normals used by OpenGL.
Vulkan samples the shared block atlas with mip filtering. The focused furnace display-block fixture (`run-_8u5jqv5`)
matched all 26 populated frames across the four configurations, with zero differing pixels and zero Vulkan
validation errors.

Reproduce with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/minecart-contents.init.gradle --warmup 2 --seconds 4`.

The production check (`run-eig27kuw`) matched all 44 populated frames across the four configurations, with zero
differing pixels and zero Vulkan validation errors.

At `62900a09`, the flashing TNT minecart submits its untextured block overlay with the legacy source-alpha and
destination-alpha blend factors. The focused TNT minecart fixture (`run-1b6rtpag`) matched 28 of 28 populated
frames across the four configurations with zero differing pixels and zero Vulkan validation errors. The fixture
holds the client fuse at 80 during capture to keep the flash visible.

Reproduce with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/minecart-flash.init.gradle --warmup 2 --seconds 4`.

The production check (`run-jnbpdgk0`) matched all 43 populated frames across the four configurations with zero
differing pixels and zero Vulkan validation errors.

The spawner minecart fixture (`run-sramwppa`) matched all 72 populated frames across the four configurations
at `ee793d0a`, with zero differing pixels and zero Vulkan validation errors. It verified the existing
baked cage and normal living-entity submissions for a spinning pig preview. The display-list captures
are in `run/benchmarks/terrain-pair-8159775787341669615`.

Reproduce with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/minecart-spawner.init.gradle --warmup 2 --seconds 4`.

## RenderPearl boat hull

At `803ddcac`, `RenderBoat` submits its five hull parts through RenderPearl's opaque entity-model pipeline.
The 26.3 `AbstractBoatRenderer` submits the textured model after applying yaw and damage rocking. Radiant
captures its existing five-part hull at the same point in the draw, using the 1.8.9 geometry, texture, pose,
lightmap, and cull state.

The focused fixture (`run-i36oiy__`) matched 227 of 227 populated frames with zero differing RGB pixels and
zero Vulkan validation errors across all four configurations. The hull contributed visible pixels in 224
frames, with 165 at rest and 59 rocking. In every configuration, the fixture alternated the hit direction,
captured both signs of the rocking angle, and logged all five hull parts drawing through RenderPearl.

Reproduce with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/boat-hull.init.gradle --warmup 2 --seconds 8`.
Run `python renderer-port/local/parity/fixtures/verify-boat-hull.py <run-directory>` to verify the visible hull,
rocking angles, draw path, and saved RGB pairs.

Production `check.py` matched 110 of 110 populated frames (`run-xigflvk4`). After the fixture run, it
rebuilt production classes and matched 109 of 109 populated frames (`run-wvoxng68`). Both runs covered
all four configurations with zero differing RGB pixels and zero Vulkan validation errors.

## RenderPearl minecart body

At `c5fa2d59`, `RenderMinecart` submits all six legacy body parts through RenderPearl's opaque entity-model
pipeline. The 26.3 `AbstractMinecartRenderer` applies the rail pose and damage rocking, submits any display
block, and then submits the textured body. Radiant captures the body at that point with the 1.8.9 geometry,
including the inner floor, texture, pose, lightmap, and cull state.

The focused fixture (`run-v3aj4lc_`) matched 235 of 235 populated frames with zero differing RGB pixels and
zero Vulkan validation errors across all four configurations. The body contributed visible pixels in 161
frames at rest and 55 while rocking. Each configuration captured both hit directions and both signs of
the rocking angle. The fixture verified all six body draws through RenderPearl and compared 120 saved RGB pairs.

Reproduce with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/minecart-body.init.gradle --warmup 2 --seconds 8`.
Run `python renderer-port/local/parity/fixtures/verify-minecart-body.py <run-directory>` to verify visible body
pixels, rocking angles, the draw path, and saved RGB pairs.

Production `check.py` matched 100 of 100 populated frames (`run-wy6jlodz`). After the fixture run, it
rebuilt production classes and matched 110 of 110 populated frames (`run-tgovyn3e`). Both runs covered
all four configurations with zero differing RGB pixels and zero Vulkan validation errors.

## RenderPearl wither skull model

At `0d5e3ccb`, `RenderWitherSkull` submits the skull through RenderPearl's opaque entity-model pipeline.
The 26.3 `WitherSkullRenderer` submits its textured head model after applying the projectile pose and choosing
the regular or dangerous texture. Radiant captures the 1.8.9 head at that point with its interpolated yaw and
pitch, bound texture, lightmap, and disabled culling.

The focused fixture (`run-y612mzvq`) matched 248 of 248 populated frames with zero differing RGB pixels and
zero Vulkan validation errors across all four configurations. The regular and invulnerable skulls both
contributed visible pixels in 222 frames. The fixture confirmed that each skull used the opaque RenderPearl
pipeline and compared 126 saved OpenGL and Vulkan RGB pairs.

Reproduce with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/wither-skull.init.gradle --warmup 2 --seconds 8`.
Run `python renderer-port/local/parity/fixtures/verify-wither-skull.py <run-directory>` to verify both variants,
the RenderPearl draws, and the saved RGB pairs.

Production `check.py` matched 101 of 101 populated frames (`run-v5k648ec`). After the fixture run, it
rebuilt production classes and matched 105 of 105 populated frames (`run-q2ry_gz8`). Both runs covered
all four configurations with zero differing RGB pixels and zero Vulkan validation errors.
