# Skull block entities

At `8f7c147b`, Vulkan captures the placement, rotation, and texture from the OpenGL draw. The breaking pass uses the
OpenGL cull state alongside its texture transform, blend, and depth bias.

The fixture (`run-a65wlymd`) matched all 246 populated frames across the four configurations. It exercised a partly
occluded floor-mounted player head, a wall-mounted zombie head, and breaking stages 0, 4, and 9 on both heads before
clearing the overlays. The production rebuild and check (`run-61a9xhmh`) matched all 68 populated frames with zero
differing pixels and zero Vulkan validation errors.

Reproduce the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/skull.init.gradle --warmup 2 --seconds 2`.

## RenderPearl submission

At `608f01e9`, placed skulls use the RenderPearl model and crumbling pipelines shared with chests.
Minecraft 26.3 extracts the skull type, texture, and floor or wall transform, then submits the
cutout model and an order-1 crumbling overlay. Radiant feeds its existing skull meshes, textures,
and poses into the model submission. The ordered overlay keeps the 1.8.9 skeleton-head mesh for
every skull type, including player and zombie heads. It uses the legacy texture matrix for crack
UVs, disables culling as the OpenGL skull draw does, and retains the legacy damage blend and
depth offset, including the shared D24 correction on AMD OpenGL comparisons with a Vulkan D32 target.

Production `check.py` matched 100/100 populated frames (`run-qthbw98e`) and 95/95 after the fixture
rebuild (`run-mpdzpmpu`). The expanded skull fixture
(`run-d22ufjub`) matched 244/244 populated frames, including 144 sampled during breaking phases.
All runs covered all four configurations with zero differing pixels and zero Vulkan validation errors.
The fixture shows skeleton, wither skeleton, wall-mounted zombie, player, and creeper heads, with
partial occlusion. It applies breaking stages 0, 4, and 9 to all five. Stage 0 leaves the sampled
pixels unchanged, stages 4 and 9 show cracks on each head, and the cleared images match the baseline.

| Configuration | Exact frames | Samples for baseline, stages 0 / 4 / 9, and cleared | Capture directory under `run/benchmarks/` |
| --- | ---: | --- | --- |
| Display lists | 59/59 | 14, 26, 38, 50, 62 | `terrain-pair-6354504572210652729` |
| Display lists with render regions | 64/64 | 14, 26, 38, 50, 62 | `terrain-pair-8170983981860892693` |
| VBOs | 61/61 | 16, 28, 40, 52, 64 | `terrain-pair-18044765373814219172` |
| VBOs with render regions | 60/60 | 16, 28, 40, 52, 64 | `terrain-pair-3888161998930703601` |
