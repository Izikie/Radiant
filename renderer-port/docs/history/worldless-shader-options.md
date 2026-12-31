# Worldless Shader Options

Minecraft 26.3's `OptionsSubScreen` registers a title, settings and footer as widgets.
`AbstractSliderButton` extracts the track, handle and text in order. Radiant extracts the tiled dirt
background, legacy option grid, footer buttons and deferred tooltip. The shader slider submits its
two original handle sprites between the track and label.

Selecting a shader pack can keep the worldless preview open through the Shaders menu and Shader
Options. The fixture uses synthetic option data and the Shaders button's normal action, then visits
a nested option page and returns through Done. It briefly sets the shader-selection flag when
opening the preview and restores it before drawing. The fixture captures a visible delayed tooltip,
option and slider rows, and both page titles. The six pre-port OpenGL captures are in
`run-t4ufky8j`.

## Verification

Production `check.py` at `49d44132` matched 96/96 populated frames (`run-ind6s1jw`) with zero
differing RGB pixels and zero Vulkan validation errors.

At `47a758bc`, all 24 captures for this screen matched the OpenGL window back buffer at 783 × 481
with zero differing RGB pixels and zero Vulkan validation errors. The fixture used display lists and
VBOs with render regions on and off, with shader packs, antialiasing and anisotropic filtering off
during drawing and readback (`run-0cocmhgl`).

The shared run matched 217/217 populated frames, including 120 screen frames. The 25 states
comparable with the legacy captures kept byte-identical OpenGL PNGs.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/remaining-screens.init.gradle
python renderer-port/local/parity/fixtures/verify-remaining-screens.py renderer-port/local/parity/runs/run-0cocmhgl
python renderer-port/tools/check.py
```
