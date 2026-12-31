# Vulkan title panorama early comparisons

The [pass history](../title-panorama.md) records the viewport and snapshot fixes and the current comparison results.

## Same-frame comparisons

The initial production run at `c5f1fce5` matched 48/52 populated frames.
The four opening title frames differed by 7,165 pixels in total, with a
maximum RGB channel error of 2 and zero Vulkan validation errors
(`run-pr0391kq`).

At `26757c4e`, combining the perspective and model-view matrices, using
the legacy component sum order, and matching the float orthographic
coefficients reduced the 743 × 481 diagnostic opening frame from 1,662
differing pixels to three. The first Vulkan cube image differed at five
texels, and its last blur snapshot differed at two texels
(`run-__0rrvcs`, `run-ia6kfbic`).

Production `check.py` at `26757c4e` matched 57/61 populated frames with
zero Vulkan validation errors (`run-9qt_nhem`). In each of the four
configurations, the first title frame had 54 blue-channel values one level
below OpenGL at x=831–853, y=287–304. The paired capture for display lists
is under `run/benchmarks/terrain-pair-992230894253144589`.

The animated 743 × 481 fixture at `26757c4e` sampled 25 title frames
and 24 distinct poses in each configuration. Every title frame
submitted 384 face draws and seven blur snapshots, with three taps per
blur draw. Shader packs, antialiasing and anisotropic filtering were off.
All four configurations finished with zero Vulkan validation errors
(`run-tuuwwhpv`).

| Configuration | Exact title frames | Exact populated frames | Most differing pixels in a title frame | Largest channel error |
| --- | ---: | ---: | ---: | ---: |
| Display lists | 4/25 | 18/39 | 1,171 | 1 |
| Display lists with render regions | 1/25 | 14/38 | 1,255 | 1 |
| VBOs | 2/25 | 17/40 | 1,137 | 2 |
| VBOs with render regions | 3/25 | 19/41 | 1,120 | 1 |

Switching the cubemap quad diagonal or vertically flipping the offscreen
target increased the opening difference. Rotating the vertex order within
each triangle left the same three opening pixels and made little difference
at the two other fixed poses. The intermediate comparisons show that some
errors are already present before blur. The exact source of the remaining
rounding differences is open.

The post-fixture production rebuild at `26757c4e` matched 68/72
populated frames with zero Vulkan validation errors (`run-tfgrzvf2`).
The same 54 one-level blue differences recurred in each opening title
frame. This was the third failed production check for the pass.
