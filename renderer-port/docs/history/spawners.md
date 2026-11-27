# Mob spawner previews

The existing Vulkan entity submission captures spawner preview mobs through their normal entity renderers. The spawner
fixture (`run-nusmoeq4`) matched all 36 populated frames across the four configurations at `b6d3f87f`. It verified pig
and blaze preview mobs with active smoke and flame particles. Display-list capture 8 in
`run/benchmarks/terrain-pair-5851004364847549985` shows both mobs through their cages.

Reproduce the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/spawners.init.gradle --warmup 2 --seconds 6`.
