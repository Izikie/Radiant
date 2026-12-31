# Vulkan title panorama

The panorama and all seven snapshots matched OpenGL across all four
configurations at `2315fda8`. The splash glyph transform at `ee575fac`
fixed the single-pixel difference from the 97-pose sweep and matched 1,008
title frames across all four configurations. An animated 744 × 482 sweep
later located an intermittent difference in cubemap alpha. Restoring the
first sample's alpha writes matched all seven RGBA snapshots at automatic
scale in the fixed-phase probe. Some window pixels still differ during the
final crop. The earlier 433-pixel sample has no intermediate capture.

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

The [early comparisons](archive/title-panorama.md) record the initial projection and rasterization probes.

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

## Transformed splash glyphs

A fixed panorama phase of 48.75 and a splash clock of 12 ms reproduced
the pixel at (532, 137) in display-list mode (`run-6efk7nmx`, sample 13).
The pixel center lies inside the shadow glyph, near a boundary between
two rows in the nearest-filtered font atlas. Transform feedback from
OpenGL's `ftransform()` showed that 88 of the 176 glyph vertices differed
in clip space by up to two float ULPs (`run-0ll6hzye`).

At `ee575fac`, the affine GUI vertex transform rounds the two products
and adds them before adding the translation, matching OpenGL's operation
order. This preserves the pose supplied with the extracted glyphs.
The diagnostic matched all 176 clip positions and the full title frame
at the reproduced pose (`run-dfgy6q9b`).

The 743 × 481 fixture sampled 97 panorama poses and 251 splash clock values
in each configuration. All 252 title frames per configuration matched,
including the transition frame. Every compared title frame submitted
44 transformed glyphs and the full panorama. Shader packs, antialiasing,
and anisotropic filtering were off. The fixture matched all 1,068
populated frames with zero Vulkan validation errors (`run-50ljf7ab`).
The intermittent 433-pixel title discrepancy did not recur.

Production `check.py` at `ee575fac` passed 45/45 populated frames across
all four configurations with zero differing RGB pixels and zero Vulkan
validation errors (`run-qbog84ue`). The production rebuild after removing
the fixture overrides also passed 67/67 frames across all four
configurations with zero differing pixels and zero Vulkan validation
errors (`run-6ro_exnj`).

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/title-panorama-viewport.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/summarize-title-panorama.py renderer-port/local/parity/runs/run-32o28z11
python renderer-port/local/parity/fixtures/compare-title-viewport-stages.py
python renderer-port/tools/terrain_parity.py run --mode list --init-script renderer-port/local/parity/fixtures/title-panorama-viewport-sweep.init.gradle --seconds 2
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/title-splash-parity.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/summarize-title-splash.py renderer-port/local/parity/runs/run-50ljf7ab
python renderer-port/tools/check.py
```

## Cubemap alpha and the final crop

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
