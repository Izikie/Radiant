# Held and framed maps

**Current state.** At `7f0663fc`, RenderPearl draws held and framed map surfaces and decorations. Production
`check.py` passed 114/114 populated frames (`run-5cq9uqg4`) and 106/106 after rebuilding production
classes (`run-dqp21yu_`). The held fixture matched 240/240 (`run-73ecv6jf`) and the framed map fixture
matched 208/208 (`run-j5u1mnmz`). All four runs covered display lists and VBOs with render regions
on and off, with zero differing RGB pixels and zero Vulkan validation errors.

Minecraft 26.3's `MapRenderer` extracts the current map texture and decoration sprites into render state. It
submits the map surface and each permitted decoration as custom textured quads with light coordinates.
`CustomFeatureRenderer` stages the geometry and `PreparedRenderType` binds the texture and draws indexed quads.
`FirstPersonHandsAndItemsRenderer` submits the paper first in the 3D HUD, while `ItemFrameRenderer` submits
the map after the frame model in the world and requests only decorations allowed on frames.

Radiant feeds the existing OpenGL quads, transforms, tint, lighting, fog, and texture snapshots into the
RenderPearl indexed feature path. The paper and markers use the shared opaque textured pipeline with the captured
alpha test. The map surface uses a depth-writing pipeline with RGB blend factors `ONE, ONE_MINUS_SRC_ALPHA`
and alpha factors `ZERO, ONE` to reproduce 1.8.9's translucent checkerboard over the paper and preserve
destination alpha. The existing map update invalidation refreshes the sampled texture on the next draw.

## Same-frame comparisons

The held fixture changes the map texture and moves the player marker, then tilts the camera. The framed
fixture changes the map texture and moves the rotated frame marker. It also supplies a player marker to test
the frame filter. Both fixtures include zero-color map texels that render as the translucent checkerboard.
The fixture measures the RGB pixels each map layer changes in the OpenGL reference and compares the completed
frame with Vulkan. Shader packs, antialiasing, and anisotropic filtering were off.

| Terrain configuration | Held exact/populated | Paper, map, and marker visible | Framed exact/populated | Map and marker visible |
| --- | ---: | ---: | ---: | ---: |
| Display lists | 63/63 | 54 | 54/54 | 53 |
| Display lists with render regions | 57/57 | 54 | 52/52 | 52 |
| VBOs | 56/56 | 55 | 51/51 | 50 |
| VBOs with render regions | 64/64 | 55 | 51/51 | 50 |

Every configuration showed all applicable map layers in each fixture phase. The framed run submitted
zero player markers. Independent RGB comparison matched all 122 saved held-map pairs and 106 saved
framed-map pairs.

The initial framed fixture (`run-wh1oi4h7`) differed in one of 206 populated frames. At pixel (468, 248) in
display lists with render regions, sample 19, the red channel was 81 in OpenGL and 82 in Vulkan on the
neighboring enchanted sword. The map-focused rerun uses the same scene with the sword enchantment disabled.

Run the held fixture with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/map-renderpearl.init.gradle --warmup 2 --seconds 2`.
For the framed fixture, set `RADIANT_MAP_FIXTURE=framed-map-renderpearl` and use `--seconds 3`.
The fixtures and layer-count verifier `verify-map-renderpearl.py` live under the ignored
`renderer-port/local/parity/fixtures/`.
