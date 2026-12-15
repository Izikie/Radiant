# Fishing bobber and line

Minecraft 26.3's `FishingHookRenderer` submits two custom draws. The bobber is a lightmapped,
camera-facing cutout quad. The line is 16 pairs of vertices with a direction and width for
shader expansion. Its render type also applies a view offset.

Radiant submits the bobber through the opaque entity pipeline with the 1.8.9 particle sheet,
billboard pose, normals and lightmap coordinates. The line uses the same 16 segments,
attachment points and sag as `RenderFish`. Its pipeline uses aliased lines, Bresenham rasterization
when enabled, and the unshifted legacy depth. At `eceddc31` it also preserves the two-pixel width left
by block selection. The [forced fallback sweep](world-rendering-sweep.md#line-rasterization-without-the-extension)
matched 47/47 populated frames at both widths across all four configurations at `3b11275a`.
With the extension enabled, `run-d_49cxrm` matched 70/70 frames across both widths and all four configurations.

The fixture placed two stationary hooks in view, one attached to the first-person player and
one attached to a remote angler. Shader packs, antialiasing and anisotropic filtering were off.
The OpenGL reference measured each draw's contribution before comparing the full same-frame
RGB images. Both bobbers and both lines contributed to every populated frame. The bobbers
changed 218 and 89 pixels per draw, and the lines changed 166 and 107.

At `5290fee8`, all 72 populated frames in `run-t0q1vtwi` matched exactly on the AMD Radeon
RX 7900 XT with zero Vulkan validation errors. An independent RGB comparison also matched
all 40 saved PNG pairs. The fallback for devices without the line rasterization extension
was outside this fixture's coverage.

| Terrain configuration | Exact/populated frames | Frames showing both hooks and lines |
| --- | ---: | ---: |
| Display lists | 18/18 | 18 |
| Display lists with render regions | 18/18 | 18 |
| VBOs | 18/18 | 18 |
| VBOs with render regions | 18/18 | 18 |

The production `check.py` passed 114/114 populated frames at `5290fee8` before the fixture
override (`run-f06pf0xo`) and 106/106 after rebuilding production classes (`run-26atqlec`).
Both runs recorded zero differing pixels, zero maximum RGB channel error and zero Vulkan
validation errors.

Reproduce the fixture with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/fishing.init.gradle --warmup 2 --seconds 4`.

## RenderPearl submission

At `994acf2b`, the bobber uses the shared RenderPearl opaque entity pipeline with the
legacy particle sheet and lightmap coordinates. The line uses a RenderPearl line-list
pipeline and an unindexed draw with the same 16 segment pairs. The 26.3 fishing line uses
shader-expanded triangles and a view offset. Radiant selects RenderPearl's hardware line
topology with one-pixel Bresenham rasterization where supported and keeps the unshifted
depth to match the coverage and occlusion of the OpenGL line strip. The fallback without
the line-rasterization extension remains unverified.

The fishing fixture (`run-00kpig8e`) matched all 71 populated frames with zero differing
RGB pixels and zero Vulkan validation errors. The OpenGL reference measured positive
pixel contributions from both bobbers and both lines in 70 frames. The first populated
VBO-with-regions frame (sample 7) showed only the local hook and also matched exactly.

| Terrain configuration | Exact/populated frames | Frames showing both bobbers and lines |
| --- | ---: | ---: |
| Display lists | 17/17 | 17 |
| Display lists with render regions | 18/18 | 18 |
| VBOs | 18/18 | 18 |
| VBOs with render regions | 18/18 | 17 |

Production `check.py` matched 97/97 populated frames before the fixture
(`run-ilym79dp`) and 101/101 after rebuilding production classes (`run-a_l_c1oy`).
Both runs covered all four configurations with zero differing RGB pixels and zero
Vulkan validation errors.
