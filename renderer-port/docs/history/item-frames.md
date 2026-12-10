# Item frames and their contents

**Current state.** At `d6464a70`, RenderPearl draws framed compasses. The fixture and VBO rerun
matched 205/205 populated frames across all four terrain configurations, with distinct compass headings
and each frame body drawn before its compass. The initial VBO fixture reproduced the intermittent
one-level red difference on the enchanted sword.

Minecraft 26.3's `ItemFrameRenderer` submits the frame model before its contents. A map uses the custom
geometry path. Other items submit their extracted item render state with the frame's pose and light.
`ItemFeatureRenderer` picks the baked quad's render type from its material and foil type. The glint render
type supplies the glint texture and time-dependent texture transform.

Radiant submits the frame through the block model path and captures its contents with the legacy frame
transforms (`3758ba95`). Each framed compass retains its own sprite pixels when submitted, since a later
compass changes the shared atlas sprite (`ebc1818e`). The framed sword uses the legacy two blended glint
layers with an equal-depth test. The texture coordinate calculation starts with translation and fuses the
Y product first at quad slots 1 and 2, and the X product first at slots 0 and 3 (`e0e18725`).
The [map history](maps.md) covers the framed map surface and marker migration.

## Framed glint comparisons

The full fixture contains seven frames with an empty frame, an enchanted sword, glass, a map, two
compasses, and a skull. It captures the initial map and a map update. The original fixture matched
192/192 populated frames at `e0e18725`. A later run at `7f0663fc` (`run-wh1oi4h7`) differed only at
pixel (468, 248) on the sword in display lists with render regions, sample 19. Red was 81 in OpenGL and
82 in Vulkan. The live glint phase was unavailable for that capture.

The targeted live-glint rerun at the same renderer state matched 91/91 populated frames
(`run-li1j7z0n`). The two sword glint layers, map surface and frame marker each changed OpenGL pixels
in all 91 frames. An independent RGB comparison matched all 46 saved capture pairs.

| Terrain configuration | Exact/populated frames | Frames with both sword glint layers |
| --- | ---: | ---: |
| Display lists | 54/54 | 54 |
| Display lists with render regions | 56/56 | 55 |
| VBOs | 54/54 | 54 |
| VBOs with render regions | 55/55 | 55 |

The completed modes from `run-p757euhl` and the resumed VBO-with-regions run `run-xq95lkng` together
had zero differing RGB pixels and zero Vulkan validation errors. All 112 saved RGB capture pairs matched.
Production `check.py` matched 113/113 frames after rebuilding without the fixture overrides
(`run-xn5dho6i`, documentation commit `b137d84a` with renderer code from `7f0663fc`).

Run the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/item-frames.init.gradle --warmup 2 --seconds 4`
and set `RADIANT_FRAME_FIXTURE_INTERVAL=13`. The targeted rerun used `--mode list-regions --seconds 8`
and interval 11. Shader packs, antialiasing and anisotropic filtering were off.

## Framed compasses through RenderPearl

Renderer commit `d6464a70` binds the retained compass sprite as a sampled texture in the existing
RenderPearl item pipeline. The sprite uses mip level zero and nearest sampling. Other model layers
use the block atlas. The compass stays in the frame's ordered submissions and uses the captured
cull mode. OpenGL front culling maps to the existing reversed quad indices, which preserve the
provoking vertex.

The instrumented item-frame fixture logged visible RGB changes from the frame bodies and both
compass sprites in every populated comparison. The two sprites had distinct hashes, and Vulkan
recorded each frame body ahead of its compass. Shader packs, antialiasing and anisotropic filtering
were off. All completed modes reported zero Vulkan validation errors.

| Terrain configuration | Exact/populated frames | Both compasses visible with distinct headings and body-first draws | Run |
| --- | ---: | ---: | --- |
| Display lists | 52/52 | 52 | `run-o0dqj7_g` |
| Display lists with render regions | 48/48 | 48 | `run-o0dqj7_g` |
| VBOs | 52/52 | 52 | `run-amug2x74` |
| VBOs with render regions | 53/53 | 53 | `run-o0dqj7_g` |

An independent RGB comparison matched all 104 saved pairs from the passing modes. The initial
VBO fixture in `run-o0dqj7_g` matched 48/49 frames. Sample 43 reproduced the sword difference at
pixel (468, 248) with RGB (81, 89, 230) in OpenGL and (82, 89, 230) in Vulkan. The live glint phases
were 439 and 1948. The live-glint VBO rerun matched all its frames.

Production `check.py` matched 119/119 populated frames after rebuilding without fixture overrides
(`run-kaa075ve`). All four configurations had zero differing RGB pixels and zero Vulkan validation
errors. The earlier complete production run matched 104/104 (`run-o8gn3djf`). In the first attempt
(`run-mlips4xh`), display lists ended early after a screen change and all 95 populated frames matched.

Set `RADIANT_FRAME_FIXTURE_INTERVAL=13` and run
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/framed-compass.init.gradle --warmup 2 --seconds 4`.
The VBO rerun added `--mode vbo`. Verify both headings and draw order with
`renderer-port/local/parity/fixtures/verify-framed-compasses.py` and the run directory.
