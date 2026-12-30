# Worldless Delete World confirmation

Minecraft 26.3's `WorldSelectionList` opens a `ConfirmScreen` with the
selected world's name in the warning and Delete and Cancel buttons. `Screen`
extracts the background before the registered title, wrapped message, and
buttons. Radiant follows that order using `GuiYesNo` to supply the legacy dirt
quad, fixed positions, font, and button sprites. Both buttons use the existing
Singleplayer callback and return to the world list.

## Same-frame comparisons

The 743 × 481 fixture opens Singleplayer from the title screen, selects a
disposable save in the isolated benchmark directory, and clicks Delete. It
checks the dirt quad, title glyphs, two warning rows, both button labels, and
the normal and hovered button sprites. It captures six frames on each of two
visits, cycling through no hover, Delete hover, and Cancel hover. Cancel
preserves `level.dat`. Delete removes the save directory and its list entry.
Shader packs, antialiasing, and anisotropic filtering are off.

At `5bab03d7`, fixture `run-ae24w6to` matched 113/113 populated frames,
including all 48 dialog frames, with zero differing RGB pixels and zero
Vulkan validation errors.

| Configuration | Exact populated frames | Exact dialog frames |
| --- | ---: | ---: |
| Display lists | 28/28 | 12/12 |
| Display lists with render regions | 28/28 | 12/12 |
| VBOs | 29/29 | 12/12 |
| VBOs with render regions | 28/28 | 12/12 |

The initial production check at `5bab03d7` (`run-qwvvzuxc`) matched 104/105
populated frames with zero Vulkan validation errors. Block gallery sample 21
in VBO render regions differed by one green level on 277 pixels inside
the rectangle from (608, 451) to (619, 478). The sample was taken in-world.
After the fixture, the production rebuild at the same commit matched 103/103
populated frames across all four configurations with zero differing RGB pixels
and zero Vulkan validation errors (`run-7p_v26_b`).

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-delete-world.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-delete-world.py renderer-port/local/parity/runs/run-ae24w6to
python renderer-port/tools/check.py
```
