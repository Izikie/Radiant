# Worldless Superflat Presets

Minecraft 26.3's `PresetFlatWorldScreen` extracts the preset entries
through an `ObjectSelectionList`. Each entry submits a slot sprite, a GUI
item and a label. The screen also extracts its edit box and footer
buttons. The GUI renderer prepares the item atlas before drawing the
screen's GUI elements.

Radiant uses those same GUI paths for the 1.8.9 preset icons, stats-atlas
slots, labels, share text field and footer buttons. The 26.3 list clips
rows with a scissor. Radiant submits the legacy dirt masks and edge fades
in list order to preserve partial-row and scrollbar pixels. The share
field uses the existing GUI caret and text-selection pipelines.

## Same-frame comparisons

The 743 × 481 fixture opens Presets through Create New World and
Superflat customization. It samples the default list, a selected preset,
a partial row, the bottom of the list, the focused field, a text
selection, edited preset text, and both hovered footer buttons. It
checks that Cancel preserves the parent's settings and Use Preset
applies the edited settings. Shader packs, antialiasing and anisotropic
filtering were off.

The fixture at `62a3f303` matched 97/97 populated frames, including all
32 Presets frames, with zero differing RGB pixels and zero Vulkan
validation errors (`run-4rewhx3c`).

| Configuration | Exact populated frames | Exact Presets frames |
| --- | ---: | ---: |
| Display lists | 24/24 | 8/8 |
| Display lists with render regions | 24/24 | 8/8 |
| VBOs | 25/25 | 8/8 |
| VBOs with render regions | 24/24 | 8/8 |

Production `check.py` at `62a3f303` matched 103/103 populated frames
before the fixture (`run-_y_b8peb`) and 106/106 after the production
rebuild (`run-cizsq8m8`). Both runs covered all four configurations
with zero differing RGB pixels and zero Vulkan validation errors.
The working copy contained unrelated refactoring in `Minecraft.java`
during verification.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-presets.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-presets.py renderer-port/local/parity/runs/run-4rewhx3c
python renderer-port/tools/check.py
```
