# Worldless Quality settings

Minecraft 26.3's `VideoSettingsScreen` registers mipmap levels, texture
filtering, and anisotropy among its quality options. `OptionsSubScreen`
registers the title, options list, and Done footer. The list rows extract
their widgets, and sliders submit the track, handle, and label. `Screen`
extracts the background, widgets, and deferred tooltips in order.

Radiant feeds the legacy Quality submenu's dirt background, title,
option buttons, four sliders, and Done button into the shared GUI
extraction path. The legacy widget sprites and tooltip placement keep
the 1.8.9 appearance within those strata.

## Same-frame comparisons

The 783 × 481 fixture opens Quality from the title screen through
Options and Video Settings. It samples the initial screen, a Mipmap
Levels slider click and release, the Clear Water toggle, the delayed
Clear Water tooltip, and hovered Done. It restores both settings and
checks that Done returns to the same Video Settings screen. Shader
packs, antialiasing, and anisotropic filtering are off.

Each Quality frame submits 44 control sprite quads. The delayed Clear
Water tooltip submits one background quad and 102 glyph quads.

At `670c7a05`, fixture `run-rhn1ia_c` matched 85/85 populated frames,
including all 24 Quality frames, with zero differing RGB pixels and
zero Vulkan validation errors.

| Configuration | Exact populated frames | Exact Quality frames |
| --- | ---: | ---: |
| Display lists | 22/22 | 6/6 |
| Display lists with render regions | 21/21 | 6/6 |
| VBOs | 21/21 | 6/6 |
| VBOs with render regions | 21/21 | 6/6 |

Production `check.py` at `670c7a05` matched 93/93 populated frames
before the fixture (`run-pwjmuo1e`) and 96/96 after the production
rebuild (`run-e5g3iq_o`). Both runs covered all four configurations with
zero differing RGB pixels and zero Vulkan validation errors.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-quality.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-quality.py renderer-port/local/parity/runs/run-rhn1ia_c
python renderer-port/tools/check.py
```
