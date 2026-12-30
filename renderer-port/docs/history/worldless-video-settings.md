# Worldless Video Settings

Minecraft 26.3's `VideoSettingsScreen` uses `OptionsSubScreen` to register
a title header, an options list, and a Done footer. `Screen` extracts the
background, then the registered widgets, then deferred elements such as
tooltips. Radiant feeds its opaque tiled dirt background, title and version
glyphs, and existing 1.8.9 controls into those GUI strata. The opaque dirt
background reproduces the legacy menu without a panorama contribution.
The tooltip stratum uses the existing Graphics tooltip's background,
text, placement, and hover delay through the shared GUI renderer.

## Same-frame comparisons

The 743 × 481 fixture clicks Options from the title menu, then Video
Settings. It samples the initial screen, a brightness slider drag and
release, the Graphics button hover, and the delayed Graphics tooltip.
It restores brightness and checks that Done returns to the same Options
screen. The fixture checks the dirt background, content glyphs, control
sprites, and tooltip background and glyphs before checking the paired RGB
comparison. Shader packs, antialiasing and anisotropic filtering were off.

At `6266c1ed`, fixture run `run-4j40skr8` matched 85/85 populated frames,
including all 20 Video Settings frames, with zero differing RGB pixels
and zero Vulkan validation errors. Each Video Settings frame submitted
46 control sprite quads. Each delayed tooltip submitted one background
and 252 glyph quads.

| Configuration | Exact populated frames | Exact Video Settings frames |
| --- | ---: | ---: |
| Display lists | 21/21 | 5/5 |
| Display lists with render regions | 21/21 | 5/5 |
| VBOs | 22/22 | 5/5 |
| VBOs with render regions | 21/21 | 5/5 |

The initial production run (`run-ly8j2d9t`) matched 102/103 populated
frames. The VBO render-regions block gallery differed on one pixel at
(479, 254) in sample 18, with OpenGL RGB `19140D` and Vulkan RGB `2A2216`.
The maximum channel error was 17. Validation reported zero errors.
The production rebuild and rerun at `6266c1ed` matched 106/106 populated
frames with zero differing RGB pixels and zero Vulkan validation errors
across all four configurations (`run-8kqufax6`).

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-video-settings.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-video-settings.py renderer-port/local/parity/runs/run-4j40skr8
python renderer-port/tools/check.py
```
