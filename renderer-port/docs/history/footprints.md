# Layer 3 footprints

At `530fdfb4`, `EntityFootStepFX` submits its ground-aligned textured quad with the resolved world light tint and age-dependent opacity. Vulkan draws it in layer 3 order with the OpenGL alpha test, blend and depth writes.

All 198 populated frames in `run-8e8cf5fo` matched with zero differing RGB pixels and zero Vulkan validation errors across display lists and VBOs with render regions off and on. The fixture sampled three placements with world light brightness of approximately 1.00, 0.62 and 0.50. It compared their initial opacity, their fade after 166 ticks, and their removal through normal updates. All 994 footprint pixels returned to baseline in each mode. Two render-region runs had one-level color changes elsewhere in the cross-frame OpenGL captures. Those pixels matched Vulkan in the same frame.

Reproduce the fixture in this checkout with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/footprints.init.gradle --warmup 2 --seconds 2`.

After restoring production classes with `python renderer-port/tools/check.py`, run `run-x8bhx8cj` matched all 122 populated frames with zero validation errors.

## RenderPearl

At `0e4c9c42`, the footprint uses a RenderPearl translucent pipeline, a sampled footprint texture and an indexed quad draw in the existing layer 3 submission sequence. Minecraft 26.3's `SubmitNodeCollection` queues translucent quad particles in `afterTerrain`. `QuadParticleFeatureRenderer` stages vertices by layer, binds the particle texture and lightmap, and issues indexed draws. Radiant feeds its resolved world brightness and age-dependent opacity through the captured vertex colors. It retains the 1.8.9 draw order before translucent terrain and uses source alpha and one minus source alpha for both color and alpha, with the captured alpha test and depth writes.

The footprint fixture (`run-5ivjfl49`) matched 68/68 populated frames with zero differing RGB pixels and zero Vulkan validation errors. Each of the four configurations captured two samples per measured phase. All three placements were visible at brightness values of 1.00, 0.62 and 0.50. Their RGB differences from the baseline decreased after advancing the particles by 166 ticks, and all three footprint regions returned to baseline after normal updates removed the particles.

The first production `check.py` run (`run-4ydsjb6c`) matched all 35 populated frames with zero validation errors. The VBO render-region benchmark timed out while travelling to the block gallery. After the fixture, `check.py` rebuilt the production classes and passed at `0e4c9c42` (`run-nplnbs2b`), matching 44/44 populated frames with zero differing RGB pixels and zero Vulkan validation errors across all four configurations.
