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

### End Crystal model

At `229c60f0`, the crystal submits its textured base and rotating nested parts at the healing beam endpoint. All 47
crystal-phase samples matched OpenGL across the four configurations in `run-1jg38zqm` and `run-a14h7h9s`. The
production check (`run-2w3mo5ph`) matched all 117 populated frames with zero differing pixels and zero Vulkan
validation errors.

Before the crystal spawned, the first run's VBO-with-regions sample 12 differed by one red and blue level on 46
dragon pixels. The matching captures are in `run/benchmarks/terrain-pair-16460793137962534359`. The repeat matched
all 87 VBO-with-regions populated frames. The intermittent dragon eye difference remains open.

Reproduce the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/ender-crystal.init.gradle --warmup 2 --seconds 2`.

### Next-session checks

Port chest block entities and verify single and double models, lid motion, and breaking overlays. Revisit the
intermittent dragon eye difference with a fixture that records the exact sampled wing pose.
