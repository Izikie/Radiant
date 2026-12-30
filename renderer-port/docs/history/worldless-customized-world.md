# Worldless Customized world settings

Minecraft 26.3's `AbstractSelectionList` extracts the list background,
clipped rows, separators, and scrollbar. `OptionsList` positions each row's
widgets before extracting them, and `AbstractSliderButton` extracts the track,
handle, and label in that order.

Radiant extracts the dirt backdrop separately from the screen content. The
content uses the shared list and widget extraction for all four pages, including
toggles, sliders, labels, numeric text fields, and scrollbars. Radiant's legacy
list draws opaque dirt over the rows beyond the viewport edges. The comparison
retains those covers and edge fades as list geometry. The slider track and
handle use the legacy atlas slices, and the in-screen reset confirmation uses
its original dim fill, border, tiled dirt panel, and buttons in draw order.

## Same-frame comparisons

The 783 × 481 fixture opens Customized through Create New World. It adjusts
the sea-level slider, scrolls partially visible rows, visits all four pages,
selects text in a numeric field, cancels and confirms Reset to Defaults, and
checks that Done submits the settings to Create New World. Shader packs,
antialiasing, and anisotropic filtering are off.

The initial fixture (`run-x15v4v1x`, display lists at `ef391686`)
found that the slider handles were absent in Vulkan. The display-list
sample 1 differed on 2,228 RGB pixels with a maximum channel error of 130.
The slider now submits both handle halves through the shared widget sprite
path, between the track and the label.

At `d828e32d`, fixture `run-a8r9yyx7` matched 115/115 populated frames,
including all 52 Customized settings frames, with zero differing RGB pixels
and zero Vulkan validation errors.

| Configuration | Exact populated frames | Exact Customized settings frames |
| --- | ---: | ---: |
| Display lists | 29/29 | 13/13 |
| Display lists with render regions | 29/29 | 13/13 |
| VBOs | 29/29 | 13/13 |
| VBOs with render regions | 28/28 | 13/13 |

The initial production check at `ef391686` matched 105/105 populated
frames (`run-jq2glqo0`). The post-fixture production rebuild at `d828e32d`
matched 104/104 populated frames (`run-j6u1sdoq`). Both production checks had
zero differing RGB pixels and zero Vulkan validation errors.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-customized-world.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-customized-world.py renderer-port/local/parity/runs/run-a8r9yyx7
python renderer-port/tools/check.py
```
