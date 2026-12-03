# Seeded overworld stars

At `bcb460c6` the Vulkan sky uses Radiant's 780 seeded star quads, the celestial transform and the same rain-adjusted brightness as OpenGL. Like 26.3's star pass, the draw uses a vertex buffer and shared quad indices. It runs between the moon and lower horizon draws. The comparison replays the active OpenGL star VBO or display list in the same frame.

On the RX 7900 XT at 854 × 480, all 183 star-fixture samples and all 172 ordinary-route samples matched across the four terrain configurations. The fixture rotated the camera at midnight, dawn and dusk, with clear sky, partial rain, full rain and the stars setting disabled. Omitting only the Vulkan star draw changed 9,034 pixels across the samples. All samples with full rain or stars disabled still matched in that control.

A separate run switched from display lists to VBOs and back during the night. Each switch rebuilt all 3,120 star vertices, and all 46 samples matched. All nine positive runs reported zero differing pixels and zero Vulkan validation errors. The production client was rebuilt after the last fixture.

Local logs under `renderer-port/local/parity/runs/` are `run-m3t8y756` (star fixture), `run-m57aq6h1` (omission control), `run-z6j2xghq` (ordinary route) and `run-onidtdzx` (live switch). Repeat the star fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/stars.init.gradle --seconds 6`.

## RenderPearl stars pipeline

In 26.3, `SkyRenderer.renderStars` binds a persistent position buffer and
sequential quad indices, then draws through the `STARS` pipeline on the sky
pass. The dynamic transform and color carry the celestial rotation and
star brightness, and the pipeline uses source-alpha additive RGB blending.

At `0e59c93c`, RenderPearl draws Radiant's 780 captured quads between the moon
and the lower horizon. Its index buffer uses the same quad diagonal as the
OpenGL reference. The dynamic uniform supplies the captured projection-model-view
matrix and rain-adjusted brightness. The vertex buffer is replaced when OpenGL
rebuilds the star geometry.

Production `check.py` passed 108/108 populated frames in `run-o45y_cjh` with zero
differing pixels, zero maximum RGB channel error and zero Vulkan validation errors.
The fixture at `renderer-port/local/parity/fixtures/stars-renderpearl.init.gradle`
passed 221/221 populated frames in `run-ea634lhg` with zero differing pixels
and zero Vulkan validation errors across display lists and VBOs with render
regions on and off. OpenGL readbacks confirmed 183 to 315 retained star pixels
per frame in 166 samples across dusk, midnight and dawn. Full rain and disabled
stars produced no star draw in the sampled frames. Both live switches in each
configuration rebuilt all 3,120 vertices, with 57 exact frames showing stars
after the switches.

After removing the fixture overrides, production `check.py` passed 107/107
populated frames in `run-iv5d2d5v` with zero differing pixels, zero maximum
RGB channel error and zero Vulkan validation errors.

