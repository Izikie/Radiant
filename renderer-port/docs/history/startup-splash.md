# Startup splash

Minecraft 26.3's `LoadingOverlay.extractRenderState` sets a brand background
and submits logo blits through `GuiGraphicsExtractor`. `GameRenderer` applies
the GUI clear color and renders the extracted GUI state. Radiant uses that
GUI extraction path for the synchronous splash in `Minecraft.drawSplashScreen`.
It submits the background and the centered 256 × 256 logo as two textured
quads. The background samples the origin of the same texture. The legacy
texture, sampler, blend and alpha-test state supply the blit inputs.

OpenGL draws the splash to a framebuffer whose dimensions round up to
multiples of the GUI scale. Its copy to the window uses a bottom-left viewport
of the same size, so the window clips the extra pixels at the top and right.
Vulkan uses the GUI scale and the excess height to place the blits directly
in the window-sized GUI pass. The comparison reads the OpenGL back buffer
before the swap.

## Verification

The first 743 × 481 fixture at `eb8268e9` exposed 5,564 differing logo pixels
in its first display-list sample (`run-m0zjy11i`). The OpenGL viewport was
one pixel taller than the window. Moving the Vulkan logo up one row matched
every pixel in that pair.

Production `check.py` at `1c128d82` matched 136/136 populated frames
(`run-lz6xqjma`). All four configurations produced an exact 854 × 480
startup frame with 21,344 non-white logo pixels. Vulkan reported zero
validation errors.

The 743 × 481 fixture at the same commit matched 152/152 populated frames
(`run-__1ihypc`), including all four startup captures with 21,344 non-white
logo pixels each. Automatic GUI scale used a 744 × 482 OpenGL splash
framebuffer. Both runs used framebuffers and reported zero validation errors.

```powershell
python renderer-port/tools/check.py
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/startup-splash.init.gradle --seconds 2
& renderer-port/local/parity/fixtures/verify-startup-splash.ps1 renderer-port/local/parity/runs/run-__1ihypc
```
