# Worldless Multiplayer

Minecraft 26.3's `JoinMultiplayerScreen` registers its title, server list and
footer controls in a `HeaderAndFooterLayout`. `Screen` extracts the background
and widgets into separate strata and extracts deferred tooltips after the
widgets. `ServerSelectionList` supplies the row content. Its
`AbstractSelectionList` base extracts the list background, scissored rows,
separators and scrollbar.

Radiant submits the outer 1.8.9 dirt quad in the background stratum and
reuses the in-game Multiplayer content and tooltip extraction. The
worldless list body submits a darker dirt tile with a vertical texture
offset tied to scrolling. The existing opaque header and footer masks
cover rows that extend outside the list viewport, preserving the 1.8.9
clipping and four-pixel edge fades in the widget stratum.

## Same-frame comparisons

The 743×481 fixture opens Multiplayer from the main menu and loads ten
entries from a fixture `servers.dat`. It clicks a saved row, samples saved
and synthetic LAN selection, and checks the scrollbar at the top, at a
partial row offset, and at the bottom. It checks the title, row text,
selection borders, dirt tiles, masks, edge fades, and all seven button
labels and sprite states. It exercises ping, player-list and offline
tooltips and clicks Cancel to verify the return to the main menu. Shader
packs, antialiasing and anisotropic filtering were off.

At `40eacd6a`, the fixture matched 95/95 populated frames, including all
56 Multiplayer frames, with zero differing RGB pixels and zero Vulkan
validation errors (`run-odgdasmd`).

| Configuration | Exact populated frames | Multiplayer visible |
| --- | ---: | ---: |
| Display lists | 24/24 | 14 |
| Display lists with render regions | 24/24 | 14 |
| VBOs | 24/24 | 14 |
| VBOs with render regions | 23/23 | 14 |

Production `check.py` at `40eacd6a` matched 60/60 populated frames before
the fixture (`run-azgmudyp`). The first check after rebuilding production
classes matched all 54 populated frames and reported zero validation errors,
but the VBO benchmark timed out during travel (`run-et7p8ktk`).
The four-configuration rerun matched 71/71 populated frames with zero
differing RGB pixels and zero validation errors (`run-vbtfszo0`).

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-multiplayer.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-multiplayer.py renderer-port/local/parity/runs/run-odgdasmd
python renderer-port/tools/check.py
```
