# Skull block entities

At `8f7c147b`, Vulkan captures the placement, rotation, and texture from the OpenGL draw. The breaking pass uses the
OpenGL cull state alongside its texture transform, blend, and depth bias.

The fixture (`run-a65wlymd`) matched all 246 populated frames across the four configurations. It exercised a partly
occluded floor-mounted player head, a wall-mounted zombie head, and breaking stages 0, 4, and 9 on both heads before
clearing the overlays. The production rebuild and check (`run-61a9xhmh`) matched all 68 populated frames with zero
differing pixels and zero Vulkan validation errors.

Reproduce the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/skull.init.gradle --warmup 2 --seconds 2`.
