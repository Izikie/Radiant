# Base living-entity models

At `6fd23fc7`, `RendererLivingEntity.renderModel` submits the posed model's textured parts in entity draw order. Vulkan uses the same model geometry, current lightmap, camera-relative transforms and alpha test as the OpenGL draw. The visible-to-player invisibility branch uses source-alpha blending with depth writes disabled.

All 242 populated frames in `run-8vi7_ngs` matched same-frame OpenGL with zero differing RGB pixels and zero Vulkan validation errors across display lists and VBOs with render regions off and on. The fixture spawned pigs at different distances, changed their head and leg poses, switched one to the child model, added a flying bat, and made the closest pig translucent. The first visible model captures differed from baseline by 51,694 to 51,822 pixels. Three removal captures showed one-level terrain differences relative to the earlier baseline. Those pixels matched Vulkan in the same frame.

Reproduce the fixture in this checkout with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/living-models.init.gradle --warmup 2 --seconds 2`.

The production rebuild and comparison from `python renderer-port/tools/check.py` matched all 116 populated frames in `run-37617_it` with zero differing RGB pixels and zero Vulkan validation errors.

### Next-session checks

Port the damage and color-multiplier overlay from `RendererLivingEntity.setBrightness` and the textured model draws from `renderLayers`. Compare a hurt entity and recovery, a cutout saddle, and dyed sheep wool. Specialized layer materials and other entity render paths need their own checks.

## RenderPearl opaque base models

At `e40eb06b`, opaque textured base models with depth writes and back-face
or disabled culling submit through RenderPearl. In 26.3,
`LivingEntityRenderer.submit` records the pose, animation state, light,
overlay and tint. `SubmitNodeCollection` routes the opaque render type to the
solid phase, and `ModelFeatureRenderer` stages the animated geometry for that
render type before the render pass executes it.

Radiant stages its already posed 1.8.9 model parts with the captured texture,
lighting, tint, overlay, fog and alpha reference. The material selects an
unblended quad pipeline with LEQUAL depth testing and depth writes. The
comparison keeps Radiant's interleaved entity and layer submissions in
their captured order to reproduce the 1.8.9 frame while the pass uses both
RenderPearl and native Vulkan draws.

Production `check.py` passed 113/113 populated frames in `run-lc_snvvl`.
The `living-models` fixture in `run-_391usfl` matched all 95 populated frames
in the adult and posed phases across the four terrain configurations.
Adding the adults changed 51,770 to 51,874 OpenGL pixels from the baseline.
The complete fixture matched 237/238 frames. VBO sample 50 in the translucent
phase differed by one red-channel level at five pixels. The preceding and
following samples matched. The VBO rerun in `run-o02_3b6g` passed all 60
populated frames. All runs reported zero Vulkan validation errors.
