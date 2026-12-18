# In-game chat

Minecraft 26.3's `Hud.extractChat` opens a GUI stratum after the
title and delegates to `ChatComponent.extractRenderState` for the
background display mode. Radiant's `GuiIngame.extractChat` submits
legacy chat fills and glyphs to that stratum in `GUI before blur`.
The sidebar precedes chat in Radiant's draw order, so chat covers
both the title and the sidebar where they overlap.

The chat origin is 2 GUI units from the left and 28 units above
the bottom. The same pose scales the 9-unit rows, line backgrounds,
glyphs, shadows and text decorations. Radiant keeps its wrapped
line history, tick-based fade, opacity setting, alpha test and
half-alpha backgrounds. It emits each background immediately before
its line to preserve the OpenGL order. The focused history and
scrollbar use the same stratum, including the scrollbar's local
3-unit left offset. Chat-screen controls are part of later screen
composition.

The fractional-scale fixture exposed six differing glyph pixels per
layered frame in all four configurations at `01a97ef6`
(`run-k7o3re6l`). The GUI quad indices split glyphs along the
top-left to bottom-right diagonal. OpenGL's font strips share the
bottom-left to top-right edge. Rotating the Vulkan glyph vertex
order preserves that edge for interpolation while sharing the
existing quad index buffer and GUI pipelines.

## Same-frame comparisons

Production `check.py` at `1158a80b` matched 102/102 populated
frames before the fixture (`run-m0ho_x33`) and 105/105 after
rebuilding production classes (`run-cw41_56y`). Both runs covered all
four configurations with zero differing RGB pixels and zero Vulkan
validation errors.

The 641×183 fixed-yaw fixture matched 244/244 populated frames at
`1158a80b` with zero differing RGB pixels and zero Vulkan validation
errors. The first three configurations used `run-xtp2j84k`.
Its VBO render-regions launch ended after a window
resize with all eight populated frames exact. The completed
VBO render-regions run used `run-7hfo343_`.

The fixture measured 9-unit row bounds and separate text and
background fades. At 195 ticks the background was still visible
while the alpha test suppressed the glyph. At 198 ticks the
submission cutoff suppressed both. It checked expiry at 200 ticks,
hidden chat, wrapped and formatted lines at scale 0.65, overlap
with the title and sidebar, and scroll position at scale 0.7.
For the focused phase, the fixture activates the history layout
directly to exercise the scrollbar and messages older than 200 ticks.

| Configuration | Exact populated frames | Chat visible | Title and sidebar overlap | Focused scrollbar |
| --- | ---: | ---: | ---: | ---: |
| Display lists | 54/54 | 36 | 5 | 5 |
| Display lists with render regions | 57/57 | 37 | 5 | 5 |
| VBOs | 77/77 | 49 | 7 | 8 |
| VBOs with render regions | 56/56 | 36 | 5 | 5 |

The runs use default assets with shader packs, antialiasing and
anisotropic filtering off. Run the fixture from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/hud-chat.init.gradle --seconds 2
python renderer-port/tools/terrain_parity.py run --mode vbo-regions --init-script renderer-port/local/parity/fixtures/hud-chat.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-hud-chat.py renderer-port/local/parity/runs/run-xtp2j84k list list-regions vbo
python renderer-port/local/parity/fixtures/verify-hud-chat.py renderer-port/local/parity/runs/run-7hfo343_ vbo-regions
```
