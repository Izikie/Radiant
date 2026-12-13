# Mob spawner previews

The existing Vulkan entity submission captures spawner preview mobs through their normal entity renderers. The spawner
fixture (`run-nusmoeq4`) matched all 36 populated frames across the four configurations at `b6d3f87f`. It verified pig
and blaze preview mobs with active smoke and flame particles. Display-list capture 8 in
`run/benchmarks/terrain-pair-5851004364847549985` shows both mobs through their cages.

Reproduce the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/spawners.init.gradle --warmup 2 --seconds 6`.

## Boat preview after a beacon

In 26.3, `SpawnerRenderer.submitEntityInSpawner` passes the display entity, pose and collector to the entity
dispatcher. `AbstractBoatRenderer` submits the hull as an ordinary cutout entity model. Radiant's beacon glow
leaves blending enabled and culling disabled. A boat preview drawn next inherits LEQUAL with depth writes,
`SRC_ALPHA / ONE_MINUS_SRC_ALPHA` for RGB and `ONE / ZERO` for alpha. The previous unculled model pipeline used
the RGB factors for alpha as well. At `6b8faf62`, the model submission retains the cull mode and selects the
existing alpha-replacement pipeline for that cull mode. The hull stays in the entity model draw sequence.

The unmodified-state trace at `50006d0c` (`run-vis25t8q`) observed the beacon-to-boat state in all four
configurations and matched 105/105 populated frames in RGB. The powered creeper also left depth writes
disabled for the following slime body. RenderPearl already handled that body and the slime's blended shell.
The trace recorded no `MODEL_BLEND`, `OPAQUE_MODEL` or `LIVING_TRANSLUCENT` submissions.

The alpha fixture gives the boat a half-alpha tint only when it inherits the beacon state. It reads alpha from
the Vulkan capture and measures pixels changed by the hull in OpenGL that retain their value through the
end of the frame. With the previous pipeline factors, all 86 measured hull pixels differed in alpha across
10 VBO samples (`run-_tzyfxtr`). With the fix, all 669 measured hull pixels matched in alpha across 83 samples
in the four configurations (`run-wza99_vo`). All 139 populated fixture frames matched in RGB, with zero Vulkan
validation errors.

Production `check.py` at `6b8faf62` matched 105/105 populated frames in `run-wgtnxtpl` with zero differing RGB
pixels and zero Vulkan validation errors across all four configurations.

Reproduce the alpha fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/spawner-boat-alpha.init.gradle --warmup 2 --seconds 5`.
Run `python renderer-port/local/parity/fixtures/verify-spawner-boat-alpha.py <run-directory>` to check the hull
alpha results. Set `RADIANT_SPAWNER_ALPHA_CONTROL=1` for the previous alpha factors and use `--mode vbo` for
the fixture and `--control` for the verifier to reproduce the control.
