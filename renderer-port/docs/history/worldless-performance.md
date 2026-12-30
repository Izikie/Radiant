# Worldless Performance settings

Minecraft 26.3 registers Prioritize Chunk Updates in `VideoSettingsScreen`.
`OptionsSubScreen` registers the title, option rows, and Done footer.
`OptionsList` extracts each row's widgets, and `CycleButton` submits its sprite
and label. `Screen` extracts the background and widgets in separate strata.
`GuiGraphicsExtractor` submits deferred tooltips in a later stratum.

Radiant's Performance submenu supplies the legacy dirt background, title,
nine option controls, and Done through the shared screen extraction path.
The tooltip uses the foreground extraction path with the original hover delay,
panel and text. The existing 1.8.9 control positions, sprites, and labels
provide the screen's appearance.

## Same-frame comparisons

The 783 × 481 fixture opens Performance from the title screen through Options
and Video Settings. It captures the initial screen, a Chunk Updates cycle,
the delayed Chunk Updates tooltip, and hovered Done. It checks that the cycle
updates the value and label, restores the original value, and verifies that
Done returns to the same Video Settings screen. Shader packs, antialiasing,
and anisotropic filtering are off. Each Performance frame submits 20 control
sprite quads.

At `43b4ce1e`, fixture `run-x_8xqjx2` matched 75/75 populated frames,
including all 16 Performance frames, with zero differing RGB pixels and zero
Vulkan validation errors.

| Configuration | Exact populated frames | Exact Performance frames |
| --- | ---: | ---: |
| Display lists | 19/19 | 4/4 |
| Display lists with render regions | 19/19 | 4/4 |
| VBOs | 19/19 | 4/4 |
| VBOs with render regions | 18/18 | 4/4 |

Production `check.py` at `43b4ce1e` matched 99/99 populated frames before
the fixture (`run-sznb3q5y`) and 97/97 after rebuilding production classes
(`run-yk4guwd2`). Both runs covered all four configurations with zero
differing RGB pixels and zero Vulkan validation errors.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-performance.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-performance.py renderer-port/local/parity/runs/run-x_8xqjx2
python renderer-port/tools/check.py
```
