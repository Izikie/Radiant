# Worldless incompatible resource-pack confirmation

Minecraft 26.3's `TransferableSelectionList` opens `ConfirmScreen` with a
compatibility-specific message and Yes and No buttons. `Screen` extracts
the background before the registered title, wrapped message, and buttons.
Radiant uses the same extraction order and presents the legacy dirt quad,
fixed dialog positions, font, and button sprites through the existing
`GuiYesNo` rendering. The resource-pack entry retains its existing selection
callback and opens the same Resource Packs screen when either button is clicked.

## Same-frame comparisons

The 903 × 481 fixture opens Resource Packs through Options on the title
screen. It opens the warning for a newer pack and clicks No, then opens
the warning for an older pack and clicks Yes. It samples each warning
with neither button hovered, Yes hovered, and No hovered, twice per
warning. It checks the dirt background, title and message glyphs, both
button labels, and the button sprites. No leaves the selection intact.
Yes moves the older pack to Selected. Shader packs, antialiasing, and
anisotropic filtering are off.

At `4b5d60f5`, fixture `run-9s7cjrom` matched 114/114 populated frames,
including all 48 dialog frames, with zero differing RGB pixels and zero
Vulkan validation errors.

| Configuration | Exact populated frames | Exact dialog frames |
| --- | ---: | ---: |
| Display lists | 28/28 | 12/12 |
| Display lists with render regions | 29/29 | 12/12 |
| VBOs | 28/28 | 12/12 |
| VBOs with render regions | 29/29 | 12/12 |

Production `check.py` at `4b5d60f5` matched 102/102 populated frames before
the fixture (`run-ny4jqhck`) and 101/101 after rebuilding production classes
(`run-w99p1gsv`). Both runs had zero differing RGB pixels and zero Vulkan
validation errors.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-incompatible-pack.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-incompatible-pack.py renderer-port/local/parity/runs/run-9s7cjrom
python renderer-port/tools/check.py
```
