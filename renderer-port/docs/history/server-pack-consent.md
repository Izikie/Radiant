# Server resource-pack consent

Minecraft 26.3's `ClientCommonPacketListenerImpl.PackConfirmScreen` extends
`ConfirmScreen`. `Screen` extracts the background before the title, wrapped
message, and buttons. Radiant's `PackConfirmScreen` uses the same order and
feeds those layers the legacy `GuiYesNo` content. It draws the dirt quad
without a world and the translucent gradient over a world. The title at
y=70, wrapped message starting at y=90, and Yes and No sprites retain their
1.8.9 layout and colors.

The 743 × 481 fixture sends a pack request through `handleResourcePack`
before joining the benchmark world and again with the world visible. It
compares two frames each with neither button hovered, Yes hovered, and No
hovered in both contexts. The in-world fixture also compares the OpenGL
reference with the main framebuffer. The worldless No click returns to the
title and records a declined response. The in-world Yes click closes the
prompt and records acceptance and completion through a stubbed download.
Both clicks save the selected pack preference to the fixture server list.

At `11a53cd8`, fixture `run-nka_ixqh` matched all 150 populated frames,
including the 48 consent frames, with zero differing RGB pixels and zero
Vulkan validation errors. Shader packs, antialiasing, and anisotropic
filtering were off.

| Configuration | Exact populated frames | Exact worldless | Exact in-world |
| --- | ---: | ---: | ---: |
| Display lists | 38/38 | 6/6 | 6/6 |
| Display lists with render regions | 37/37 | 6/6 | 6/6 |
| VBOs | 38/38 | 6/6 | 6/6 |
| VBOs with render regions | 37/37 | 6/6 | 6/6 |

Production `check.py` at `11a53cd8` matched 139/139 populated frames before
the fixture (`run-znv3lle6`) and 145/145 after rebuilding production classes
(`run-9pi98_19`). Both runs had zero differing RGB pixels and zero Vulkan
validation errors.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/server-pack-consent.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-server-pack-consent.py renderer-port/local/parity/runs/run-nka_ixqh
python renderer-port/tools/check.py
```
