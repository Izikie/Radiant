# Worldless Details settings

Minecraft 26.3 groups cloud, ambient, and visual preferences in
`VideoSettingsScreen`. Its `OptionsSubScreen` registers the title,
options list, and Done footer, and each list row extracts its widgets.
`Screen` extracts the background, widgets, and deferred tooltips in
order.

Radiant submits the legacy Details submenu's tiled dirt background,
title, option buttons, cloud-height slider, and Done button through the
shared GUI extraction path. The Sky tooltip uses Radiant's placement,
delay, and translucent background in the deferred tooltip stratum.

## Same-frame comparisons

The 783 × 481 fixture opens Details from the title menu through Options
and Video Settings. It samples the initial screen, a cloud-height slider
drag and release, the Sky toggle, the delayed Sky tooltip, and the
hovered Done button. It restores the settings and checks that Done
returns to the same Video Settings screen. Each Details frame submits
40 control sprite quads. The delayed tooltip submits one background
quad and 184 glyph quads. Shader packs, antialiasing, and anisotropic
filtering are off.

At `9a993f93`, fixture `run-f7r9hv3n` matched 87/87 populated frames,
including all 24 Details frames, with zero differing RGB pixels and zero
Vulkan validation errors.

| Configuration | Exact populated frames | Exact Details frames |
| --- | ---: | ---: |
| Display lists | 22/22 | 6/6 |
| Display lists with render regions | 22/22 | 6/6 |
| VBOs | 21/21 | 6/6 |
| VBOs with render regions | 22/22 | 6/6 |

Production `check.py` at `9a993f93` matched 102/102 populated frames
before the fixture (`run-j5hywk1v`) and 105/105 after the production
rebuild (`run-e711cxts`). Both runs covered all four configurations with
zero differing RGB pixels and zero Vulkan validation errors.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-details.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-details.py renderer-port/local/parity/runs/run-f7r9hv3n
python renderer-port/tools/check.py
```
