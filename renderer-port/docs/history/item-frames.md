# Item frames and their contents

**Current state.** At `5828e7e5`, all captured built-in item models submit through RenderPearl,
including the regular chest fallback for framed items assigned a `builtin/entity` model. The
fallback fixture matched 121/121 populated frames across all four terrain configurations. All
three fallbacks were visible after their frame bodies in 120 frames. Earlier fixtures verified
the same order for framed banners at `db15bd4e`, chests at `64513981` and skulls at `fa6b2b0c`.
The framed compass fixture at `d6464a70` reproduced the intermittent one-level red
difference on the enchanted sword.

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

## Framed skulls through RenderPearl

Minecraft 26.3 submits framed contents in the fixed display context. Its `SkullSpecialRenderer`
uses the same model submission as placed skulls. In Radiant, `ItemFeatureRenderer` routes framed
skull parts through the existing RenderPearl built-in model pipeline in the frame's submission
order. It uses the 1.8.9 pose, texture, cutout threshold, blend, lightmap and cull state.

The fixture drew skeleton, wither skeleton, zombie, default player and creeper heads at two sets
of item-frame rotations. It checked for visible RGB changes from each frame body and its contents
and verified that Vulkan submitted each body before its skull through RenderPearl. Shader packs,
antialiasing and anisotropic filtering were off.

| Terrain configuration | Exact/populated frames | All five skulls visible with body-first draws | Run |
| --- | ---: | ---: | --- |
| Display lists | 59/59 | 59 | `run-j4lxuyv0` |
| Display lists with render regions | 59/59 | 58 | `run-o7hd8t_r` |
| VBOs | 59/59 | 58 | `run-o7hd8t_r` |
| VBOs with render regions | 58/58 | 58 | `run-o7hd8t_r` |

All passing modes reported zero differing RGB pixels and zero Vulkan validation errors. An
independent comparison matched all 119 saved RGB pairs. The initial display-list fixture stopped
after a window or screen change before the first populated comparison.

Production `check.py` at `fa6b2b0c` matched 102/102 populated frames (`run-o1tq2cmo`). After
rebuilding without the fixture overrides, it matched 91/91 (`run-osu44oem`). Both runs covered
all four configurations with zero differing RGB pixels and zero Vulkan validation errors.

Run the fixture with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/framed-skulls.init.gradle --warmup 2 --seconds 4`.
The display-list rerun added `--mode list`. Check visibility, draw order and saved RGB pairs with
`renderer-port/local/parity/fixtures/verify-framed-skulls.py` and the run directory.

## Framed chests through RenderPearl

Minecraft 26.3 submits the frame model before its contents. The fixed item layer delegates
chests to `ChestSpecialRenderer`, which submits the textured chest model with its pose and light
to the model feature. Radiant retains the legacy item-model geometry and captured pose, texture,
lighting and raster state. `ItemFeatureRenderer` uses the existing RenderPearl built-in item
pipeline for all three chest variants in the frame's ordered submissions.

The fixture used regular, trapped and ender chests in north- and west-facing frames at two sets
of item rotations. It checked RGB changes from each frame body and chest, and verified that
all body draws preceded the three RenderPearl draws for the lid, latch and base. Shader packs,
antialiasing and anisotropic filtering were off.

| Terrain configuration | Exact/populated frames | All three chests visible with body-first draws | Saved RGB pairs |
| --- | ---: | ---: | ---: |
| Display lists | 33/33 | 33 | 17 |
| Display lists with render regions | 32/32 | 32 | 17 |
| VBOs | 35/35 | 34 | 18 |
| VBOs with render regions | 33/33 | 33 | 17 |

The fixture (`run-pftd4vqo`) reported zero differing RGB pixels and zero Vulkan validation
errors. The independent verifier matched all 69 saved RGB pairs. Production `check.py` at
`64513981` matched 43/43 populated frames (`run-tobu6wq9`) and matched 45/45 after rebuilding
without the fixture overrides (`run-uf72ksdj`). Both production runs covered all four
configurations with zero differing RGB pixels and zero Vulkan validation errors.

Run the fixture with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/framed-chests.init.gradle --warmup 2 --seconds 4`.
Check visibility, draw order and saved RGB pairs with
`renderer-port/local/parity/fixtures/verify-framed-chests.py` and the run directory.

## Framed banners through RenderPearl

Minecraft 26.3's `BannerSpecialRenderer` extracts the item's pattern layers and submits the
banner model with its pose and light. The banner renderer submits the base geometry and
ordered pattern layers. Radiant keeps the 1.8.9 banner texture composited from the base dye and
pattern masks. `ItemFeatureRenderer` uses the existing RenderPearl built-in item pipeline with
the captured legacy model geometry, pose, texture, lighting and cull state. The frame body and
banner retain their order in the same batch.

The fixture used a plain red banner, a blue banner with border and cross layers, and a white
banner with left and top stripe layers. North- and west-facing frames held them at two sets
of item rotations. The verifier checked for RGB changes from each frame body and banner in
both rotation phases and confirmed that all frame-body draws preceded the three RenderPearl
draws for the cloth, stand and top. Shader packs, antialiasing and anisotropic filtering were
off.

| Terrain configuration | Exact/populated frames | All three banners visible with body-first draws | Saved RGB pairs |
| --- | ---: | ---: | ---: |
| Display lists | 33/33 | 33 | 17 |
| Display lists with render regions | 33/33 | 33 | 17 |
| VBOs | 33/33 | 33 | 17 |
| VBOs with render regions | 32/32 | 32 | 17 |

The fixture (`run-72y0lzql`) reported zero differing RGB pixels and zero Vulkan validation
errors. The independent verifier matched all 68 saved RGB pairs. Production `check.py` at
`db15bd4e` matched 41/41 populated frames (`run-ldcpe5p9`) and matched 42/42 after rebuilding
without the fixture overrides (`run-a53tg38v`). Both runs covered all four configurations
with zero differing RGB pixels and zero Vulkan validation errors.

Run the fixture with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/framed-banners.init.gradle --warmup 2 --seconds 4`.
Check visibility, draw order and saved RGB pairs with
`renderer-port/local/parity/fixtures/verify-framed-banners.py` and the run directory.

## Framed built-in item fallback through RenderPearl

Minecraft 26.3's special item model delegates to its special renderer. `ChestSpecialRenderer`
submits the chest model with its pose, light, overlay and sprite to the model feature. In Radiant,
a resource pack can assign `builtin/entity` to another item. `RenderItem` then calls
`TileEntityItemStackRenderer`, which renders a regular chest for an item without its own special
renderer. The captured model already supplies the legacy geometry, pose, texture, lighting and
culling state. At `5828e7e5`, `submitSpecial` sends this captured model to the same RenderPearl
pipeline as a stock chest, in the original order after the frame body.

The fixture registered the existing baked chest model for apples, sticks and books through
`ItemModelMesher`, exercising normal item rendering from the point where the model resolves.
The display-list control (`run-flti54vf`) matched 27/27 populated frames and logged native
chest draws for all three items before the change. The RenderPearl fixture (`run-ddui0990`)
checked both rotation phases and reported zero differing RGB pixels and zero Vulkan validation
errors. The verifier checked that frame bodies drew before the chest lid, latch and base and
compared all 63 saved RGB pairs. Shader packs, antialiasing and anisotropic filtering were off.

| Terrain configuration | Exact/populated frames | All three fallbacks visible with body-first draws | Saved RGB pairs |
| --- | ---: | ---: | ---: |
| Display lists | 27/27 | 27 | 14 |
| Display lists with render regions | 40/40 | 39 | 20 |
| VBOs | 26/26 | 26 | 14 |
| VBOs with render regions | 28/28 | 28 | 15 |

Production `check.py` at `5828e7e5` matched 45/45 populated frames (`run-rssfq_8y`) and
44/44 after rebuilding without fixture overrides (`run-vvmtatbe`). Both runs covered all
four configurations with zero differing RGB pixels and zero Vulkan validation errors.

Run the fixture with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/framed-built-in-fallback.init.gradle --warmup 2 --seconds 3`.
Check visibility, draw order and saved RGB pairs with
`renderer-port/local/parity/fixtures/verify-framed-built-in-fallback.py` and the run directory.
