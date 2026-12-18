# HUD title and subtitle

Minecraft 26.3's `Hud.extractTitle` opens a GUI stratum at the integer
screen center and draws a shadowed title at scale 4 and a shadowed
subtitle at scale 2. Radiant submits both to one stratum in
`GUI before blur`. The lines start at local y = −10 and y = 5,
respectively, and use the legacy font, integer centering, and a
one-glyph-pixel shadow offset. Vulkan applies the same pose to the
glyphs and text decorations as OpenGL and draws them directly over
the existing HUD.

Both lines share the legacy opacity calculated from the title timer
and partial tick. The legacy draw skips alpha values through 8, and
the font applies its existing alpha test to the submitted pixels.
The title stratum draws over the sleep tint and overlay message. The
legacy sidebar can cover the title and subtitle in a short window, so
Radiant submits the sidebar after them inside the same GUI pass.

## Same-frame comparisons

The first production check at `53b5266e` matched 80/81 populated
frames (`run-tjt9fn7m`) with zero Vulkan validation errors. Display-list
sample 7 differed at one world pixel (1437, 728), with RGB
(32, 31, 20) in OpenGL and (53, 52, 34) in Vulkan. The title was inactive.
The production rebuild after the fixture passed at the same commit
with 103/103 exact populated frames across all four configurations
(`run-m9zpf5ag`), zero differing RGB pixels and zero Vulkan validation
errors.

The 641×183 fixed-yaw fixture matched 311/311 populated frames at
`53b5266e` (`run-ujjih8k5`) with zero differing RGB pixels and zero
Vulkan validation errors. It checked title and subtitle placement with
the same glyph on both lines. At full opacity the title covered four
times as many foreground and shadow pixels as the subtitle, matching
the 4× and 2× scales. It also sampled each line independently, both
fade directions, and opacity values suppressed at submission or by
the font alpha test. The layered phase used an underlined subtitle
and measured both the text drawing over the overlay message and the
sidebar covering the text while the sleep tint was active.

| Configuration | Exact populated frames | Title or subtitle visible | Layered phase |
| --- | ---: | ---: | ---: |
| Display lists | 70/70 | 38 | 6 |
| Display lists with render regions | 72/72 | 38 | 6 |
| VBOs | 100/100 | 55 | 9 |
| VBOs with render regions | 69/69 | 37 | 7 |

The runs used the default assets with shader packs, antialiasing and
anisotropic filtering off. Run the fixture from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/hud-title.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-hud-title.py renderer-port/local/parity/runs/run-ujjih8k5
```
