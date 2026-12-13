# Guardian attack beam

Minecraft 26.3's `GuardianRenderer` submits three custom quads through `entityCutout`, with
full light, no overlay, two-sided rasterization and depth writes. At `69b6cc72`, Radiant uses
the existing RenderPearl cutout pipeline for those three quads. It takes the pose, world-time
UV animation, wrapping, vertex tint, full lightmap coordinates and alpha test from the 1.8.9
draw. The Vulkan submission runs in entity order. The following boat still uses the opaque
living-model pipeline with blending disabled.

At `69b6cc72`, production `check.py` passed 100/100 populated frames before the fixture
(`run-z5jzsrgs`) and 103/103 after rebuilding production classes (`run-odxtnnj9`). The
active-beam entity sequence recorded the beam followed by the boat in 192 exact frames across
the four configurations. Both were visible in all 96 saved pairs from those frames, which an
independent RGB comparison also matched. Shader packs, antialiasing and anisotropic filtering
were off. All runs recorded zero Vulkan validation errors.

| Terrain configuration | Exact/populated frames | Beam followed by boat | Fixture run |
| --- | ---: | ---: | --- |
| Display lists | 72/72 | 48 | `run-9anl19ad` |
| Display lists with render regions | 72/72 | 48 | `run-bk2trzm_` |
| VBOs | 72/72 | 48 | `run-9anl19ad` |
| VBOs with render regions | 73/73 | 48 | `run-9anl19ad` |

The initial display-list-with-regions run `run-9anl19ad` differed by one green-channel level
on nine target pig pixels at sample 20. The beam and boat matched in that pair. The difference
did not recur in the same-mode rerun. Its cause remains open.

Run the local fixture with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/guardian-beam.init.gradle --warmup 1 --seconds 3`.
`verify-guardian-beam.py` in the fixture directory checks submission order and saved RGB pairs.
It accepts the four-mode run directory and an optional separate display-list-with-regions rerun directory.
