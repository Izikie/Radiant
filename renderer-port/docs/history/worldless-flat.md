# Worldless Superflat customization

Minecraft 26.3's `CreateFlatWorldScreen` registers its header, layer list and
footer controls through `HeaderAndFooterLayout`. The reverse-ordered layer
list extracts selection state, slot sprites, item models and labels as GUI
content. Its item elements render through the GUI item atlas before the main
GUI pass.

Radiant feeds those strata with its 1.8.9 dirt background, list geometry,
layer order, stats-atlas slots, item models and footer buttons. The 26.3
list clips rows with a scissor. Radiant's 1.8.9 list draws dirt masks and
edge fades over the rows. Keeping those legacy quads in the list content
preserves their texture, scroll and partial-row pixels.

The first fixture found 7,065 differing RGB pixels per configuration
(`run-pfpux6e9`). The 1.8.9 list disables depth testing after drawing its
rows. On subsequent worldless frames the item models can therefore draw in
submission order with depth testing disabled. The Vulkan GUI item atlas
uses the captured depth enable state for these worldless models. Its
depth-disabled pipeline accumulates coverage in the atlas alpha for the
premultiplied GUI blit.

## Same-frame comparisons

The 743 × 481 fixture enters Superflat customization through Create New
World. It samples the default layers, selection, enabled and disabled
Remove Layer, the results of removal, an empty list, and a twelve-layer
preset at the top, with a partial row, and at the bottom. The preset
includes block icons, a chest, water and lava buckets, and air. The fixture
checks that Presets opens and returns, Cancel leaves the parent's options
unchanged, and Done applies the edited settings. Shader packs,
antialiasing and anisotropic filtering were off.

The fixture matched 105/105 populated frames at `799aed42`, including all
40 Superflat frames, with zero differing RGB pixels and zero Vulkan
validation errors (`run-yvnkvvvz`). The working copy contained unrelated
refactoring in `Minecraft.java` during the run.

| Configuration | Exact populated frames | Exact Superflat frames |
| --- | ---: | ---: |
| Display lists | 26/26 | 10/10 |
| Display lists with render regions | 27/27 | 10/10 |
| VBOs | 26/26 | 10/10 |
| VBOs with render regions | 26/26 | 10/10 |

Production `check.py` at `799aed42` matched 102/102 populated frames before
the fixture (`run-sotcivq1`) and 101/101 after the production rebuild
(`run-7lv_37x3`). Both runs covered all four configurations with zero
differing RGB pixels and zero Vulkan validation errors.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-flat.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-flat.py renderer-port/local/parity/runs/run-yvnkvvvz
python renderer-port/tools/check.py
```
