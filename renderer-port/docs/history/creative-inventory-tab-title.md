# Creative inventory tab title

Minecraft 26.3's `CreativeModeInventoryScreen.extractLabels` submits the
selected tab's display name when the tab shows a title. The container
extracts labels in panel-local coordinates before the slot contents.

Radiant uses the legacy `drawInForegroundOfTab()` flag and localizes the
selected tab's label. It draws the text without shadow at `(8, 6)` in
`0x404040` with blending disabled. Vulkan uses the existing GUI glyph
pipeline, translates the glyphs by the panel origin, and submits the label
layer after the background and before the slots. The comparison replays
the glyphs during the OpenGL foreground call.

## Same-frame comparisons

The 743×481 fixture cycles through Building Blocks, Survival Inventory and
Search Items with the pointer outside the panel and the inventory preview
facing forward. It requires visible glyphs and changed OpenGL pixels in the
title bounds on Building Blocks and Search Items, and zero title glyphs on
Survival Inventory. Shader packs, antialiasing and anisotropic filtering are
off.

At `263e0590`, `run-8ckt4dm8` matched all 314 populated frames with zero
differing RGB pixels and zero Vulkan validation errors. Titles were visible
in 114 samples and hidden in 57 samples with Survival Inventory selected.

| Configuration | Exact populated frames | Building Blocks | Search Items | Survival Inventory |
| --- | ---: | ---: | ---: | ---: |
| Display lists | 88/88 | 15 | 14 | 15 |
| Display lists with render regions | 76/76 | 15 | 14 | 14 |
| VBOs | 76/76 | 14 | 14 | 14 |
| VBOs with render regions | 74/74 | 14 | 14 | 14 |

The production check before the fixture matched 104/104 populated frames
(`run-4oauw96i`). The production rebuild after the fixture matched 108/108
populated frames (`run-oxogg_7u`). Both ran at `263e0590` across all four
configurations with zero differing RGB pixels and zero Vulkan validation
errors.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/creative-tab-title.init.gradle --seconds 8
python renderer-port/local/parity/fixtures/verify-creative-tab-title.py renderer-port/local/parity/runs/run-8ckt4dm8
python renderer-port/tools/check.py
```
