# Ender Dragon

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

### Next-session checks

Port the spinning End Crystal model and verify it at the healing beam endpoint.
