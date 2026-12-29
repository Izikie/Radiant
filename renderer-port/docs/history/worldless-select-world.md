# Worldless Singleplayer world selection

Minecraft 26.3's `SelectWorldScreen` registers the title, search field,
world list and footer controls through `HeaderAndFooterLayout`. `Screen`
extracts the background and widgets into separate strata. The
`AbstractSelectionList` base extracts the list background, scissored rows,
separators and scrollbar. `WorldSelectionList` supplies the row content and
updates footer control states when selection changes.

Radiant extracts the outer dirt quad in the background stratum and the
legacy list, title and footer controls in the widget stratum. It reuses
the list geometry and state already used by OpenGL, including the darker
scrolling dirt tile and the three lines of save metadata. The 1.8.9 list
uses opaque header and footer masks to cover overflowing rows. Those
masks and the four-pixel fades supply the legacy clipping and edge
treatment in place of the 26.3 list scissor and separator sprites.

## Same-frame comparisons

The 743 × 481 fixture opens Singleplayer from the title screen with an
empty saves directory, then reopens it with twelve `level.dat` files.
It checks the title, save metadata, selection borders, backgrounds,
masks, fades, scrollbar and the labels and sprite states of all six
buttons. It samples enabled, disabled and hovered controls and the list
at the top, at a partial row offset and at the bottom. The fixture
selects rows through the list's selection callback and clicks Cancel to
verify the return to the title screen. Shader packs, antialiasing and
anisotropic filtering were off.

At `cb15462b`, the fixture matched 101/101 populated frames, including all
40 world selection frames, with zero differing RGB pixels and zero Vulkan
validation errors (`run-h8lx_848`).

| Configuration | Exact populated frames | Exact world selection frames |
| --- | ---: | ---: |
| Display lists | 25/25 | 10/10 |
| Display lists with render regions | 25/25 | 10/10 |
| VBOs | 24/24 | 10/10 |
| VBOs with render regions | 27/27 | 10/10 |

The production check before the fixture matched 107/107 populated frames
with zero differing RGB pixels and zero Vulkan validation errors
(`run-7k7uuc35`). After rebuilding the production classes, `check.py` at
`cb15462b` matched 105/105 populated frames across all four configurations
with zero differing RGB pixels and zero Vulkan validation errors
(`run-yph5v31d`).

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-select-world.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-select-world.py renderer-port/local/parity/runs/run-h8lx_848
python renderer-port/tools/check.py
```
