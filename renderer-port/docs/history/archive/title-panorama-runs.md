# Vulkan title panorama

**Current state.** At `790ce067`, the fixed-phase replay at 744 × 482 matched all 64 title
frames and all 448 RGBA snapshots across all four configurations at
automatic GUI scale and scale 1. The first cubemap sample writes alpha,
later samples and blur taps preserve it, and the crop applies the legacy
alpha cutoff over the retained main framebuffer. A 743 × 481 animated
sweep matched all 1,024 title frames and all 7,168 RGBA snapshots. A live resize between
743 × 481 and 744 × 482 matched all 48 title and 48 loading presentations,
including the first frame after each resize (`run-932afa7v`).
The animated sweep with only final window readbacks matched all 4,096
title frames at 743 × 481 and 744 × 482. The historical window differences
did not recur in that sweep or in 64 [cold-start launches](#cold-start-window-comparison)
with one window comparison per process.

The splash glyph transform difference is fixed at `ee575fac`. Open: the earlier intermittent title differences
did not recur in the later sweeps, and their cause is unidentified.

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
are recorded in [worldless title screen](../worldless-title-screen.md).

The [early comparisons](title-panorama.md) record the initial projection and rasterization probes.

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

The [animated diagnosis](title-panorama.md#alpha-and-crop-diagnosis-before-the-fix)
found three phases where OpenGL left a cubemap texel at its clear alpha
and Vulkan initialized that texel to opaque. Blurring the texel spread
the RGB difference, and OpenGL's crop then blended over or kept the
previous main framebuffer color.

At `790ce067`, Vulkan clears its cubemap with the default framebuffer's
clear color and enables RGBA writes for the first jitter sample only.
Subsequent samples and blur taps use the RGB write mask. The final crop
uses the active OpenGL alpha-test reference with the existing blend
pipeline. Vulkan retains its own main target across title frames and
initializes a fresh target from the main framebuffer's last clear color.
Startup splash and standalone loading draws use a separate color target,
so their presentations preserve the main target's color.

The 744 × 482 replay cycled phases 37.39836, 37.36968, 124.82953 and 0
twice at each GUI scale. All 64 title window frames and all 448 cubemap and
blur RGBA snapshots matched across the four configurations
(`run-ulwmq5v3`). The run also matched all 368 other targeted worldless
presentations. Production `check.py` matched 141/141 populated frames with
zero differing RGB pixels and zero Vulkan validation errors
(`run-wlfh488r`).

The 743 × 481 animated sweep matched all 1,024 title frames and 7,168
RGBA snapshots at automatic GUI scale and scale 1 across all four
configurations with zero Vulkan validation errors (`run-sm47ehb5`). The benchmark after the screen fixture
differed at one block gallery pixel in display-list render-regions mode
(sample 377, at (383, 257), with a maximum channel error of 21).
The production client and dev classes rebuilt successfully after the fixtures.

```powershell
$fixtures = 'renderer-port/local/parity/fixtures'
$env:RADIANT_BLIT_WIDTH = '744'
$env:RADIANT_BLIT_HEIGHT = '482'
$env:RADIANT_TITLE_FRAMES = '8'
$env:RADIANT_TITLE_PHASES = '37.39836,37.36968,124.82953,0'
python renderer-port/tools/terrain_parity.py run --init-script "$fixtures/title-window-crop.init.gradle"
Remove-Item Env:RADIANT_TITLE_PHASES
$env:RADIANT_BLIT_WIDTH = '743'
$env:RADIANT_BLIT_HEIGHT = '481'
$env:RADIANT_TITLE_FRAMES = '128'
python renderer-port/tools/terrain_parity.py run --init-script "$fixtures/title-window-alpha.init.gradle"
```

## Live resize

Minecraft 26.3 resizes its main target from the extracted window
dimensions before rendering. Radiant's comparison recreates the
targets when the Vulkan surface extent changes. The first title draw
uses the recreated OpenGL framebuffer's clear color. The next title
draw loads the previous Vulkan main color. The loading draw uses the
auxiliary target and the rounded presentation extent.

At renderer commit `790ce067`, the fixture resized the GLFW window
through Radiant's normal resize handler from 744 × 482 to 743 × 481 and
back, at automatic GUI scale and scale 1, with both comparison windows
hidden by the benchmark. It compared two baseline
frames and the first two frames after each resize for the animated
title screen and the standalone loading screen with its default dirt
background and a 37 percent progress bar. At 743 × 481, the automatic-scale
loading blit used a 744 × 482 viewport and scale 1 used a 743 × 481 viewport.

All 48 title frames and all 48 loading frames matched, including all
32 first frames after resize. The full fixture matched 247/247 populated
frames with zero differing RGB pixels and zero Vulkan validation errors
across display lists and VBOs, each with render regions off and on
(`run-932afa7v`). Shader packs, antialiasing and anisotropic filtering
were off.

The production rebuild at docs commit `c1bf6daf` used renderer code
from `790ce067`. Production `check.py` matched 145/145 populated frames
with zero differing RGB pixels and zero Vulkan validation errors
(`run-3v7at6lh`).

```powershell
$fixtures = 'renderer-port/local/parity/fixtures'
python renderer-port/tools/terrain_parity.py run --init-script "$fixtures/live-resize.init.gradle"
python "$fixtures/verify-live-resize.py" renderer-port/local/parity/runs/run-932afa7v
python renderer-port/tools/check.py
```

## Animated window comparison

The title sweep sampled 256 consecutive frames per GUI scale with the
natural panorama and splash animation. It compared the OpenGL back buffer
and Vulkan swapchain after the final window transfers. It omitted cubemap,
blur, crop and main framebuffer readbacks. Each sample records the panorama
phase, splash text and splash clock. The fixture saves the first differing
image pair per configuration and scale along with those values.

Each size matched all 2,048 title frames at automatic GUI scale and scale 1
across all four configurations. The 744 × 482 sweep used `run-nu6ud_bi`.
For 743 × 481, the VBO modes used `run-l_40z5qo` and the display-list modes
used `run-s3dk9qce`. The initial odd-size display-list runs ended when
the fixture rejected the launcher's replacement title screen. The rerun
followed the replacement screen. Vulkan reported zero validation errors
for all complete runs. Shader packs, antialiasing and anisotropic filtering
were off. The intermittent differences did not recur, so the sweep produced
no differing frame pair for replay.

After rebuilding without the fixture, production `check.py` at docs commit
`5dbc8e0a` verified renderer `790ce067` on 145/145 populated frames with
zero differing RGB pixels and zero Vulkan validation errors (`run-yt4wz987`).

```powershell
$fixtures = 'renderer-port/local/parity/fixtures'
$env:RADIANT_TITLE_WIDTH = '744'
$env:RADIANT_TITLE_HEIGHT = '482'
python renderer-port/tools/terrain_parity.py run --init-script "$fixtures/title-window-sweep.init.gradle"
python "$fixtures/verify-title-window-sweep.py" renderer-port/local/parity/runs/run-nu6ud_bi 744 482
```

## Cold-start window comparison

At renderer commit `790ce067`, all 64 launches matched pixel for pixel
with zero Vulkan validation errors (`run-8c3lswuc`). The matrix combined
743 × 481 and 744 × 482 windows, all four OpenGL configurations, two GUI
scales and offsets of 0, 1, 2 and 7 frames. Automatic scale offsets start
at the opening title. For scale 1, the fixture changes scale immediately
before the second title frame and counts offsets from that frame.

Each case starts a fresh client process and game directory. It compares
the OpenGL back buffer and Vulkan swapchain once and checks that the title
panorama and screen content were submitted. The fixture disables comparison
readbacks for the startup splash and every preceding title frame. Shader
packs, antialiasing and anisotropic filtering were off. The logged panorama
phases ranged from 0.0 to 12.26. The splash clocks ranged from 22 to 950 ms,
and the launches drew 58 distinct splash texts. The earlier differences did
not recur, so there is no new differing pair for replay.

After rebuilding without the fixture, production `check.py` at docs commit
`d53542e7` verified renderer `790ce067` on 141/141 populated frames with
zero differing RGB pixels and zero Vulkan validation errors (`run-acf_d4fo`).

```powershell
python renderer-port/local/parity/fixtures/title-cold-start.py
```
