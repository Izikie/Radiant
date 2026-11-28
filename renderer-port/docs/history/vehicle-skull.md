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
