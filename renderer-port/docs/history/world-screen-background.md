# In-world screen background

Minecraft 26.3's `Screen.extractRenderStateWithTooltipAndSubtitles`
opens a background stratum before screen content.
`Screen.extractTransparentBackground` submits a colored gradient rectangle
through `GuiGraphicsExtractor.fillGradient`. Radiant uses that extraction
path for `GuiScreen.drawWorldBackground` whenever a world is loaded.

The pause menu uses 26.3's transparent in-game background path to reproduce
the 1.8.9 gradient. The quad interpolates from `0xC0101010` at the top to
`0xD0101010` at the bottom in legacy scaled GUI coordinates. It uses the
legacy source-alpha RGB blend and replaces destination alpha. The background
stratum follows the HUD and standalone FPS line, matching Radiant's screen
order. The OpenGL comparison clears depth at screen entry just as the main
window does.

## Same-frame comparisons

Production `check.py` at `788e41cd` matched 107/107 populated frames
before the fixture (`run-z73aefw2`) and 108/108 after rebuilding production
classes (`run-gzy66d8r`). Both runs covered all four configurations with
zero differing RGB pixels and zero Vulkan validation errors.

The 743×481 fixed-yaw fixture at `788e41cd` used the real pause menu in
the benchmark's screen phase. It matched all 137 populated frames in
`run-3_2n5jvu` with zero differing RGB pixels and zero Vulkan validation
errors. The fixture compared the OpenGL reference before the HUD, after
the HUD, after the FPS line, and after the screen background. Each populated
pause-menu sample submitted one background quad and changed pixels previously
drawn by both the HUD and the standalone FPS line.

| Configuration | Exact populated frames | Gameplay with HUD and FPS | Pause background over HUD and FPS |
| --- | ---: | ---: | ---: |
| Display lists | 33/33 | 23 | 10 |
| Display lists with render regions | 35/35 | 25 | 10 |
| VBOs | 35/35 | 25 | 10 |
| VBOs with render regions | 34/34 | 24 | 10 |

The runs used default assets with shader packs, antialiasing and anisotropic
filtering off. Run the fixture from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/world-screen-background.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-world-screen-background.py renderer-port/local/parity/runs/run-3_2n5jvu
```
