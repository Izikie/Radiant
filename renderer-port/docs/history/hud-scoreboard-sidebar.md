# HUD scoreboard sidebar

Minecraft 26.3 selects the team-color objective or falls back to the
sidebar objective in `Hud.extractScoreboardSidebar`. It starts a new
GUI stratum after the sleep and demo overlays. Radiant extracts the
same selected objective that OpenGL draws into a dedicated sidebar
stratum in `GUI before blur`.

Both backends use the legacy row filtering, score order and right-edge
layout. When more than 15 names survive filtering, Radiant computes the
skip count from the unfiltered list. Hidden entries can therefore reduce
the displayed row count. An objective with no displayable rows draws
neither a header nor a background.

Radiant submits each row's fill with its text and keeps the separate
header and one-pixel separator fills. This preserves the legacy draw
order for formatted glyphs at row boundaries. The body and separator
use ARGB `0x50000000`, and the header uses `0x60000000`. The shared
font capture preserves the team prefix, suffix and text decorations,
the centered heading, and right-aligned red score values. Underlines and
strikethroughs use the same blend enable state as the glyphs.

## Same-frame comparisons

Production `check.py` at `9d097df1` matched 108/108 populated frames
across all four configurations (`run-r7lnwspe`). The production rebuild
after the fixture matched 102/102 (`run-ufhfp687`). All comparisons
reported zero differing RGB pixels and zero Vulkan validation errors.

The scoreboard fixture matched 513/513 populated frames, including 364
with a visible sidebar (`run-_piptpl3`). In every configuration it
verified the team-colored objective, fallback with a missing team slot
or no applicable team color, and the absence of a sidebar for a missing
objective or an objective with only hidden entries. It checked tied and
negative scores, colored and underlined team text, 15 visible rows with
no hidden entries, and 13 rows when two hidden entries counted toward
the legacy skip. The fixture measured the changed pixels and the red and
aqua glyph colors in the OpenGL reference before comparing the frame.

| Configuration | Exact populated frames | Sidebar visible |
| --- | ---: | ---: |
| Display lists | 129/129 | 92 |
| Display lists with render regions | 127/127 | 90 |
| VBOs | 123/123 | 87 |
| VBOs with render regions | 134/134 | 95 |

The runs used the default assets with shader packs, antialiasing and
anisotropic filtering off. Run the fixture from the repository root.

```sh
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/scoreboard-sidebar.init.gradle --seconds 4
python renderer-port/local/parity/fixtures/verify-scoreboard-sidebar.py renderer-port/local/parity/runs/run-_piptpl3
```
