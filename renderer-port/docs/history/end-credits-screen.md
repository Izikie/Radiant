# End credits screen

Minecraft 26.3's `WinScreen` extracts the background separately from a
scroll-translated stratum containing the logo and visible lines. Radiant
uses its 1.8.9 repeating dirt texture with the original vertical
coordinates and fade, the two legacy logo sprites, and the shadowed
poem and credits glyphs. The translated stratum preserves the legacy
line spacing, centering, obfuscation seed, culling, and final-line pinning.

26.3 extracts its vignette before the translated stratum. Radiant
extracts the vignette at the end of the screen content so the legacy
multiply also darkens the logo and glyphs. The pipeline uses Radiant's
source and destination blend factors.

The fixed-yaw 743×481 fixture opens the production credits screen at
eight scroll positions covering fade-in, the clipped logo, the logo
with the first poem lines, obfuscated text, the credits transition,
centered text, final-line pinning, and fade-out. Each mode samples two
frames per position, checks the extracted elements, and compares the
same-frame OpenGL reference against the main OpenGL framebuffer.

At `7d09555d` the fixture matched 187/187 populated frames, including
all 64 End credits frames (`run-tuv3qcz7`). Production `check.py` at
the same commit matched 99/99 populated frames (`run-tkzvdh5m`) and
112/112 after rebuilding production classes (`run-x2aqmxa2`). All
runs covered display lists and VBOs with render regions on and off,
with zero differing RGB pixels and zero Vulkan validation errors.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/end-credits.init.gradle --seconds 4
python renderer-port/local/parity/fixtures/verify-end-credits.py renderer-port/local/parity/runs/run-tuv3qcz7
```
