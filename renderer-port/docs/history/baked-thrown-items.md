# Baked thrown items

Minecraft 26.3 resolves the thrown stack in the ground display context, applies
the camera orientation and submits the baked quads with the entity's light
coordinates. The item feature renderer selects the material and foil render
type for each quad.

Radiant submits snowballs, eggs, ender pearls and experience bottles through
the RenderPearl item feature in entity draw order (`1403d85b`). The submission
uses the original baked quads, ground transform, camera rotation, scale, atlas
sampling, lightmap coordinates and alpha test. The base material blends RGB
by source alpha, writes source alpha and uses less-than-or-equal depth testing
with depth writes enabled.

Experience bottles also submit both animated 1.8.9 glint layers after the base
model (`052c2ebe`). These use RenderPearl's item glint pipelines with captured
culling, source-color additive RGB blending and equal-depth testing with depth
writes disabled. At `cd91f631`, the thrown-item UV transform starts at the
translation and fuses the Y product before X for both coordinates. This
changes the interpolated UV at a linear-filter boundary where the experience
bottle differed by one blue level.

## Same-frame comparisons

At `cd91f631`, the fixture (`run-e1ykmpd0`) matched 436/436 populated frames
with zero differing RGB pixels and zero Vulkan validation errors. All four
base models and both bottle glint layers were submitted in 434 frames. The
verifier independently compared 111 saved RGB pairs. The fixture alternated
both recorded glint timings with the live clock. The bottle drew visible
glint in 98 frames at offsets 2282 and 2666, 103 at offsets 2450 and 2834,
and 86 with live offsets.

In every configuration,
the low wall reduced the base-model pixel counts from 137 to 62 for the
snowball, 138 to 50 for the egg, 148 to 60 for the pearl and 144 to 46 for the
bottle. Both glint layers changed pixels in every clear and partly covered
frame with all six draws. The high wall reduced every draw to zero changed
pixels.

| Terrain configuration | Exact/populated | All draws clear | All draws partly covered | All draws fully covered |
| --- | ---: | ---: | ---: | ---: |
| Display lists | 109/109 | 36 | 37 | 36 |
| Display lists with render regions | 108/108 | 34 | 36 | 37 |
| VBOs | 110/110 | 36 | 36 | 37 |
| VBOs with render regions | 109/109 | 36 | 36 | 37 |

Production `check.py` at `cd91f631` matched 110/110 populated frames
(`run-8os2trld`) and 111/111 after rebuilding without fixture overrides
(`run-o73rpdlx`). Both runs covered all four terrain configurations with zero
differing RGB pixels and zero Vulkan validation errors.

## Experience-bottle glint diagnosis

The initial live fixture at `1403d85b` (`run-4yp7so9w`) differed by one channel
level at one pixel in five frames. At `052c2ebe`, VBO-with-regions sample 41
of `run-sszjdo6a` differed on the bottle at image pixel (349, 217). OpenGL
wrote (145, 131, 135) and Vulkan wrote (145, 131, 136). The live rerun
(`run-lak6euo8`) matched all 71 frames. Freezing the glint offsets at 2282 and 2666
reproduced the difference in all 23 frames where that pixel was visible
(`run-6jr13d_r`). The 13 fully covered frames matched.

The corner order used at `052c2ebe` matched all 1,008 texture coordinates
at offsets 2450 and 2834 in the OpenGL polygon feedback trace
(`run-2y8ek9pp`). The frozen replay at offsets 2282 and 2666 exposed a
difference after rasterization. An isolation run (`run-c9pw8t_l`) reproduced
it with the first glint layer alone. The base model and second layer alone matched at those
offsets. A shader probe (`run-5pb9ee9w`) isolated the difference to the blue
texture sample before tint, fog, lightmap and blending. A second shader probe
found a two-ULP difference in the interpolated horizontal texture coordinate
at the affected pixel (`run-ga8j4zao`, sample 13). OpenGL point feedback at
those offsets matched X-first at all 1,056 measured coordinate components,
while the X-first Vulkan draw still differed in the isolated replay
(`run-vkm4nm_3`).

The Y-first candidate passed the isolated replay and the mixed-timing probe.
The candidate probe matched 436/436 populated frames across the four
configurations (`run-0auyvus8`).

## Fixture

Run `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/baked-thrown-items.init.gradle --warmup 2 --seconds 4`.
The fixture defaults to the live clock. Set `RADIANT_THROWN_GLINT_PHASE_0` and
`RADIANT_THROWN_GLINT_PHASE_1` to 2282 and 2666 to replay the original VBO
with regions mismatch. Shader packs, antialiasing and anisotropic filtering
were off for the comparisons.
