# In-game Delete Server confirmation

Minecraft 26.3's `JoinMultiplayerScreen` opens a `ConfirmScreen` with a title,
a wrapped warning and two action buttons. `Screen` extracts the background
before those widgets.

Radiant's Delete Server confirmation uses the shared in-world background
stratum and extracts the existing `GuiYesNo` contents in title, warning,
then button order. It keeps the legacy text, wrapping width, coordinates,
button sprites and callbacks.

## Same-frame comparisons

The 743×481 fixed-yaw fixture opens Multiplayer from the pause menu, seeds
a disposable server with a long name, and clicks Delete. It checks the
gradient, title, two warning lines, both button labels and sprites, and each
hover state. It compares the pixels changed by the dialog in the main OpenGL
framebuffer with the OpenGL comparison image. Cancel keeps the entry in
memory and on disk. Confirming Delete on the reopened dialog removes it from
both. Shader packs, antialiasing and anisotropic filtering are off.

At `6cca6cff`, the fixture matched 481/481 populated frames, including 48
with the confirmation visible, with zero differing RGB pixels and zero
Vulkan validation errors (`run-951nulz4`).

| Configuration | Exact populated frames | Confirmation visible |
| --- | ---: | ---: |
| Display lists | 116/116 | 12 |
| Display lists with render regions | 118/118 | 12 |
| VBOs | 129/129 | 12 |
| VBOs with render regions | 118/118 | 12 |

Before the fixture, production `check.py` matched 104/104 populated frames
at `6cca6cff` with zero differing RGB pixels and zero Vulkan validation
errors (`run-vydtq3z0`). The production rebuild after the fixture matched
109/109 across all four configurations, also with zero differing RGB pixels
and zero Vulkan validation errors (`run-mudlomgs`).

Run the fixture and rebuild production from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/delete-server.init.gradle --seconds 5
python renderer-port/local/parity/fixtures/verify-delete-server.py renderer-port/local/parity/runs/<fixture-run>
python renderer-port/tools/check.py
```
