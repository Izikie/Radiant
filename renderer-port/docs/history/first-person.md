# First-person hands and items

**Current state.** At `3080ceea`, Vulkan submits first-person hands, held items and maps in a separate batch after the
last world draws, matching same-frame Radiant OpenGL across display lists and VBOs with render regions on and off. The
latest production check passed 116/116 populated frames at `38bd0d6f` (`run-4dl98bbn`). Overlays from
`ItemRenderer.renderOverlays` are not ported yet.

- Hand and items (`aac3301f`, `a7312800`): both backends clear depth before the arm. Held items share the hand pass and
  use the captured culling and depth-write state.
- Held glint (`758c9f8a`, `3080ceea`): the coordinates start with the texture translation and accumulate in quad slot
  order, with the X product fused before Y. Other orders left one-level differences. 233/233 populated frames matched
  with frozen and live glint phases (`run-ge45xp3x`).
- Maps (`fa5a8fab`): both arms, paper background, map pixels and decorations draw in OpenGL order with the legacy
  premultiplied blend and preserved destination alpha. A map update invalidates its cached texture snapshot. 116/116
  populated frames matched (`run-g4oaenne`).
- Fixtures in the ignored `renderer-port/local/parity/fixtures/`: `first-person-plain` (`--warmup 2 --seconds 1`),
  `first-person-glint-x-first-sweep` (`--warmup 1 --seconds 3`) and `first-person-map` (`--warmup 2 --seconds 2`).
  Run with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/<name>.init.gradle`.
- Run IDs, capture directories and rejected experiments are in [the probe record](archive/first-person.md).
