# Worldless Skin Customization

Minecraft 26.3's `SkinCustomizationScreen` adds the model-part cycle buttons in
enum order and appends the main-hand option to the options list.
`OptionsSubScreen` registers the title, list, and Done footer in that order.
`Screen` extracts the background before the registered widgets.

Radiant feeds its tiled dirt menu background into the background stratum and
uses the existing Skin Customization content extraction for the title, seven
model-part toggles, OptiFine Cape button, and Done footer. The legacy layout
and widget atlas match the 1.8.9 OpenGL screen. The in-game adaptation is
recorded in [In-game Skin Customization](skin-customization.md).

## Same-frame comparisons

The 743 × 481 fixture clicks Options on the title screen and opens Skin
Customization. It samples the initial screen, hover over each of the nine
buttons, and both values of the Cape model-part toggle. It checks that Done
returns to the same Options screen. Each sample verifies the dirt background,
title glyphs, 18 widget atlas halves, all nine labels, and the hovered atlas
halves before verifying the paired RGB comparison.

Fixture `run-520yx8gg` at `7bb0fc92` matched 113/113 populated frames,
including all 48 Skin Customization frames, with zero differing RGB pixels
and zero Vulkan validation errors. Shader packs, antialiasing, and anisotropic
filtering were off.

| Configuration | Exact populated frames | Exact Skin Customization frames |
| --- | ---: | ---: |
| Display lists | 28/28 | 12/12 |
| Display lists with render regions | 29/29 | 12/12 |
| VBOs | 28/28 | 12/12 |
| VBOs with render regions | 28/28 | 12/12 |

The initial production check at `7bb0fc92` matched 102/102 populated frames
with zero differing RGB pixels and zero Vulkan validation errors
(`run-u7b9eoki`).

The production rebuild after the fixture matched 104/104 populated frames
with zero differing RGB pixels and zero Vulkan validation errors
(`run-ficouh8r`).

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-skin-customization.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-skin-customization.py renderer-port/local/parity/runs/run-520yx8gg
python renderer-port/tools/check.py
```
