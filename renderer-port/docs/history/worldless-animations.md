# Worldless Animations settings

Minecraft 26.3 registers Particles in `VideoSettingsScreen`. `OptionsSubScreen`
registers the title, options rows, and Done footer. The rows extract their
widgets, and `CycleButton` submits its sprite and label. `Screen` extracts
the background and widgets in separate strata before deferred elements.

Radiant submits the legacy dirt background, title, 18 option controls,
All On, All Off, and Done through the shared screen extraction path.
The original control positions, sprites, and labels supply the 1.8.9 appearance.

## Same-frame comparisons

The 783 × 481 fixture opens Animations from the title screen through Options
and Video Settings. It samples the initial screen, a Particles cycle, All Off,
All On, and hovered Done. It checks rebuilt labels and verifies that Done returns
to the same Video Settings screen. Shader packs, antialiasing, and anisotropic
filtering are off. Each Animations frame submits 42 control sprite quads.

At `bb8d6fb9`, fixture `run-4fjbonsc` matched 78/78 populated frames,
including all 20 Animations frames, with zero differing RGB pixels and zero
Vulkan validation errors.

| Configuration | Exact populated frames | Exact Animations frames |
| --- | ---: | ---: |
| Display lists | 18/18 | 5/5 |
| Display lists with render regions | 20/20 | 5/5 |
| VBOs | 20/20 | 5/5 |
| VBOs with render regions | 20/20 | 5/5 |

Production `check.py` at `bb8d6fb9` matched 95/95 populated frames
before the fixture (`run-wfsrglv4`) and 100/100 after rebuilding production
classes (`run-dm7z74ys`). Both runs covered all four configurations with
zero differing RGB pixels and zero Vulkan validation errors.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-animations.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-animations.py renderer-port/local/parity/runs/run-4fjbonsc
python renderer-port/tools/check.py
```
