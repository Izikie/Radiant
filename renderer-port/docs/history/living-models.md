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

## RenderPearl translucent base models

At `4a49703d`, translucent textured base models use the same RenderPearl
model staging and quad submission as opaque base models. In 26.3,
`LivingEntityRenderer` selects `entityTranslucentCull` for an invisible model
that the viewer can see. `SubmitNodeCollection` routes it to the translucent
model phase. The standard transparency path sorts models back to front and
sorts the quads on upload. The improved transparency path uses the OIT
pipeline set for the same render type.

Radiant's 1.8.9 base renderer uses an alpha tint of 0.15, an alpha reference
of 1/255, LEQUAL depth testing with depth writes disabled, and source-alpha
blending for both RGB and alpha. Its living renderer disables culling.
RenderPearl uses the captured material state and preserves the legacy model
and quad order so overlapping translucent parts blend in the same order as
OpenGL.

Production `check.py` passed 103/103 populated frames in `run-83tzru56`.
The `living-models` fixture in `run-thq5dx0t` matched 239/239 populated frames
across display lists and VBOs with render regions off and on, including all
25 frames sampled during the translucent phase. The OpenGL captures changed
by 31,163 to 32,189 RGB pixels between the posed and translucent phases.
The five one-level red-channel differences from `run-_391usfl` did not recur.
Both runs reported zero differing RGB pixels and zero Vulkan validation errors.

## Opaque models with inherited depth writes disabled

At `51b1a212`, RenderPearl draws opaque models that inherit disabled depth writes from
an earlier entity. A visible powered creeper's charge layer leaves the depth mask off.
With entity shadows disabled, the next boat, wither skull and pig can all draw with that
mask. OpenGL still tests depth with LEQUAL, disables blending and keeps each model's
cull state. This lets later draws overwrite earlier ones where their silhouettes overlap.

In 26.3, `LivingEntityRenderer`, `AbstractBoatRenderer` and `WitherSkullRenderer` submit
their visible models using the model's render type. `SubmitNodeCollection` routes the
opaque type to the solid phase and `ModelFeatureRenderer` stages it by render type.
Radiant uses the RenderPearl opaque model submission with depth writes disabled for
the captured state, keeping the 1.8.9 draw order and alpha test. The boat uses
back-face culling. The skull and pig draw without culling.

The native display-list control (`run-6_g4dgt1`) entered `LIVING_TRANSLUCENT` for all three
models and differed at 7,727 RGB pixels in the first affected frame, sample 31. At
`51b1a212`, production `check.py` matched 110/110 populated frames in `run-sub1bj9i`.
The focused fixture (`run-4oqsiwtq`) matched 192/192 populated frames, including 48 in the
inherited-depth phase. Each of the four configurations recorded all three models using
the new pipeline state, and all 24 saved RGB pairs from that phase were identical.
Both verified runs reported zero differing RGB pixels and zero Vulkan validation errors.

Reproduce the fixture in this checkout with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/inherited-model-depth.init.gradle --warmup 2 --seconds 2`.
