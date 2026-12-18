# Pause-menu title

Minecraft 26.3's `Screen.extractRenderStateWithTooltipAndSubtitles` opens a
content stratum after the background. `PauseScreen` adds the title as a
`StringWidget`, which submits the text through `GuiGraphicsExtractor`.
Radiant extracts the title from `GuiIngameMenu.drawScreen` into the Vulkan
screen-content stratum and submits it after the background.

The screen text path reuses Radiant's GUI glyph extraction. It takes the
localized `menu.game` text, centered at y=40 in scaled GUI coordinates, and
uses the legacy font textures, white foreground and offset shadow. The
comparison draws the same glyphs into its OpenGL reference over the gradient.

## Same-frame comparisons

Production `check.py` at `03716cfe` matched 106/106 populated frames before
the fixture (`run-39e4jxku`) and 101/101 after rebuilding production classes
(`run-g1el_xr9`). Both runs covered all four configurations with zero
differing RGB pixels and zero Vulkan validation errors.

The 743×481 fixed-yaw fixture at `03716cfe` opened the real pause menu during
the benchmark's screen phase. It matched all 165 populated frames in
`run-oxyn2w04` with zero differing RGB pixels and zero Vulkan validation
errors. For each visible title sample, the fixture read the reference before
the background, after the background and after the title. One background
quad and 16 glyph quads were submitted. All 820 pixels changed by the title
lay over pixels changed by the background, including 444 white foreground
pixels and 376 shadow pixels.

| Configuration | Exact populated frames | Gameplay without title | Title over background |
| --- | ---: | ---: | ---: |
| Display lists | 50/50 | 40 | 10 |
| Display lists with render regions | 33/33 | 26 | 7 |
| VBOs | 49/49 | 39 | 10 |
| VBOs with render regions | 33/33 | 23 | 10 |

The runs used default assets with shader packs, antialiasing and anisotropic
filtering off. Run the fixture from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/pause-menu-title.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-pause-menu-title.py renderer-port/local/parity/runs/run-oxyn2w04
```
