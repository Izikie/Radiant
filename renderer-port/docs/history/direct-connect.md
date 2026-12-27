# In-game Direct Connect

Minecraft 26.3's `Screen` extracts the background into its own stratum.
`DirectJoinServerScreen` extracts the registered Join Server and Cancel
buttons through `Screen`, then extracts the title, address label and `EditBox`.

Radiant's `GuiScreenServerList` uses the existing in-world gradient stratum
and submits the title, label, `GuiTextField` and buttons through the screen
content stratum. It keeps the legacy draw order, positions, text colors and
button sprites. The legacy field draws a gray border and black fill and
applies its blue color-logic selection after the text and caret. The existing
Vulkan text field capture carries those draws into the content stratum.

## Same-frame comparisons

The 743×481 fixed-yaw fixture opens Direct Connect through the in-game
Multiplayer button in the pause menu. It checks the in-world gradient,
title, address label, field border and fill, the caret in an empty field,
typed text, a scrolled address with a selection, and both button labels
and sprite states. It checks that editing the address controls Join Server
availability and that the pixels changed by the screen in the main OpenGL
framebuffer agree with the OpenGL comparison image. Shader packs,
antialiasing and anisotropic filtering are off.

At `5096f2c5` the fixture matched 491/491 populated frames, including 167
with Direct Connect visible, with zero differing RGB pixels and zero
Vulkan validation errors (`run-gymv078j`).

| Configuration | Exact populated frames | Direct Connect visible |
| --- | ---: | ---: |
| Display lists | 129/129 | 42 |
| Display lists with render regions | 115/115 | 41 |
| VBOs | 117/117 | 42 |
| VBOs with render regions | 130/130 | 42 |

Production `check.py` rebuilt the client at `5096f2c5` after the fixture.
It matched 87/87 populated frames across all four configurations with zero
differing RGB pixels and zero Vulkan validation errors (`run-7qz0k81z`).
Two earlier production attempts ended when the benchmark window changed
size, with zero differing RGB pixels in their captured frames.

Run the fixture and rebuild production from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/direct-connect.init.gradle --seconds 5
python renderer-port/local/parity/fixtures/verify-direct-connect.py renderer-port/local/parity/runs/<fixture-run>
python renderer-port/tools/check.py
```
