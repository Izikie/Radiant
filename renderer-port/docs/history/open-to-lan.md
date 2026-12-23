# Open to LAN

Minecraft 26.3's `WorldOptionsScreen` lays out its title and multiplayer
controls in header, scrollable content, and footer regions. `Screen` extracts
the background before the renderable widgets. `WorldOptionsScreen` supplies the
in-world list texture and draws its header and footer separators after the widgets.

Radiant's `GuiShareToLan` keeps the background and screen-content strata.
The 1.8.9 background is the in-world gradient (`0xC0101010` to `0xD0101010`).
The content uses the original centered title and other-player settings text at
y=50 and y=82, the game mode and command settings at y=100, and Start LAN World
and Cancel at `height - 28`. The controls use the existing button sprites and
font rendering.

## Same-frame comparisons

The 743×481 fixed-yaw fixture clicks Open to LAN in the pause menu, cycles the
four game modes and both command settings, and samples normal and hovered
sprites for each button. It checks the gradient, the two centered strings, and
each button label and sprite. It also compares the pixels the screen changes in
the main OpenGL framebuffer to the OpenGL comparison image. Shader packs,
antialiasing and anisotropic filtering are off.

Fixture `run-92x6nby7` at `bb5f7c0d` matched 477/477 populated frames,
including 163 with Open to LAN visible, with zero differing RGB pixels
and zero Vulkan validation errors.

Production `check.py` at `bb5f7c0d` rebuilt the client after the fixture.
It matched 100/100 populated frames across all four configurations with
zero differing RGB pixels and zero Vulkan validation errors (`run-4k1ab6mu`).

| Configuration | Exact populated frames | Open to LAN visible |
| --- | ---: | ---: |
| Display lists | 112/112 | 41 |
| Display lists with render regions | 128/128 | 41 |
| VBOs | 112/112 | 40 |
| VBOs with render regions | 125/125 | 41 |

Run the fixture from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/open-to-lan.init.gradle --seconds 5
python renderer-port/local/parity/fixtures/verify-open-to-lan.py renderer-port/local/parity/runs/run-92x6nby7
python renderer-port/tools/check.py
```
