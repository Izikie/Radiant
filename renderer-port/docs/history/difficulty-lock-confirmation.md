# Difficulty-lock confirmation dialog

Minecraft 26.3's `ConfirmScreen` registers a `StringWidget`, a centered
`MultiLineTextWidget`, and the Yes and No buttons in that order. `Screen`
extracts these renderables into the content stratum after the background.

Radiant's difficulty-lock confirmation submits the existing `GuiYesNo`
title, wrapped question, and buttons in the same order. The 1.8.9 title
and message positions, font, and button atlas halves supply the layout and
appearance. The in-world gradient uses the existing background pass.

## Same-frame comparisons

Production `check.py` at `725439c4` matched 98/98 populated frames before
the fixture (`run-pvptr_o5`) and 117/117 after rebuilding production classes
(`run-iugbd1lh`). Both runs covered all four configurations with zero
differing RGB pixels and zero Vulkan validation errors.

The 743×481 fixed-yaw fixture opens the dialog by clicking the difficulty
lock in the real Options screen. It samples the pointer outside both buttons,
over Yes, and over No in every configuration. For each dialog sample, the
verifier checks the three-line question, the title glyphs, both button labels,
and the four button atlas halves. It confirms that the affected pixels appear
over the in-world gradient and match the main OpenGL framebuffer. The fixture
uses default assets with shader packs, antialiasing, and anisotropic filtering
off.

Fixture run `run-s6jfxsh1` matched 161/161 populated frames at `725439c4`,
including 39 with the dialog visible, with zero differing RGB pixels and zero
Vulkan validation errors.

| Configuration | Exact populated frames | Confirmation visible |
| --- | ---: | ---: |
| Display lists | 41/41 | 10 |
| Display lists with render regions | 36/36 | 9 |
| VBOs | 49/49 | 10 |
| VBOs with render regions | 35/35 | 10 |

Run the fixture from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/difficulty-lock.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-difficulty-lock.py renderer-port/local/parity/runs/run-s6jfxsh1
python renderer-port/tools/check.py
```
