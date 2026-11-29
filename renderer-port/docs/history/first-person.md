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

At `a7312800`, held items share the hand pass and use the captured culling and depth-write state.
The plain fixture (`run-76emg011`) matched all 76 populated frames across the four configurations,
with zero differing pixels and zero Vulkan validation errors. Its phases are the empty hand,
an iron sword, stone and translucent ice. Reproduce with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/first-person-plain.init.gradle --warmup 2 --seconds 1`.

The enchanted sword still differs by one channel level on a small number of pixels.
In the fixed-phase fixture (`run-d60xdlrf`), sample 20 had 17 differences. The pair is in
`run/benchmarks/terrain-pair-1899912553919515336`. Forcing nearest filtering on both backends
matched all 26 populated frames (`run-np5fvwsx`). A fragment probe of the second glint pass with
linear filtering and replacement blending found 49 pixels with different sampled red values
(`run-czht1i0v`). The fixed-phase diagnostic with slot-dependent fused UV arithmetic left two
color differences per enchanted frame, at (848, 288) and (771, 398) in sample 11
(`run-hiuw0gt7`, `run/benchmarks/terrain-pair-16188223695188496209`).
Production keeps linear filtering and the existing UV transform.

Reproduce with `python renderer-port/tools/terrain_parity.py run --mode list --init-script renderer-port/local/parity/fixtures/first-person-glint-fixed.init.gradle --warmup 2 --seconds 1`.
Set `RADIANT_GLINT_NEAREST=1` for the nearest test or `RADIANT_GLINT_VERTEX_FMA=1` for the
vertex arithmetic test. Use `first-person-glint-probe.init.gradle` with `RADIANT_GLINT_PROBE=texel`
for the red-channel sample probe.

The production check at `a7312800` (`run-hum3od6m`) matched all 44 populated frames across
the four configurations, with zero differing pixels and zero Vulkan validation errors.
