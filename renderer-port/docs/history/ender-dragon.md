# Ender Dragon

**Current state.** The dragon's normal body, dissolve mask, depth-equal dissolve body and eyes, hurt overlay, death rays
and healing beam use RenderPearl, as do the End Crystal base and animated parts. All recorded differences are resolved.
Latest renderer fix: `7bdc79f4` (`check.py` 117/117, spectator fixture 143/143, zero differing RGB pixels and zero Vulkan
validation errors).

Run IDs, per-commit measurements and probes are in [the run record](archive/ender-dragon-runs.md). Read it only to reproduce an old result.

## How each draw reproduces 1.8.9

- Body: opaque living-model pipeline, LEQUAL with depth writes. Mirrored parts use front-face culling and keep the
  original triangle indices, which preserves interpolation order (`06374212`).
- Normal lighting: invert the model-view matrix in double precision and round to float before the legacy normal rescale
  (`57a51a92`).
- Dissolve: the mask draws with alpha strictly greater than `deathTicks / 200`, then the body draws at depth equality.
  Both use front-face culling for mirrored parts and keep OpenGL vertex order (`ca021843`).
- Eyes: one-plus-one blending at depth equality, no depth writes, reversed winding for mirrored parts (`caafd655`).
- Hurt overlay: untextured red model at depth equality with source-alpha blending, between body and eyes (`b4b2fe7c`).
- Death rays: triangle list, source-alpha-plus-one, LEQUAL without depth writes (`f73227a9`).
- Healing beam: eight textured quads with the original diagonals, LEQUAL with depth writes (`de88cbaa`).
- End Crystal: opaque entity model path with the 1.8.9 poses, lighting, alpha test and cull state (`07b42394`).
- Spectator blending: mirrored wings and legs keep front-face culling and quad order with the inherited source-alpha
  blend (`7bdc79f4`).

## Fixture pitfall

A fixture that skips `LayerEnderDragonEyes` must still restore `GL_LEQUAL`. Returning early leaves OpenGL at `GL_EQUAL`,
and terrain disappears after the dragon is removed. `dragon-expiry-depth` is the corrected fixture.

## Reproduction

Run `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/<name>.init.gradle`
with these names and arguments.

| Fixture | Arguments |
| --- | --- |
| `dragon-model`, `dragon-overlays`, `dragon-effects`, `ender-crystal` | `--warmup 2 --seconds 2` |
| `spectator-dragon` | `--warmup 1 --seconds 2` |
| `dragon-normal-verified`, `dragon-eyes-isolated` | `--warmup 2 --seconds 3` |
| `dragon-eyes-control` | `--mode vbo-regions --warmup 1 --seconds 3` |
| `dragon-dissolve-fixed` | `--warmup 1 --seconds 8` |
| `dragon-expiry-depth` | `--warmup 1 --seconds 3` |
