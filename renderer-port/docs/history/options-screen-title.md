# In-game Options title

Minecraft 26.3 registers the localized `options.title` as a `StringWidget`
in the Options header. `Screen.extractRenderStateWithTooltipAndSubtitles`
opens the content stratum after the background, and screen widget extraction
submits the title through `GuiGraphicsExtractor`.

Radiant's `GuiOptions` submits the title through the existing screen-content
extraction after the in-world gradient. To match 1.8.9, it centers the text
at y=15 in scaled GUI coordinates and uses the legacy font, white foreground
and offset shadow.

## Same-frame comparisons

Production `check.py` at `abe5556c` matched 103/103 populated frames before
the fixture (`run-s32xci08`) and 99/99 after rebuilding production classes
(`run-cig9rk3p`). Both runs covered all four configurations with zero
differing RGB pixels and zero Vulkan validation errors.

The 743×481 fixed-yaw fixture opened the real `GuiOptions` during the
benchmark's screen phase. At `abe5556c`, `run-zsfv1vpx` matched all 147
populated frames with zero differing RGB pixels and zero Vulkan validation
errors. Each of the 41 title samples submitted one background quad and 14
glyph quads. All 604 pixels changed by the title were over the gradient,
including 328 white foreground pixels and 276 shadow pixels. The title
also matched the main OpenGL framebuffer at every changed pixel.

| Configuration | Exact populated frames | Title over background |
| --- | ---: | ---: |
| Display lists | 36/36 | 10 |
| Display lists with render regions | 35/35 | 10 |
| VBOs | 38/38 | 10 |
| VBOs with render regions | 38/38 | 11 |

The runs used default assets with shader packs, antialiasing and anisotropic
filtering off. Run the fixture from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/options-title.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-options-title.py renderer-port/local/parity/runs/run-zsfv1vpx
python renderer-port/tools/check.py
```
