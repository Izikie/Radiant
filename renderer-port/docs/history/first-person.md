# First-person hands and items

Minecraft 26.3's `GameRenderer.renderItemInHand` submits hands and items separately from world features.
At `aac3301f`, Vulkan submits the legacy empty arm as a separate batch after the last world draws.
Both comparison backends clear depth before drawing the arm. It uses the captured legacy projection,
pose, skin, lighting and model parts.

The empty-hand fixture (`run-b6ddrivw`) matched all 73 populated frames across display lists and VBOs
with render regions on and off, with zero differing pixels and zero Vulkan validation errors. Display-list
sample 12 in `run/benchmarks/terrain-pair-9474744584606967669` shows the arm.

Reproduce with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/minecart-spawner.init.gradle --warmup 2 --seconds 4`.
The `first-person-items.init.gradle` fixture equips a sword, enchanted sword, stone and ice after its empty-hand
phase for the next comparison.

The production check at `aac3301f` (`run-mn7gz6oa`) had zero pixel differences in its 94 populated
frames and zero Vulkan validation errors. The initial display-list render-regions suite timed out
during travel to the block gallery. The same-mode rerun (`run-wthls565`) completed and matched all
28 populated frames with zero Vulkan validation errors.
