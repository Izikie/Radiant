# Vulkan title panorama

Minecraft 26.3's `Panorama` extracts animation into GUI render state.
`GuiRenderer` consumes that state before drawing the overlay and the rest
of the GUI, and `CubeMap` submits indexed cube faces through the panorama
pipeline. Radiant follows the same extraction and composition order.

The comparison uses the legacy face textures, model-view poses, projection
and byte opacity for each jittered cube sample. The faces use separate
texture bindings so they retain their individual legacy sampling state.
Vulkan draws the cube to a 256 × 256 color target. It copies that target
before each group of rotated blur taps so all taps in the group sample the
same source. The GUI samples the final copy with Radiant's rotated crop.
This intermediate and the legacy jitter are required for the 1.8.9
appearance. The gradients, logo, splash and widgets follow as GUI draws.
OpenGL continues to present the game in the main window.

The earlier texture-based implementation and its title screen comparisons
are recorded in [worldless title screen](worldless-title-screen.md).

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

## Viewport and snapshot orientation

At twelve fixed poses, the original Vulkan cube differed by 3–216 texels
before blur (`run-edciws1i`). A diagnostic face texture encoded its texel
coordinates and face index. At timer tick 18 and jitter sample 2, 141
pixels selected a different texel or face (`run-xnoooi1a`). OpenGL
transform feedback from `ftransform()` gave all 24 face vertices the same
clip coordinates as Vulkan (`run-hwpoo8lt`).

The cubemap uses the 256-square viewport at the bottom of OpenGL's default
framebuffer. Its absolute Y origin affects interpolation precision on the
comparison GPU. A negative Vulkan viewport anchored at the framebuffer
height reproduced all encoded U, V, and reciprocal-W values for the
isolated jitter sample (`run-pophbd_2`). At `0af0a978`, the same mapping
matched all 25 cubemap snapshots in the animated display-list fixture.
Differences began with the first blur draw (`run-g8_i56la`). Production
matched 63/67 populated frames, with 14 one-level channel differences in
each opening title frame and zero Vulkan validation errors (`run-stzicta8`).

At `2315fda8`, each snapshot copy reverses the framebuffer rows with a
nearest blit. The blur taps and GUI crop use the same texture coordinates
as OpenGL. The cubemap, six blur draws, and seven snapshots retain their
existing order.

The first production run at `2315fda8` matched its opening title frame
and all 13 populated samples before the display-list benchmark crashed
in `BiomeCache` during the creative-inventory scenario (`run-xt2i___h`).
The initial animated display-list comparison matched 24/25 title frames.
Sample 21 differed at 433 pixels, with a maximum channel error of 14.
Most differences fell in the top-right panorama, with a second group
at the bottom edge (`run-qdczcq7w`). The diagnostic readback reused its
filenames in that run, so the first differing intermediate is unknown.

Production `check.py` at `2315fda8` passed 66/66 populated frames across
all four configurations with zero differing RGB pixels and zero Vulkan
validation errors (`run-zwfvfyfr`).

The 743 × 481 animated fixture matched 101/101 title frames and 160/160
populated frames with zero Vulkan validation errors (`run-32o28z11`).
For the first 25 title frames in each configuration, the cubemap and all
six subsequent blur snapshots matched OpenGL. The fixture compared 700
offscreen images in total. Shader packs, antialiasing, and anisotropic
filtering were off.

| Configuration | Exact title frames | Exact populated frames | Exact snapshots |
| --- | ---: | ---: | ---: |
| Display lists | 25/25 | 40/40 | 175/175 |
| Display lists with render regions | 25/25 | 41/41 | 175/175 |
| VBOs | 25/25 | 39/39 | 175/175 |
| VBOs with render regions | 26/26 | 40/40 | 175/175 |

A display-list sweep from phase 0 to 72 in 0.75-tick increments matched
all 679 cubemap and blur snapshots. It matched 96/97 title frames with
zero Vulkan validation errors (`run-69wtbnja`). Sample 66, at phase 48.75,
differed at one splash-text pixel, (532, 137). OpenGL read RGB (2, 1, 1)
and Vulkan read (63, 63, 0). The earlier 433-pixel difference did not
recur in the four-configuration comparison or the phase sweep.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/title-panorama-viewport.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/summarize-title-panorama.py renderer-port/local/parity/runs/run-32o28z11
python renderer-port/local/parity/fixtures/compare-title-viewport-stages.py
python renderer-port/tools/terrain_parity.py run --mode list --init-script renderer-port/local/parity/fixtures/title-panorama-viewport-sweep.init.gradle --seconds 2
python renderer-port/tools/check.py
```
