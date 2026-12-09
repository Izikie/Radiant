# Chest block entities

At `f83466fa`, Vulkan submits single, double, and ender chest models with the lid pose from the OpenGL draw. The breaking
pass uses the OpenGL texture matrix, damage blending, and depth bias.

The chest fixture (`run-mpgh1o7v`) matched all 206 populated frames across the four configurations. The fixture opens and
closes all three lids and exercises double-chest breaking stages 0, 4, and 9 and the cleared overlay. Display-list
captures 20 and 54 in `run/benchmarks/terrain-pair-5581425106246703273` show the lids at different angles and
the breaking texture on the double chest. The production check (`run-tlr1hzsq`) matched all 76 populated frames with
zero differing pixels and zero Vulkan validation errors.

Reproduce the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/chest.init.gradle --warmup 2 --seconds 2`.

## RenderPearl submission

At `a085e440`, the single, double, and ender chest models use the RenderPearl model pipeline. The
26.3 renderer submits the animated cutout model and then an ordered crumbling model using the same
pose. Radiant keeps the 1.8.9 mesh and texture selection, including the single wide mesh for a
double chest. The crumbling submission uses the legacy texture matrix for crack UVs and retains the
OpenGL damage blend, depth writes, and polygon offset. On AMD OpenGL comparisons with a Vulkan D32
target, the fragment shader retains the existing fixed D24 depth-offset correction.

Production `check.py` matched 108/108 populated frames (`run-wkh1ejx7`) and 102/102 after the fixture
rebuild (`run-j5qzmhpc`). The chest fixture (`run-c5_ybp7p`) matched 225/225 populated frames,
including 136 during the breaking phases. All runs covered all four configurations with zero
differing pixels and zero Vulkan validation errors.
The fixture breaks the double chest from its second half at stages 0, 4, and 9 and the single and
ender chests at stages 1 and 6. The paired captures show all three lids moving during the breaking
phases and the cracks clearing with the lids closed.

| Configuration | Exact frames | Samples for baseline, stages 0 / 4 / 9, and cleared | Capture directory under `run/benchmarks/` |
| --- | ---: | --- | --- |
| Display lists | 57/57 | 16, 28, 40, 50, 64 | `terrain-pair-2289688122727544203` |
| Display lists with render regions | 55/55 | 16, 20, 28, 50, 60 | `terrain-pair-13489503227537776289` |
| VBOs | 54/54 | 16, 22, 30, 42, 60 | `terrain-pair-6402883710981272785` |
| VBOs with render regions | 59/59 | 16, 24, 38, 42, 64 | `terrain-pair-11444450541516258156` |
