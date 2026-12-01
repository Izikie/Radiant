# Falling-block entities

Minecraft 26.3's `FallingBlockRenderer` submits a centered block model to the same `MovingBlockFeatureRenderer` used by
pistons. Radiant's `RenderFallingBlock` now submits its baked quads to that shared feature during the world entity
pass. The submission retains Radiant's interpolated pose, block sampling position, atlas UVs, vertex colors and
per-vertex lightmap coordinates.

The moving-block pipeline selects blending and culling from the legacy draw state. Falling blocks normally use
opaque, back-face-culled rendering with alpha testing, even when the model is stained glass. Pistons use the same
feature with blending enabled and culling disabled.

The ignored `falling-blocks.init.gradle` fixture gives four falling-block entities repeated descents at staggered
heights. It exercises sand, anvil, sapling and lime stained glass models through the normal entity renderer. It
measures pixels changed by each OpenGL draw and records them alongside the same-frame OpenGL and Vulkan comparison.

At `1ddbdace`, all 71 populated frames in `run-l37cvvnp` matched Radiant OpenGL in RGB with zero Vulkan validation
errors. Shader packs, antialiasing and anisotropic filtering were off. The first populated display-list sample showed
two models. All four models visibly contributed in the other 70 samples, and all 37 saved RGB pairs from those samples
matched exactly.

| Terrain configuration | Exact/populated frames | Frames showing all four models |
| --- | ---: | ---: |
| Display lists | 18/18 | 17 |
| Display lists with render regions | 18/18 | 18 |
| VBOs | 18/18 | 18 |
| VBOs with render regions | 17/17 | 17 |

Production `check.py` at `1ddbdace` passed 112/112 populated frames across all four configurations
(`run-o_5opziu`), with zero differing pixels, zero maximum RGB channel error and zero Vulkan validation errors.

Reproduce the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/falling-blocks.init.gradle --warmup 2 --seconds 4`.
