# In-game death screen

Minecraft 26.3's `DeathScreen` extracts a full-screen gradient in the
background stratum and submits widgets and text in the screen-content
stratum. Radiant uses those strata with the 1.8.9 gradient colors, doubled
title, localized score with a yellow value, hardcore notice and legacy
button artwork. The title extraction carries the same scale and integer
centering as the OpenGL draw.

Radiant submits the text before the buttons to preserve 1.8.9 stacking
when a short window puts the hardcore notice and its action button on
the same rows.

## Same-frame comparisons

The 743×481 fixed-yaw fixture opens the death screen in survival and
integrated-server hardcore with a score of 12345. It checks the gradient,
title, score, hardcore notice and button sprites before and after the
normal 20-tick delay, including a hover on each enabled action. It also
checks the OpenGL comparison against the affected pixels in the main
OpenGL framebuffer. Shader packs, antialiasing and anisotropic filtering
are off.

Fixture `run-u7fog_qr` at `1f43b2c0` matched 270/270 populated frames,
including 168 with the death screen visible, with zero differing RGB
pixels and zero Vulkan validation errors.

Production `check.py` at `1f43b2c0` rebuilt the client after the fixture
and matched 106/106 populated frames across all four configurations
with zero differing RGB pixels and zero Vulkan validation errors
(`run-k6zzly3w`).

| Configuration | Exact populated frames | Death screen visible |
| --- | ---: | ---: |
| Display lists | 67/67 | 43 |
| Display lists with render regions | 71/71 | 41 |
| VBOs | 65/65 | 42 |
| VBOs with render regions | 67/67 | 42 |

Run the fixture from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/death-screen.init.gradle --seconds 5
python renderer-port/local/parity/fixtures/verify-death-screen.py renderer-port/local/parity/runs/run-u7fog_qr
python renderer-port/tools/check.py
```
