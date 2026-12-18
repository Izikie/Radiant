# Pause-menu buttons

Minecraft 26.3's `Screen.extractRenderState` walks the renderable widgets in
the screen-content stratum. `AbstractWidget` resolves hover, `WidgetSprites`
selects the sprite, and `Button.Plain` extracts the sprite before its label.
Radiant scopes screen-content extraction around the pause menu's button
list in `GuiScreen.drawScreen`. Buttons feed the existing textured GUI and
font pipelines in list order after the pause title.

Radiant supplies two atlas blits for each button sprite. The two halves
come from opposite ends of the same 200-pixel row in `widgets.png` and
preserve the edges for both full-width and half-width buttons. The selected
row and centered shadowed label retain the legacy hover and enabled-state
rules. The OpenGL comparison replays the same sprite geometry and glyphs.

## Same-frame comparisons

Production `check.py` at `7368b5e7` matched 102/102 populated frames before
the fixture (`run-d4e5jwpx`) and 101/101 after rebuilding production classes
(`run-cc9hagyu`). Both runs covered all four configurations with zero
differing RGB pixels and zero Vulkan validation errors.

The 743×481 fixed-yaw fixture at `7368b5e7` opened the real pause menu,
placed the pointer over Back to Game and disabled Open to LAN. Every pause
sample submitted 10 normal, two hovered, and two disabled sprite halves
and included visible changes in the sprite and foreground label colors of
the three measured buttons. The fixture matched all 154 populated frames
with zero differing RGB pixels and zero Vulkan validation errors
(`run-_28nqcji`).

| Configuration | Exact populated frames | Frames with all three states |
| --- | ---: | ---: |
| Display lists | 36/36 | 10 |
| Display lists with render regions | 35/35 | 10 |
| VBOs | 47/47 | 10 |
| VBOs with render regions | 36/36 | 10 |

The runs used default assets with shader packs, antialiasing and anisotropic
filtering off. Run the fixture and rebuild production classes from the
repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/pause-menu-buttons.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-pause-menu-buttons.py renderer-port/local/parity/runs/run-_28nqcji
python renderer-port/tools/check.py
```
