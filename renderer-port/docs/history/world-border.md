# World border

At `7ad19f64` the Vulkan preview draws the world border after precipitation and before translucent terrain. Radiant supplies the camera-relative face vertices, scrolling UVs, status color and distance fade from the same call that draws the OpenGL border. Vulkan prepares the texture and mesh before rendering, then uses additive blending, the alpha test, fog and a read-only depth test.

On the RX 7900 XT at 854 × 480, all 426 same-frame RGB comparisons in `run-8a9hrxl7` were exact, including 313 with visible terrain. Display lists and VBOs each ran with render regions off and on. The face distances of 8.5 and 28.5 blocks produced fade factors of 0.760 and 0.365. A corner 7.5 blocks away showed both faces through stained glass. A second corner exercised late clouds in frames with no terrain submissions. At 159.5 blocks, the border was outside the 128-block range. Consecutive captures from the stationary near-face camera showed the forcefield scrolling.

Omitting the Vulkan border in `run-dk2lt3rz` changed 8,178,652 pixels. Drawing it after translucent terrain in `run-2yt6h8b9` changed 1,796,124. Both controls matched outside the border range. All four fixture runs and both controls reported zero Vulkan validation errors.

The empty-terrain corner exposed cloud ordering that depended on the presence of a terrain submission. The preview now takes the order from the actual cloud pass. Two further pixels where the border met the floor exposed a depth-format difference. At the left pixel, unbiased depths matched. OpenGL's constant offset moved the border 12 D24 steps closer. A separate OpenGL probe reproduced that offset at five window depths from 0.0625 to 0.875. The AMD OpenGL comparison path applies the measured constant in the fragment shader when Vulkan selects a D32 floating-point target.

After the fixture, the production rebuild and ordinary route in `run-b5lo5_p_` matched all 122 populated comparisons across the four modes, with zero differing pixels and zero validation errors.

To repeat the fixture in this checkout, run `python renderer-port/tools/terrain_parity.py run --warmup 2 --seconds 4 --init-script renderer-port/local/parity/fixtures/world-border.init.gradle`. Rebuild production classes with `python renderer-port/tools/check.py` afterward.

### RenderPearl submission

At `ec791378`, the world border uses a RenderPearl position-and-UV quad pipeline, a sampled forcefield texture, a draw uniform and shared sequential quad indices in the main world render pass. Radiant captures camera-relative vertices and scrolling UVs from OpenGL. The uniform carries the status tint, distance fade, transform, fog and alpha cutoff. The pipeline uses source-alpha additive RGB blending and read-only depth testing, with the measured D24 offset when comparing AMD OpenGL against a D32 Vulkan target.

The 26.3 classic path submits weather and the border after translucent terrain. Radiant submits the border between weather and translucent terrain so stained glass composites over the forcefield, as measured by the ordering control above.

The fixture in `run-nohgrb71` matched all 420 comparisons, including 308 populated frames, across display lists and VBOs with render regions off and on. All 200 frames sampled in the near, far and corner capture phases matched. The 8.5- and 28.5-block views exercised fade factors of 0.760 and 0.365, and consecutive stationary views showed the forcefield scrolling in each configuration. The 7.5-block glass corner showed two border faces behind stained glass and depth occlusion where the border met the stone floor. The out-of-range view at 159.5 blocks had zero fade. The run reported zero differing RGB pixels and zero Vulkan validation errors.

The production `check.py` passed 95/95 populated frames before the fixture (`run-qdy8tqq6`) and 107/107 after rebuilding production classes (`run-nrjyabyx`). Both runs covered all four configurations with zero differing RGB pixels and zero Vulkan validation errors.

### Next-session checks

Start the block selection outline at the two calls to `RenderGlobal.drawSelectionBox` in `EntityRenderer.renderWorldPass` and compare 26.3's `LevelRenderer.submitBlockOutline`. Capture a selected block with partial bounds and an occluded edge, then move the crosshair off the block. Verify the two-pixel line coverage, depth test and blending in all four terrain configurations.
