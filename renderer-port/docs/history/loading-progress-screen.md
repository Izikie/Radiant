# Standalone loading progress screen

Minecraft 26.3 extracts the loading screen background through `Screen`,
then submits centered text and flat progress-bar fills through
`GuiGraphicsExtractor` in `LevelLoadingScreen`. `ProgressScreen` uses the
same screen and text extraction for operations that report a text percentage.

Radiant's `LoadingScreenRenderer` submits the dirt or dimension-specific
background to the existing GUI background layer. It submits the gray track,
green fill, and two shadowed text lines to the content layer. The legacy
screen supplies the tint, texture coordinates, geometry, and text positions.
Negative progress omits the bar. Zero progress draws the track, and the fill
width comes directly from the legacy progress value.

This screen runs synchronously during loading and saving, outside the normal
render loop. Vulkan starts and presents a GUI frame at that call site.
Same-frame comparisons use the dedicated OpenGL loading framebuffer. The
legacy window blit uses the rounded GUI dimensions times the scale factor,
which can exceed the window size. That blit belongs to the remaining frame
composition work. These comparisons ran with framebuffers enabled.

## Verification

Production `check.py` at `078b8233` matched 142/142 populated frames
(`run-ns89357b`) with no differing RGB pixels or Vulkan validation errors
across display lists and VBOs, each with render regions on and off.

The focused fixture draws the standalone screen at 743 × 481 before world
entry. It covers default dirt and fixed, full, and stretch custom
backgrounds at automatic GUI scale and scale 1. For each background and
scale, it checks the absent, empty, 37%, and full bar states, counts the
shadowed glyphs, and verifies track and fill pixel coverage.

The fixture at `078b8233` matched 345/345 populated frames, including all
128 targeted loading frames (32 per configuration), with zero differing
RGB pixels and zero Vulkan validation errors (`run-buyuayph`).

Production `check.py` rebuilt without fixture overrides at `078b8233` and
matched 140/140 populated frames across all four configurations
(`run-8w0qlayx`) with zero differing RGB pixels or Vulkan validation errors.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/loading-progress.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-loading-progress.py renderer-port/local/parity/runs/run-buyuayph
python renderer-port/tools/check.py
```
