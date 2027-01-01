## Resume on modern-renderer

- **Next step.** Replay the other four phase pairs in the
  [fixed front F5 sword replay](history/world-rendering-sweep.md#fixed-front-f5-sword-replay).
  Measure UV and texture sampling in the same fragment shader to check whether all five discrepancies cross
  the same kind of filter rounding threshold before choosing an interpolation correction.
- **Last verified renderer commit.** `5f692439`. Production `check.py` matched 140/140 populated frames
  with zero differing RGB pixels and zero Vulkan validation errors (`run-v8dxw6k8`).
  The [forced-fallback wide gizmo fixture](history/world-rendering-sweep.md#line-rasterization-without-the-extension)
  matched 218/218 populated frames across all four configurations.
- **Remaining gap.** The [live world and pause lifecycle](history/live-window-composition.md)
  matches at the window back buffer. The slab warmup and wide gizmos match with the line-rasterization
  extension disabled. The fixed front F5 replay traced one sword pixel to a first-layer interpolation
  difference across a filter rounding threshold. The separate player model color difference with plain
  swords, broader live gameplay, and intermittent title and world-rendering differences still need verification.
  Known pixel differences are in [open gaps](open-gaps.md). Read it only when diagnosing a
  difference or updating it.
