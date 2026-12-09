# Moving piston blocks

At `093a91a0`, Vulkan submits the piston renderer's ordered block quads with atlas UVs, vertex colors, and individual
lightmap coordinates. It uses the OpenGL transform, shade model, alpha test, and blending.

The fixture (`run-ae43fu5g`) matched all 33 populated frames across the four configurations. An extending head,
retracting sticky head and base, and pushed lime stained glass moved through multiple poses. Display-list captures
4 and 8 in `run/benchmarks/terrain-pair-9305364038359504047` show the movement and translucent glass. The production
rebuild (`run-0o4ympmn`) matched all 41 populated frames with zero differing pixels and zero Vulkan validation errors.

Reproduce the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/pistons.init.gradle --warmup 2 --seconds 6`.

## RenderPearl submission

In 26.3, `PistonHeadRenderer` extracts the moved block and its interpolated offset, plus a stationary base during
source piston retraction. It submits the moved block first and the base second. `MovingBlockFeatureRenderer`
tessellates those submissions into solid, cutout, and translucent render types that sample the block atlas and lightmap.

At `e9f7d221`, the moving-block feature draws through RenderPearl quad pipelines. It keeps the 1.8.9 ordered
tessellation, per-vertex lightmap, alpha test, and flat or smooth shading. The piston draw leaves depth writes enabled
and culling disabled, and uses source-alpha blending for both RGB and alpha throughout the batch. Falling blocks use
the same feature with the culling and blending state from their OpenGL draws. Front culling uses reversed indices
with the same quad diagonal.

Production `check.py` matched all 111 populated frames (`run-n9_1gw4v`) and all 105 after rebuilding production
classes following the fixtures (`run-1oo1cw7k`). The piston fixture (`run-igp0tvrq`) matched all 100 populated
frames. All three runs had zero differing RGB pixels and zero Vulkan validation errors. The paired
captures show the extending head, retracting sticky head and base, and pushed lime stained glass at different poses.
All 53 saved RGB pairs matched exactly.

| Terrain configuration | Exact/populated frames | Motion samples | Capture directory under `run/benchmarks/` |
| --- | ---: | --- | --- |
| Display lists | 24/24 | 14, 18 | `terrain-pair-6435844552124045384` |
| Display lists with render regions | 28/28 | 12, 18 | `terrain-pair-15473644824189220004` |
| VBOs | 24/24 | 14, 18 | `terrain-pair-14077661251041571694` |
| VBOs with render regions | 24/24 | 14, 20 | `terrain-pair-17520862055179472178` |

The shared pipeline also matched all 71 populated falling-block fixture frames (`run-mzlkh7bc`) with zero RGB
differences and zero Vulkan validation errors. Sand, anvil, sapling, and lime stained glass each changed pixels in
70 frames across all four configurations. All 38 saved RGB pairs with all four models visible matched exactly.
