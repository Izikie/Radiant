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

## Alpha and crop diagnosis before the fix

The 744 × 482 animated window fixture paired 1,024 title frames with all
7,168 cubemap and blur snapshots across the four configurations
(`run-c_oz8ht8`). The cubemap RGB matched on all 1,024 frames. Three frames
first differed in RGB after one blur draw. In each, OpenGL had one zero-alpha
texel in the cubemap snapshot and Vulkan had 255 at the same texel. The
first blur difference covered three texels, one per rotated tap. All four
configurations reported zero Vulkan validation errors.

| Configuration | Phase | Cubemap texel (texture coordinates) | Final blur RGB differences | Window RGB differences |
| --- | ---: | --- | ---: | ---: |
| Display lists | 37.39836 | (119, 71) | 50 | 100 |
| Display lists with render regions | 124.82953 | (34, 254) | 59 | 0 |
| VBOs | 37.36968 | (158, 219) | 62 | 313 |

A fixed-phase display-list probe cleared the Vulkan cubemap alpha to zero,
enabled alpha writes on the first six faces, then used RGB-only writes for
the remaining jitter samples and blur taps (`run-caryad6c`). The OpenGL
viewport had zero alpha before the cubemap draw in all 12 replay frames.
All 84 snapshots matched alpha. All 42 snapshots at automatic scale
matched RGBA. Five scale-1 frames each had one differing cubemap RGB texel,
and all six subsequent snapshots on those frames matched RGBA. Window
differences remained, including 41 pixels at phase 37.36968 at both scales.

A crop probe confirmed that OpenGL enables blending and alpha testing for
the final crop (`run-ialecn_3`). At window pixel (88, 146), the main
framebuffer held RGB (111, 117, 113) from the preceding title frame before
the phase 37.36968 crop. The crop left that pixel unchanged. Vulkan's
worldless frame clears the destination color each frame and its title crop
uses a disabled alpha cutoff. The alpha-write change was a fixture override.

After rebuilding without the overrides, production `check.py` matched
144/144 populated frames across all four configurations with zero differing
RGB pixels and zero Vulkan validation errors (`run-lxufbxqp`, docs-only
HEAD `f3637478` over renderer commit `387ca6ef`).

The local fixtures log the phase, GUI scale and stage differences by frame
ID. The replay alternates the three captured phases with phase zero and
samples the destination immediately before and after the crop.

```powershell
$fixtures = 'renderer-port/local/parity/fixtures'
$env:RADIANT_BLIT_WIDTH = '744'
$env:RADIANT_BLIT_HEIGHT = '482'
$env:RADIANT_TITLE_FRAMES = '128'
python renderer-port/tools/terrain_parity.py run --init-script "$fixtures/title-window-stages.init.gradle"
$env:RADIANT_TITLE_FRAMES = '6'
$env:RADIANT_TITLE_PHASES = '37.39836,37.36968,124.82953,0'
$env:RADIANT_TITLE_ALPHA_WRITE = '1'
python renderer-port/tools/terrain_parity.py run --mode list --init-script "$fixtures/title-window-crop.init.gradle"
```
