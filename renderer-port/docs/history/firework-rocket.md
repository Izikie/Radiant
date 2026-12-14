# Firework rocket

Minecraft 26.3's `FireworkEntityRenderer` resolves the rocket item in the
ground display context and submits it with the camera orientation and entity
light coordinates. It applies extra rotations to rockets shot at an angle.

At `4e065479`, Radiant registers the firework rocket for the existing
RenderPearl baked thrown-item submission. The 1.8.9 renderer supplies the
default rocket stack, baked ground model, billboard pose, scale and world
lightmap coordinates. The render path uses the same item blend and depth
state as the legacy OpenGL draw.

Production `check.py` at `4e065479` matched 110/110 populated frames
(`run-p96_4ldl`) and 104/104 after rebuilding without fixture overrides
(`run-3rbvesm0`). Both runs covered all four terrain configurations with
zero differing RGB pixels and zero Vulkan validation errors.

## Same-frame comparisons

The fixture holds a rocket at a fixed position in daylight. A stone-brick
wall goes from absent to low to fully covering the rocket. For each sample
the verifier pairs the OpenGL comparison draw with its executed RenderPearl
draw and checks the baked-item material and lightmap coordinates. The rocket
uses block light 0 and sky light 240 in all three phases.

After warmup, the rocket changes 61 RGB pixels in clear view, 30 behind
the low wall and zero behind the high wall in every configuration.

The fixture (`run-iqmmju10`) matched 305/305 populated frames with zero
differing RGB pixels and zero Vulkan validation errors. RenderPearl submitted
the rocket in 303 frames. The verifier also independently compared 78 saved
RGB image pairs.

| Terrain configuration | Exact/populated | Rocket submitted | Clear after warmup | Partly covered after warmup | Fully covered after warmup |
| --- | ---: | ---: | ---: | ---: | ---: |
| Display lists | 75/75 | 75 | 13 | 13 | 12 |
| Display lists with render regions | 77/77 | 77 | 13 | 13 | 13 |
| VBOs | 76/76 | 75 | 13 | 12 | 13 |
| VBOs with render regions | 77/77 | 76 | 13 | 13 | 12 |

Run `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/firework-rocket.init.gradle --warmup 2 --seconds 2`.
The fixture uses shader packs, antialiasing and anisotropic filtering off.
