# Worldless Language

Minecraft 26.3's `LanguageSelectScreen` registers a header, an
`ObjectSelectionList`, and a footer. `Screen` extracts its background before
the renderables. The list extracts its background, clipped rows, separators,
and scrollbar in that order.

Radiant supplies the 1.8.9 tiled dirt background to the background stratum.
The existing Language content extraction supplies the scrollable list,
title, warning, and footer buttons. In the list, a dark tiled background
scrolls with the rows, and the tiled bands and edge fades mask the row
boundaries. Row glyphs use the existing bidirectional shaping and Unicode
font selection. The list adaptation is documented in
[In-game Language](language.md).

## Same-frame comparisons

The 743 × 481 fixture opens Language through Options on the title screen. It
samples the initial list, scrolls to the selected English row, selects
Hebrew, switches back to English and clicks Force Unicode Font, then hovers
Done. It checks the dirt background, list tiles, row glyphs, selection,
scrollbar, title, warning, and footer. It restores the font setting and
checks that Done returns to the original Options screen. Shader packs,
antialiasing, and anisotropic filtering were off.

Fixture `run-htja251x` at `b9910e5a` matched 81/81 populated frames,
including all 20 Language frames, with zero differing RGB pixels and zero
Vulkan validation errors.

| Configuration | Exact populated frames | Exact Language frames |
| --- | ---: | ---: |
| Display lists | 21/21 | 5/5 |
| Display lists with render regions | 20/20 | 5/5 |
| VBOs | 20/20 | 5/5 |
| VBOs with render regions | 20/20 | 5/5 |

The initial production check at `b9910e5a` matched 101/101 populated frames
with zero differing RGB pixels and zero Vulkan validation errors
(`run-kupkk8x4`).

The production rebuild after the fixture matched 97/97 populated frames
with zero differing RGB pixels and zero Vulkan validation errors
(`run-q27s7x_q`).

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-language.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-language.py renderer-port/local/parity/runs/run-htja251x
python renderer-port/tools/check.py
```
