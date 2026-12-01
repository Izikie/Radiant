# Fishing bobber and line

Minecraft 26.3's `FishingHookRenderer` submits two custom draws. The bobber is a lightmapped,
camera-facing cutout quad. The line is 16 pairs of vertices with a direction and width for
shader expansion. Its render type also applies a view offset.

Radiant submits the bobber through the opaque entity pipeline with the 1.8.9 particle sheet,
billboard pose, normals and lightmap coordinates. The line uses the same 16 segments,
attachment points and sag as `RenderFish`. Its pipeline uses native one-pixel aliased lines,
Bresenham rasterization when enabled, and the unshifted legacy depth. These settings preserve
the coverage and occlusion of the OpenGL line strip. OpenGL continues to present both draws
in the main window.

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
