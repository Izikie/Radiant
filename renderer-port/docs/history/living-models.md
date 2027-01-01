# Base living-entity models

**Current state.** RenderPearl draws textured base models with opaque, translucent and inherited blend state. Opaque variants
preserve the current depth-write and cull state. Back-culled blended models with depth writes can blend
alpha with the RGB factors or replace destination alpha, depending on the effective OpenGL state.
The isolated boat fixture at `50390c2b` matched 190 populated frames across all four configurations,
including 48 with alpha replacement. At `3168ed00`, all three fallback materials also submit through
RenderPearl. The [world sweep](world-rendering-sweep.md) records the forced branch comparisons.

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

## Boat hulls with inherited spectator blending

The spectator outline shader chain ends with a source-alpha blit. `RenderGlobal.renderEntities`
then enables blending and restores LEQUAL and depth writes before drawing the main entity
list. A boat drawn first inherits source alpha and one minus source alpha for both RGB
and alpha, with back-face culling still enabled. In the display-list control
(`run-4vn1yyu0`), the boat used native `MODEL_BLEND` and all 43 populated frames matched.
The sampled OpenGL hull region was identical with spectator blending enabled or disabled.

In 26.3, `AbstractBoatRenderer.submit` submits the body with the model's cutout render
type. `SubmitNodeCollection` sends it to the solid phase and `ModelFeatureRenderer`
builds the geometry for that type. At `95cd2000`, Radiant uses the existing RenderPearl
model submission with a pipeline variant that preserves the legacy blend factors, depth
writes and back-face culling in the same draw order.

Production `check.py` matched 113/113 populated frames in `run-_z_hsf6s`. The
`inherited-model-blend` fixture (`run-zmr__0r2`) matched all 194 populated frames across
the four configurations, including 49 frames with spectator blending and 25 saved RGB
pairs showing the hull. Both runs had zero differing RGB pixels and zero validation
errors. The fixture activates the outline shader chain with a lone first-person player.
After removing the fixture overrides, production matched 114/114 frames with zero
validation errors in `run-tztzmprs`.

Reproduce with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/inherited-model-blend.init.gradle --warmup 2 --seconds 2`.

## Back-culled models with alpha replacement

A production VBO trace at `24a736bb` (`run-ubgzoqg4`) matched 52/52 populated frames without selecting
the native `MODEL_BLEND`, `OPAQUE_MODEL` or `LIVING_TRANSLUCENT` materials. The special
`withLivingLayer` caller is the untextured dragon hurt overlay. Its depth-equal state takes a separate
branch before the fallback selection. The native materials can still be selected when captured texture,
depth, blend or cull state falls outside the RenderPearl variants.

In 26.3, `AbstractBoatRenderer.submit` records the hull with its animated pose, texture and light for
`ModelFeatureRenderer`. At `50390c2b`, Radiant's textured back-culled model submission reuses the
RenderPearl pipeline with LEQUAL, depth writes, source-alpha RGB blending and source alpha replacing
destination alpha. Routing requires additive equations for RGB and alpha and alpha factors of one and
zero. The model retains its submission order, texture, light and tint.

The fixture (`run-uoor9e0c`) isolates one boat and uses a spectator outline phase to enable inherited
blending. It overrides the hull's alpha factors to one and zero and applies a half-alpha tint so the
blend is visible. All 190 populated frames matched same-frame OpenGL across display lists and VBOs,
each with render regions off and on, with zero differing RGB pixels and zero validation errors.
The new material was logged in all four configurations. Each captured blend phase had 12 populated
frames and six saved pairs. The hull region in each pair differed from the opaque hull by at least
9,165 pixels. These comparisons measured RGB.

Production `check.py` rebuilt without the fixture overrides and matched 111/111 populated frames
at `50390c2b` (`run-tltami56`) across all four configurations, with zero differing RGB pixels and
zero Vulkan validation errors.

Reproduce with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/model-blend-alpha-replacement.init.gradle --warmup 2 --seconds 2`.
