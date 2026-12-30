# Worldless Rename World

Minecraft 26.3's `EditWorldScreen` registers the name label, focused
`EditBox`, and Save and Cancel buttons as renderable widgets. `Screen`
extracts the background in its own stratum before extracting the widgets.
Radiant uses the same background and content split. `GuiRenameWorld` supplies
the legacy dirt quad, title and label, text field, and stacked buttons.
The content keeps Radiant's draw order, including the title before the widgets
and the legacy selection operation after the caret. Save and Cancel return to
Singleplayer through the existing button handlers.

## Same-frame comparisons

The 743 × 481 fixture opens Singleplayer from the title screen, selects a
disposable save, and clicks Rename. It samples the prefilled and edited names,
an empty field with Save disabled, a selected text range, and hover on each
button. It checks that Cancel preserves the original name and Save updates
both the list entry and `level.dat`. Shader packs, antialiasing, and anisotropic
filtering are off.

At `ada30395`, fixture `run-rxxxe_43` matched 103/103 populated frames,
including all 40 Rename World frames, with zero differing RGB pixels and
zero Vulkan validation errors.

| Configuration | Exact populated frames | Exact Rename World frames |
| --- | ---: | ---: |
| Display lists | 26/26 | 10/10 |
| Display lists with render regions | 26/26 | 10/10 |
| VBOs | 25/25 | 10/10 |
| VBOs with render regions | 26/26 | 10/10 |

The initial production check at `ada30395` matched 100/100 populated
frames with zero differing RGB pixels and zero Vulkan validation errors
(`run-jdcwtbki`). The post-fixture production rebuild matched 103/103
populated frames with zero differing RGB pixels and zero Vulkan validation
errors (`run-b_kjo4xu`).

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-rename-world.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-rename-world.py renderer-port/local/parity/runs/run-rxxxe_43
python renderer-port/tools/check.py
```
