# HUD player list

Minecraft 26.3's `Hud.extractTabList` checks the key and local-server
visibility, opens a stratum after chat, and delegates to
`PlayerTabOverlay.extractRenderState`. Radiant submits the player list
in that position in `GUI before blur`. It uses the existing 1.8.9
layout, including sorted columns of at most 20 rows, the 80-entry cap,
and wrapped header and footer text.

The stratum contains the translucent backgrounds, shadowed text,
face and hat layers, score display and ping sprites in legacy draw
order. Face layers use the bound skin texture and reverse the vertical
coordinates for the legacy upside-down case. The score display uses
the current scoreboard objective, legacy blink timing and compact
health text when the hearts no longer fit. Sprites use the active
legacy tint, blend setting and alpha cutoff.

## Same-frame comparisons

Production `check.py` at `8d70fcc7` matched 103/103 populated frames
before the fixture (`run-oucu77g5`) and 120/120 after rebuilding the
production classes (`run-i2b84rz9`). Both runs covered all four
configurations with zero differing RGB pixels and zero Vulkan
validation errors.

The 641×257 fixed-yaw fixture at `8d70fcc7` matched 150/150 populated
frames (`run-emfmnf67`) with zero differing RGB pixels and zero Vulkan
validation errors. It added up to 82 synthetic entries alongside the
local player, so the four-column case presented 80 of 83 entries.
The fixture measured row and column placement, player faces and hats,
all six latency icons, numeric and heart scores, and the difference
made by drawing the player list over already-rendered chat. It also
checked the solo and key-up visibility rules. The one-player objective
phase used a fixture override for the face-free layout. The blinking
phase seeded the legacy health timer before drawing.

| Configuration | Exact populated frames | Player list visible | Player list over chat |
| --- | ---: | ---: | ---: |
| Display lists | 37/37 | 27 | 16 |
| Display lists with render regions | 37/37 | 27 | 16 |
| VBOs | 38/38 | 28 | 17 |
| VBOs with render regions | 38/38 | 28 | 16 |

The runs used default assets with shader packs, antialiasing and
anisotropic filtering off. Run the fixture from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/hud-tab-list.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-hud-tab-list.py renderer-port/local/parity/runs/run-emfmnf67
```
