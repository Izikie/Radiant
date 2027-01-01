# Block selection outline

## Current state

The Vulkan outline covers the first bottom edge at both glowstone gallery poses.
The native Bresenham draw replaces one opening column or row at a half-pixel tie.
See [glowstone corner coverage](#glowstone-corner-coverage) for the regression fixtures.
The extension-disabled slab fixture matches during warmup and after terrain appears.
See [slab warmup coverage](#slab-warmup-coverage) for the forced-fallback comparison.

At `6bd11fbe`, Radiant supplies the Vulkan pass with the expanded camera-relative bounds from `RenderGlobal.drawSelectionBox`. The preview draws the twelve edges after opaque terrain and before weather. The RX 7900 XT uses two-pixel Bresenham lines with depth testing and 40% black blending. The comparison replays Radiant's OpenGL draw into the same-frame reference. The [forced fallback sweep](world-rendering-sweep.md#line-rasterization-without-the-extension) at `78e161d5` matched all 55 populated frames. Four outline pixels differed in one display-list warmup frame with zero visible terrain.

All 146 populated RGB comparisons in `run-y3ev8nx6` matched at 854 × 480 with zero validation errors across display lists and VBOs, each with render regions off and on. The crosshair hit a quartz slab with bounds (0,193,4) to (1,193.5,5), with sandstone in front of part of its outline. Tilting from 18 to 7 degrees produced a logged miss. The final fixture refreshed the terrain visibility list during warmup. All four modes had visible terrain in both measured phases.

Omitting only the Vulkan outline in `run-ahn52mrz` changed 242 pixels per selected sample, totaling 4,356. At column 420, the exposed edge covered rows 234 and 235. The control recorded zero differences after the crosshair moved off the slab. To reproduce the positive fixture, run `python renderer-port/tools/terrain_parity.py run --warmup 3 --seconds 3 --init-script renderer-port/local/parity/fixtures/block-outline.init.gradle`. Run `python renderer-port/tools/check.py` afterward to restore production classes.

After restoring production classes, the ordinary route in `run-e58ga9r8` matched all 122 populated comparisons with zero differing pixels and zero validation errors.

## RenderPearl submission

At `6cc0da09`, the pipeline submits the edges of Radiant's camera-relative selection bounds in order through RenderPearl. Minecraft 26.3's `LevelRenderer.submitBlockOutline` submits shape edges through `ShapeOutlineFeatureRenderer` and uses shader-expanded `LINES`. Radiant uses RenderPearl's `DEBUG_LINES` and two-pixel Vulkan Bresenham rasterization to reproduce OpenGL's aliased coverage. The pipeline retains Radiant's fog, 40% black blend, and less-or-equal depth test with depth writes disabled. On devices without the line-rasterization extension, the shader offsets two one-pixel lines along the minor window axis. That fallback remains unverified.

The ordinary production check matched 107/107 populated frames in `run-p0ia5idq`. The slab fixture in `run-l_f4u10p` matched 149/149 populated frames. Each of the four terrain configurations included nine measured frames with the crosshair on the half-height quartz slab behind sandstone and nine with the crosshair off the slab. Both runs reported zero differing RGB pixels and zero Vulkan validation errors.

The list-regions omission control in `run-1vccx04a` changed 241 pixels per selected sample. At column 420, the exposed edge covered rows 234 and 235, with OpenGL RGB `(141, 140, 136)` over an unoutlined background of `(235, 233, 226)` on row 234. The VBO-regions depth control in `run-s9g9ypwo` changed 707 pixels per selected sample when the comparison outline bypassed the depth test, exposing lines over the foreground terrain and slab. Both controls returned to zero differences after the crosshair moved off the slab and reported zero validation errors.

After restoring production classes, `check.py` matched 106/106 populated frames at `6cc0da09` in `run-qsuei88p` across all four configurations, with zero differing RGB pixels and zero Vulkan validation errors.

### Next-session checks

Port `VulkanBlockDamagePipeline` through RenderPearl using `LevelRenderer.submitBlockDestroyAnimation` and `RenderGlobal.drawBlockDamageTexture` as references. Exercise multiple crack stages, check the overlay against the selected block and adjacent terrain, then clear the damage and compare again.

## Glowstone corner coverage

The fixed gallery at 854 × 480 uses yaw 18.975° and pitch 4°. It selects glowstone at
(-2, 194, 5) from camera position (0.5, 193, 0.5). At (479, 254), OpenGL applies the
first bottom-edge blend and the vertical-edge blend. The 743 × 481 pose uses yaw 16.13°
at the same pitch and camera position, selects glowstone at (-1, 194, 5), and overlaps
the edges at (383, 257). Reproduce the poses with the local `block-gallery-fixed.init.gradle`
and `block-gallery-odd-fixed.init.gradle` fixtures.

The [original corner probes](archive/block-selection-outline-corner-probes.md) isolated the
first bottom edge using per-edge color and a depth-bypass control. The single-edge sweeps
at 854 × 480 (`run-okry2l_1`) and 743 × 481 (`run-whqm6apg`) isolated 12 angles. At each
one Vulkan missed the upper pixel of the opening column and matched the next three columns.

At `657a7ba1`, the native RenderPearl draw keeps each original edge and can add a
pixel-aligned two-pixel segment. The shader selects an opening sample when its center
precedes the endpoint, the endpoint lies in its diamond, and the minor coordinate
lies within half a subpixel of a half-pixel boundary on the eight-bit grid. The short
segment replaces coverage in that one major-axis sample at the endpoint depth and fog.
Both primitives use the same pipeline and blend in edge submission order.

The display-list render-regions sweeps matched 256/256 comparisons at 854 × 480
(`run-ylz1akpi`) and 290/290 at 743 × 481 (`run-r5ehorbl`), with zero Vulkan validation
errors. The sweeps advanced in 0.01° yaw steps from 18.60° to 20.19° and from 15.60° to
16.99°, respectively.

At `657a7ba1`, the fixed-pose fixtures matched all comparisons across the four terrain
configurations with zero Vulkan validation errors. At 854 × 480, `run-4j3ayg5m` matched
146/146 comparisons, including 56 frames with glowstone selected. At 743 × 481,
`run-2u3je845` matched 149/149 comparisons, including 58 frames with glowstone selected.

Production `check.py` at `657a7ba1` matched 94/94 populated frames in `run-6nsmvm1m`
and 95/95 after the fixtures in `run-m0iyhc_p`. Both runs used all four configurations
and recorded zero differing RGB pixels and zero Vulkan validation errors.

## Slab warmup coverage

The forced-fallback baseline (`run-ej246t6z`) reproduced the four slab differences in
display lists with and without render regions and in VBOs with render regions. The dense
display-list replay (`run-q9yl0779`) reproduced them on seven consecutive frames before
terrain appeared. At 854 × 480, the quad cut off one of the two fragments at image
coordinates (390, 265) and (391, 264) on the near-diagonal bottom edge. The vertical
edge crossed a half-pixel tie and moved one fragment from (463, 253) to (461, 253).

At `b4e401ba`, the fallback quad extends past each endpoint along the projected slope.
The outline selects the two minor-axis pixels with endpoints rounded to the eight-bit
subpixel grid. The diamond-exit test, depth and fog interpolation use the original
projected endpoints.

Run `python renderer-port/tools/terrain_parity.py run --warmup 2 --seconds 2 --init-script renderer-port/local/parity/fixtures/slab-trace.init.gradle`
to reproduce the dense fixture. Its init script loads the slab scene, disables the
optional line extension and requests 20 consecutive comparisons when the player reaches
the slab camera position. The trace logs OpenGL outline feedback for sampled frames.
At `b4e401ba`, `run-_kx1_i7i` matched 167/167 comparisons, including 86 populated
frames, with zero differing RGB pixels and zero Vulkan validation errors. Each mode
matched seven slab outline frames before terrain appeared and also matched with terrain
visible and with the crosshair off the slab.

Production `check.py` at `b4e401ba` matched 94/94 populated frames across all four
configurations with zero differing RGB pixels and zero Vulkan validation errors
(`run-bds61eiy`).
