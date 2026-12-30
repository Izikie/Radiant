# Worldless Options

Minecraft 26.3's `OptionsScreen` registers its title, FOV slider, settings
buttons and Done button as renderable widgets. `Screen` extracts the
background before the widgets. Radiant supplies its opaque 1.8.9 dirt
texture, tiling and tint to the background and uses the existing Options
title and widget submissions for the content. The opaque background
reproduces the legacy menu without a panorama contribution.

## Same-frame comparisons

The 743 × 481 fixture clicks Options on the title menu and samples the
default state, Done hover, FOV drag and FOV release. It checks that Done
returns to the same title screen. Each Options frame submitted the dirt
background, title and label glyphs, and 20 control sprite quads. Shader
packs, antialiasing and anisotropic filtering were off.

At `c838de95`, the fixture matched 81/81 populated frames, including all
16 Options frames, with zero differing RGB pixels and zero Vulkan
validation errors (`run-dy68f9s6`).

| Configuration | Exact populated frames | Exact Options frames |
| --- | ---: | ---: |
| Display lists | 19/19 | 4/4 |
| Display lists with render regions | 21/21 | 4/4 |
| VBOs | 21/21 | 4/4 |
| VBOs with render regions | 20/20 | 4/4 |

Production `check.py` at `c838de95` matched 103/103 populated frames
before the fixture (`run-v5mhw7z7`) and 104/104 after rebuilding production
classes (`run-y2tbap67`). Both runs covered all four configurations with
zero differing RGB pixels and zero Vulkan validation errors. The working
copy contained unrelated refactoring in `Minecraft.java` during verification.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-options.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-options.py renderer-port/local/parity/runs/run-dy68f9s6
python renderer-port/tools/check.py
```
