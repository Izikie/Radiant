# Block selection outline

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
