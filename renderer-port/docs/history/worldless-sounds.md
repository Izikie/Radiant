# Worldless Music & Sounds

Minecraft 26.3's `SoundOptionsScreen` uses `OptionsSubScreen` to register
a title header, an options list, and a Done footer. It puts the master
volume on a full-width row and pairs the remaining sound categories.
`Screen` extracts the background before the registered widgets. Radiant
uses those GUI strata for the opaque tiled dirt background and the
existing 1.8.9 title, master and category sliders, and Done button. The
shared widget renderer submits both halves of each slider handle with
the existing atlas coordinates.

## Same-frame comparisons

The 743 × 481 fixture clicks Options from the title menu, then Music &
Sounds. It samples the initial screen, drags Master to 50% and then Off,
releases the slider, drags Music to 50%, and releases it while hovering
over Done. It restores the original volumes and checks that Done returns
to the same Options screen. Every sampled Music & Sounds frame checks for
the dirt background, glyphs, and 38 control sprite quads before checking
the paired RGB comparison. Shader packs, antialiasing and anisotropic
filtering were off.

The fixture at `6ad24734` matched 87/87 populated frames, including all
24 Music & Sounds frames, with zero differing RGB pixels and zero Vulkan
validation errors (`run-r0j44xaj`).

| Configuration | Exact populated frames | Exact Music & Sounds frames |
| --- | ---: | ---: |
| Display lists | 22/22 | 6/6 |
| Display lists with render regions | 22/22 | 6/6 |
| VBOs | 22/22 | 6/6 |
| VBOs with render regions | 21/21 | 6/6 |

The initial production check at `6ad24734` matched 101/101 populated frames
with zero differing RGB pixels and zero Vulkan validation errors
(`run-7bs9irun`). After removing the fixture overrides from the build,
the production rebuild and check matched 103/103 populated frames
with zero differing RGB pixels and zero Vulkan validation errors
(`run-eo8zi1fq`).

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-sounds.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-sounds.py renderer-port/local/parity/runs/run-r0j44xaj
python renderer-port/tools/check.py
```
