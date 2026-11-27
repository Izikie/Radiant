# Chest block entities

At `f83466fa`, Vulkan submits single, double, and ender chest models with the lid pose from the OpenGL draw. The breaking
pass uses the OpenGL texture matrix, damage blending, and depth bias.

The chest fixture (`run-mpgh1o7v`) matched all 206 populated frames across the four configurations. The fixture opens and
closes all three lids and exercises double-chest breaking stages 0, 4, and 9 and the cleared overlay. Display-list
captures 20 and 54 in `run/benchmarks/terrain-pair-5581425106246703273` show the lids at different angles and
the breaking texture on the double chest. The production check (`run-tlr1hzsq`) matched all 76 populated frames with
zero differing pixels and zero Vulkan validation errors.

Reproduce the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/chest.init.gradle --warmup 2 --seconds 2`.
