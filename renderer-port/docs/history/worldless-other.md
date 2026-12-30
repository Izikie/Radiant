# Worldless Other settings

Minecraft 26.3 puts the fullscreen toggle and fullscreen mode in
`VideoSettingsScreen`. `OptionsSubScreen` registers the title, option list,
and Done footer. `OptionsList` extracts its row widgets, and `Screen`
extracts the background and widgets in successive strata before deferred
tooltips. `ConfirmScreen` registers its prompt and buttons as widgets in
the same screen pipeline.

Radiant's Other submenu uses those extraction boundaries with the 1.8.9
dirt background, title, option controls, Reset Video Settings and Done buttons,
and delayed tooltips. The Reset confirmation uses the shared confirmation
content with the legacy prompt, positions and Yes and No buttons.

## Same-frame comparisons

The 783 × 481 fixture opens Other from the title screen through Options and
Video Settings. It samples the initial screen, toggled Show FPS, the delayed
Show FPS tooltip, the Reset confirmation with No hovered, and the submenu
with Done hovered. It checks the option value and label, checks that No
preserves the value, restores the original value, and verifies that Done
returns to the same Video Settings screen. Shader packs, antialiasing, and
anisotropic filtering are off.

At `ca17b02d`, fixture `run-j4uboqb3` matched 82/82 populated frames with zero
differing RGB pixels and zero Vulkan validation errors. Each submenu frame
submitted 24 widget sprite quads, including the fullscreen mode slider handle.
Each confirmation frame submitted four widget sprite quads.

| Configuration | Exact populated frames | Exact Other frames | Exact Reset frames |
| --- | ---: | ---: | ---: |
| Display lists | 21/21 | 4/4 | 1/1 |
| Display lists with render regions | 20/20 | 4/4 | 1/1 |
| VBOs | 21/21 | 4/4 | 1/1 |
| VBOs with render regions | 20/20 | 4/4 | 1/1 |

Production `check.py` at `ca17b02d` matched 72/72 populated frames before the
fixture (`run-fei_d4zf`) and 103/103 after rebuilding production classes
(`run-fzq69a9j`). Both runs covered all four configurations with zero
differing RGB pixels and zero Vulkan validation errors.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-other.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-other.py renderer-port/local/parity/runs/run-j4uboqb3
python renderer-port/tools/check.py
```
