# Worldless Chat Settings

Minecraft 26.3's `ChatOptionsScreen` adds pairs of controls to the list in
`OptionsSubScreen`. The base screen registers the title, list, and Done footer.
`Screen` extracts the background before those renderables.

Radiant supplies the 1.8.9 tiled dirt background to the background stratum.
The existing Chat Settings extraction supplies the title, two columns of
options, and Done footer to the content stratum. It preserves the legacy
widget atlas, slider handles, and labels documented in
[In-game Chat Settings](chat-settings.md).

## Same-frame comparisons

The 743 × 481 fixture clicks Options on the title screen, then opens Chat
Settings with no world loaded. It samples the initial screen, toggles Chat
Colors, drags Chat Opacity to its midpoint, and hovers Done. Each sample
checks the dirt background, title glyphs, five toggles, five slider tracks
and handles, and the Done button before checking the paired RGB comparison.
The fixture also checks that clicking Done returns to the original Options
screen. Shader packs, antialiasing, and anisotropic filtering were off.

Fixture `run-cje4q6an` at `f1d97de7` matched 78/78 populated frames,
including all 16 Chat Settings frames, with zero differing RGB pixels and
zero Vulkan validation errors.

| Configuration | Exact populated frames | Exact Chat Settings frames |
| --- | ---: | ---: |
| Display lists | 19/19 | 4/4 |
| Display lists with render regions | 19/19 | 4/4 |
| VBOs | 20/20 | 4/4 |
| VBOs with render regions | 20/20 | 4/4 |

The initial production check at `f1d97de7` matched 104/104 populated frames
with zero differing RGB pixels and zero Vulkan validation errors
(`run-9z8bwxl8`).

The production rebuild after the fixture matched 100/100 populated frames
with zero differing RGB pixels and zero Vulkan validation errors
(`run-ikvixcj6`).

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-chat-settings.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-chat-settings.py renderer-port/local/parity/runs/run-cje4q6an
python renderer-port/tools/check.py
```
