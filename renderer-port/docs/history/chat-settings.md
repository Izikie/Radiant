# In-game Chat Settings

Minecraft 26.3's `ChatOptionsScreen` adds its options as paired controls to
the `OptionsSubScreen` list. The base screen registers the title header,
options list and Done footer as renderables. `Screen` extracts those
renderables after the background.

Radiant supplies its 1.8.9 title, two-column layout and Done button to the
shared screen content layer after the in-world gradient. The existing
widget extraction submits the toggle sprites and glyphs, slider tracks,
two-piece slider handles and value glyphs in their original order.

## Same-frame comparisons

Production `check.py` at `2f18c30e` matched 92/92 populated frames
before the fixture (`run-8uy6cel7`) and 82/82 after rebuilding production
classes (`run-r8x49ouo`). Both runs had zero differing RGB pixels and
zero Vulkan validation errors across all four configurations.

The 743×481 fixed-yaw fixture opens Chat Settings through the in-game
Options button. It samples the initial layout, clicks Chat Colors, drags
Chat Opacity to its midpoint (displayed as 55%), and hovers Done. It
checks the title glyphs, all five toggles, all five slider tracks and
handles, and the Done sprite and glyphs. It also verifies that each
widget changes pixels over the in-world gradient and matches the
same-frame main OpenGL framebuffer. The fixture uses default assets with
shader packs, antialiasing and anisotropic filtering off.

Fixture `run-lh6b2uym` matched 200/200 populated frames with zero
differing RGB pixels and zero Vulkan validation errors. Chat Settings
was visible in 114 populated frames.

| Configuration | Exact populated frames | Chat Settings visible |
| --- | ---: | ---: |
| Display lists | 56/56 | 30 |
| Display lists with render regions | 45/45 | 25 |
| VBOs | 49/49 | 29 |
| VBOs with render regions | 50/50 | 30 |

Run the fixture from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/chat-settings.init.gradle --seconds 5
python renderer-port/local/parity/fixtures/verify-chat-settings.py renderer-port/local/parity/runs/run-lh6b2uym
python renderer-port/tools/check.py
```
