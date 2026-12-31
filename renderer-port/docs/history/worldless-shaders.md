# Worldless Shaders settings

Minecraft 26.3's `OptionsSubScreen` registers its header, options list and
footer as widgets. `Screen` extracts the background and widgets in successive
strata before deferred tooltips. `AbstractSelectionList` extracts the list
background, rows and selection, separators and scrollbar. The list clips its
rows between the background and separator extraction.

Radiant's Shaders screen uses the shared screen background, list and widget
extraction with the 1.8.9 labels, positions and enabled states. Its pack
list retains the 1.8.9 textured top and bottom masks and edge fades in the
list's draw order to match the OpenGL pixels around the scrolling rows. The
GPU information line uses the legacy text and positioning. The deferred
tooltip retains the legacy border, fill and text.

## Same-frame comparisons

The 783 × 481 fixture opens Shaders from the title screen through Options
and Video Settings. It samples the initial screen with Off selected, the
list scrolled 17 GUI pixels with the antialiasing control hovered, the
delayed tooltip, and the list returned to the top with Done hovered.
It adds 24 empty pack directories to exercise the scrollbar, checks the
disabled option states with shaders off, and verifies that Done returns
to the same Video Settings screen. Shader packs, antialiasing and
anisotropic filtering are off.

The four sampled states each submit 22 button sprite quads and three
textured list quads. The tooltip submits five solid quads for its border
and body, followed by its glyphs.

At `54c8f8de`, fixture `run-ww6nacwx` matched 75/75 populated frames,
including all 16 Shaders frames, with zero differing RGB pixels and zero
Vulkan validation errors.

| Configuration | Exact populated frames | Exact Shaders frames |
| --- | ---: | ---: |
| Display lists | 17/17 | 4/4 |
| Display lists with render regions | 19/19 | 4/4 |
| VBOs | 19/19 | 4/4 |
| VBOs with render regions | 20/20 | 4/4 |

Production `check.py` at `54c8f8de` matched 96/96 populated frames before
the fixture (`run-339rajzn`) and 100/100 after rebuilding production
classes (`run-scahsq8c`). Both runs covered all four configurations with
zero differing RGB pixels and zero Vulkan validation errors.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-shaders.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-shaders.py renderer-port/local/parity/runs/run-ww6nacwx
python renderer-port/tools/check.py
```
