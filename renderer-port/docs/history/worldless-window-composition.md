# Worldless menus and dialogs at the window

Minecraft 26.3's `VulkanGpuSurface` blits the composed color target to the
swapchain with nearest filtering and a vertical flip before presenting.
Radiant compares the Vulkan swapchain readback after this transfer with
the main window's OpenGL back buffer before swapping. At `387ca6ef`, the
ordinary worldless screen comparison switched its OpenGL source from the
offscreen framebuffer to the back buffer, as the startup and standalone
loading comparisons already did. The ordinary comparison runs after screen
and achievement composition and both window transfers.

The fixture samples 24 animated title frames and 46 other states per scale.
It covers the ported worldless menus and dialogs, including both connection
states, terrain download and progress with default, fixed, full, and
stretch backgrounds, and the Options and Video Settings submenus. It
asserts that the OpenGL read framebuffer is zero with `GL_BACK` selected
and that Vulkan submitted both background and content. Each run uses
automatic GUI scale and scale 1. Shader packs, antialiasing, and
anisotropic filtering are off.

At 743 × 481, all 368 sampled non-title states matched, along with 191 of
192 title frames across the four configurations (`run-7ka1gcwk`), with
zero Vulkan validation errors. Display-list sample 7 at automatic scale
differed on 358 pixels in the upper-right panorama (x=623–654, y=38–59,
maximum channel error 10). This resembles the earlier intermittent
[title panorama difference](title-panorama.md). The first differing
panorama intermediate is unknown for both captures.

At 744 × 482, all 368 non-title states and 190 of 192 title frames matched
(`run-ywrbp2y8`), with zero Vulkan validation errors. On every targeted
frame, the OpenGL back buffer matched the OpenGL main framebuffer in RGB.
With VBO render regions, title sample 7 at automatic scale differed on
239 pixels in the upper-right panorama (x=622–644, y=44–59, maximum
channel error 10). Title sample 72 at scale 1 differed on 494 pixels
(maximum channel error 18). The second frame has a comparison count but
the capture policy saved only the first differing image pair in that mode.

A 743 × 481 display-list rerun with the OpenGL source check matched all
140 targeted frames (`run-0z25mf4y`). The original 358-pixel difference
did not recur in that rerun.

Production `check.py` at `387ca6ef` matched 105/105 populated frames before
the fixture (`run-c2gs_hyo`) and 145/145 after rebuilding without overrides
(`run-65ulmnmi`). Both runs had zero differing RGB pixels and zero Vulkan
validation errors across all four configurations.

## Reproduction

Run the fixture at each size with the four default configurations. The
OpenGL source comparison can be added with a second init script and
checked with `--source-control` in the verifier. Rebuild production
afterward.

```powershell
$fixtures = 'renderer-port/local/parity/fixtures'
$env:RADIANT_BLIT_WIDTH = '743'
$env:RADIANT_BLIT_HEIGHT = '481'
python renderer-port/tools/terrain_parity.py run --init-script "$fixtures/worldless-window.init.gradle"
python "$fixtures/verify-worldless-window.py" renderer-port/local/parity/runs/run-7ka1gcwk 743 481
$env:RADIANT_BLIT_WIDTH = '744'
$env:RADIANT_BLIT_HEIGHT = '482'
python renderer-port/tools/terrain_parity.py run --init-script "$fixtures/worldless-window.init.gradle" --init-script "$fixtures/worldless-window-source-control.init.gradle"
python "$fixtures/verify-worldless-window.py" renderer-port/local/parity/runs/run-ywrbp2y8 744 482 --source-control
python renderer-port/tools/check.py
```
