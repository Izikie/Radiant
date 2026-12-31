# Final framebuffer-to-window blit

Minecraft 26.3's RenderPearl surface does a nearest-filtered color blit
before presenting. Its Vulkan backend reverses the vertical axis and
limits the copy to the surface and source extents. Radiant retains that
transfer and present order.

The main game framebuffer takes the existing one-to-one OpenGL blit.
The standalone loading screen uses a viewport rounded up to the GUI scale.
At 743 × 481 with automatic scale, its window quad stretches the framebuffer
to 744 × 482 from the bottom left. The window clips the top row and right
column. Vulkan receives the same rounded extent and groups destination
pixels into one-to-one blit regions with the same nearest source texels.
The final transfer flips those regions into the swapchain. Loading samples
compare the swapchain image with the OpenGL back buffer before swapping.

The first 743 × 481 back-buffer fixture (`run-3jket1b2`, display lists)
found 62,057 differing RGB pixels in the first automatic-scale loading
frame. Applying the legacy nearest stretch and crop to that captured
Vulkan image matched every pixel. A single scaled Vulkan transfer
(`run-decgxobe`) left 878 differences in the same pose, all on row 239
or column 372. One-to-one regions make the nearest choices explicit.

The fixture exercises the default dirt and fixed, full, and stretch custom
backgrounds at automatic GUI scale and scale 1. Each background is sampled
with the bar absent, empty, 37 percent full, and full. It checks glyph and
bar coverage in the presented window. It also compares the ordinary
OpenGL blit with a legacy quad drawn from the same in-world framebuffer.
Shader packs, antialiasing, and anisotropic filtering are off.

## Verification

Both fixtures at `79d3baa7` reported zero differing RGB pixels and zero
Vulkan validation errors across display lists and VBOs, each with render
regions off and on.

| Window | Run | All populated frames | Targeted loading frames | OpenGL blit vs. legacy quad |
| --- | --- | ---: | ---: | ---: |
| 743 × 481 | `run-gbukn1o3` | 326/326 | 128/128 | 32/32 |
| 744 × 482 | `run-8mxtq12n` | 324/324 | 128/128 | 32/32 |

Production `check.py` rebuilt without fixture overrides at `79d3baa7`
and matched 111/111 populated frames across the four configurations
(`run-ds_mptqp`), with zero differing RGB pixels and zero Vulkan
validation errors.

## Reproduction

```powershell
$env:RADIANT_BLIT_WIDTH = '743'
$env:RADIANT_BLIT_HEIGHT = '481'
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/window-blit.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-window-blit.py renderer-port/local/parity/runs/run-gbukn1o3 743 481
$env:RADIANT_BLIT_WIDTH = '744'
$env:RADIANT_BLIT_HEIGHT = '482'
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/window-blit.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-window-blit.py renderer-port/local/parity/runs/run-8mxtq12n 744 482
python renderer-port/tools/check.py
```
