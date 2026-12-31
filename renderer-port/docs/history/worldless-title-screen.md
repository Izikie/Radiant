# Worldless title screen

This history covers the earlier title screen comparison. The cubemap and blur
port is tracked in [Vulkan title panorama](title-panorama.md).

Minecraft 26.3's `TitleScreen` extracts the animated panorama, widgets,
logo, splash and version text. `Panorama` supplies the spin through GUI
render state and extracts the overlay separately. `GuiRenderer` draws the
cubemap ahead of the GUI strata. `LogoRenderer` supplies the texture
regions and `SplashRenderer` supplies an affine pose for the pulsating
text.

Radiant's panorama uses a jittered six-face cubemap, repeated framebuffer
copies and blur, and a rotated crop of the last 256 × 256 texture. That
legacy texture supplies the Vulkan panorama draw. The comparison uploads
only that intermediate after OpenGL draws the crop and samples it with the
same coordinates and filtering.
This retains the reference blur and custom panorama input without moving
the logo or widgets into the panorama. The cubemap and blur still depend on
OpenGL.

Vulkan submits the two legacy gradients in the screen background stratum
and extracts the logo regions, splash glyphs, version and copyright text,
and button sprites and labels as screen content. The content retains the
legacy layering where elements overlap. The splash uses the current OpenGL
model-view and projection matrices to place its glyphs in clip space. The
first implementation normalized the transformed glyph positions before
projecting them again and produced intermittent single-pixel differences
on the splash.

## Same-frame comparisons

The 743 × 481 fixture samples 24 title frames before launching the
world benchmark and includes the title frame during the transition. It
checks that the panorama texture changes, verifies
both gradients and both layouts of the split logo, and checks the
transformed splash, footer text and menu sprites. It moves the pointer
over Singleplayer, Multiplayer, Options, Quit, Language, Login and
Benchmark Suite and checks the corresponding hover sprites. Shader
packs, antialiasing and anisotropic filtering were off.

At `2bc75807`, the first production run found a one-pixel splash difference
in the VBO render-regions startup frame (`run-h0380g0o`). The first title
fixture found one splash pixel in each of two title frames
(`run-b1h909iw`). Clip-space projection in `41acddbb` passed production
with 100/100 populated frames (`run-s4a31q8k`). The 24-frame fixture
matched 95/96 title frames and found a 42-pixel panorama difference at
x=631–636, y=53–59 in one VBO render-regions frame
(`run-uwyhjtkc`, sample 10). The cropped pair isolated the difference from
the logo and splash. Commit `38c89e8b` moved the snapshot after the
OpenGL panorama draw.

The rerun at `38c89e8b` matched 205/205 populated frames, including all 100
title frames, with zero differing RGB pixels and zero Vulkan validation
errors (`run-pllyiv_f`).

| Configuration | Exact populated frames | Exact title frames |
| --- | ---: | ---: |
| Display lists | 51/51 | 25/25 |
| Display lists with render regions | 51/51 | 25/25 |
| VBOs | 52/52 | 25/25 |
| VBOs with render regions | 51/51 | 25/25 |

After rebuilding the production classes, `check.py` at `38c89e8b`
matched 100/100 populated frames across all four configurations with zero
differing RGB pixels and zero Vulkan validation errors (`run-4qh0qxda`).

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-title.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-title.py renderer-port/local/parity/runs/run-pllyiv_f
python renderer-port/tools/check.py
```
