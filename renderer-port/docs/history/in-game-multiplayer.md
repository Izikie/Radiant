# In-game Multiplayer

Minecraft 26.3's `JoinMultiplayerScreen` registers the title, server list and
two rows of footer buttons in a `HeaderAndFooterLayout`. `Screen` extracts
the background and widgets in separate strata, then extracts deferred tooltips.
`AbstractSelectionList` extracts the list background, scissored rows,
separators and scrollbar. `ServerSelectionList` supplies saved servers, the
LAN scan indicator and discovered LAN servers.

Radiant's `GuiMultiplayer` submits its in-world gradient through the screen
background stratum, then submits the existing server list, title and buttons
through the screen content stratum. Ping and player-list tooltips use the
deferred tooltip layer. The existing `GuiSlot` draws opaque tiled masks over
rows that extend above or below the viewport. Those masks also form the visible
header and footer, so a 26.3 scissor and separator sprites would change the
legacy result. The list keeps its four-pixel edge fades, selection outline and
scrollbar. The in-game list body shows the gradient over the world.

## Same-frame comparisons

The 743×481 fixed-yaw fixture opens Multiplayer through the pause menu and
seeds saved servers and a synthetic LAN server. It checks the in-world gradient,
row text, custom icon and partial clipping, list masks and fades, scrollbar,
title, and all seven button labels and sprite states. It exercises saved-server
and LAN selection, the icon action hover, and the ping, player-list and offline
tooltips. It also compares the pixels changed by the screen in the main OpenGL
framebuffer with the OpenGL comparison image. Shader packs, antialiasing and
anisotropic filtering are off.

At `b8719f95` the fixture matched 435/435 populated frames, including 147
with Multiplayer visible, with zero differing RGB pixels and zero Vulkan
validation errors.

| Configuration | Exact populated frames | Multiplayer visible | Run |
| --- | ---: | ---: | --- |
| Display lists | 108/108 | 36 | `run-30tg38iw` |
| Display lists with render regions | 108/108 | 37 | `run-0uxijl58` |
| VBOs | 113/113 | 38 | `run-w8dfb3ux` |
| VBOs with render regions | 106/106 | 36 | `run-w8dfb3ux` |

Production `check.py` rebuilt the client at `b8719f95` after the fixture.
It matched 108/108 populated frames across all four configurations with zero
differing RGB pixels and zero Vulkan validation errors (`run-a_2i5qgq`).

Run the fixture and rebuild production from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/multiplayer.init.gradle --seconds 5
python renderer-port/local/parity/fixtures/verify-multiplayer.py renderer-port/local/parity/runs/<fixture-run>
python renderer-port/tools/check.py
```
