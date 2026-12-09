# Paintings

Minecraft 26.3's `PaintingRenderer` submits opaque, lightmapped custom geometry through
`CustomFeatureRenderer`. It emits the front and back of each tile and the outside edges using
painting atlas sprites and one lightmap sample per tile. Its render type offsets the geometry
toward the camera.

I submitted Radiant's painting geometry to the existing opaque entity pipeline using the
1.8.9 painting sheet, each tile's lightmap coordinates, and the same pose, UVs and normals as
OpenGL. I kept the six faces per tile, including internal side faces, and the unshifted
`RenderPainting` pose for depth parity. The main OpenGL window continues to draw the
original geometry.

I used an ignored fixture with a 4×3 painting mounted on a stone brick wall, an oblique
1×1 painting and an exposed 2×2 back. The fixture records each tile's block light coordinate
and counts the pixels changed by its OpenGL draw before comparing the full same-frame RGB
images. Shader packs, antialiasing and anisotropic filtering were off.

At `3bba75cf`, all 64 populated frames in `run-x3yjlz4v` matched exactly in RGB with zero
Vulkan validation errors.

| Terrain configuration | Exact/populated frames | Frames showing all 17 tiles |
| --- | ---: | ---: |
| Display lists | 16/16 | 16 |
| Display lists with render regions | 16/16 | 16 |
| VBOs | 16/16 | 15 |
| VBOs with render regions | 16/16 | 16 |

The first populated VBO sample without render regions drew 12 tiles. In fully covered
samples, each tile changed 676–1,148 RGB pixels, and the mounted painting used four block
light coordinates across its columns. All 34 saved RGB pairs from fully covered samples
also matched in a separate PNG comparison.

I ran `python renderer-port/tools/check.py` at `3bba75cf` before and after the fixture override.
The first run passed 113/113 populated frames (`run-rhzkipfs`). The production rebuild passed
108/108 (`run-cey8ts7t`). Both runs had zero differing pixels, zero maximum RGB channel error,
and zero Vulkan validation errors.

Reproduce the fixture with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/paintings.init.gradle --warmup 2 --seconds 4`.

## RenderPearl custom geometry submission

At `c730fd98`, painting tiles submit ordered custom geometry through the shared opaque
RenderPearl entity pipeline. The painting sheet is bound as a RenderPearl texture, and each
tile carries the lightmap coordinates sampled by `RenderPainting`. The submissions retain
the 1.8.9 poses, six faces per tile, UVs and normals described above. Depth testing and
writes use the original unshifted pose for parity where the 26.3 render type applies
a forward view offset.

Production `check.py` passed 107/107 populated frames in `run-4lpjw4dm` and 106/106
after rebuilding production classes in `run-5vkdlezr`, both across all four terrain configurations.
The painting fixture passed 64/64 in `run-x2iqnkx1`, with 16/16 in each terrain configuration.
All 17 tiles were visible in every populated fixture frame. The block light coordinates
were 0, 32, 96, 160 and 224, and each tile changed 676–1,148 OpenGL RGB pixels. All 36 saved
PNG pairs also matched in a separate RGB comparison. All three runs reported zero differing RGB
pixels and zero Vulkan validation errors.
