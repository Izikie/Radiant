# Worldless Customized world presets

Minecraft 26.3's `PresetFlatWorldScreen` extracts preset rows through an
`ObjectSelectionList`. Each row submits its graphical entry and label, and the
screen also extracts the share field and footer widgets.

Radiant submits each 32 × 32 preset thumbnail as a GUI texture blit, with its
legacy bevel and label. The screen uses the shared list, label, text-field,
and button extraction. The list keeps Radiant's opaque dirt covers and edge
fades to match partial rows at the viewport edges. The share field reuses the
GUI text selection pipeline.

## Same-frame comparisons

The 783 × 481 fixture opens Presets through Create New World and Customized
world settings. It samples the initial and selected rows, partial scrolling,
the bottom of the list, focused and selected share text, edited JSON, and both
hovered footer buttons. It verifies that Cancel preserves the parent's settings
and that Use Preset applies the edited sea level. Shader packs, antialiasing,
and anisotropic filtering are off.

At `40d27a99`, fixture `run-b4xm24oe` matched 94/94 populated frames, including
all 32 Customized presets frames, with zero differing RGB pixels and zero
Vulkan validation errors.

| Configuration | Exact populated frames | Exact presets frames |
| --- | ---: | ---: |
| Display lists | 24/24 | 8/8 |
| Display lists with render regions | 23/23 | 8/8 |
| VBOs | 23/23 | 8/8 |
| VBOs with render regions | 24/24 | 8/8 |

Production `check.py` at `40d27a99` matched 103/103 populated frames before
the fixture (`run-zzmzrw50`) and 103/103 after the production rebuild
(`run-93drfqid`). Both runs covered all four configurations with zero
differing RGB pixels and zero Vulkan validation errors.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-customized-presets.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-customized-presets.py renderer-port/local/parity/runs/run-b4xm24oe
python renderer-port/tools/check.py
```
