# Disconnect screen

Minecraft 26.3's `Screen` extracts the background before the
`DisconnectedScreen` layout submits the title, multiline reason, and Back
button. Radiant uses that order with its opaque dirt texture tinted to RGB 64,
legacy text positions and colors, and the existing 200-pixel button and hover
sprite.

The Vulkan preview starts a GUI frame for this screen even when the world is
absent. The comparison samples the main OpenGL framebuffer after composition,
so each worldless comparison covers the complete visible screen. The preview
suspends on return to the parent menu.

The 743×481 fixture opens the screen with a short message before joining the
benchmark world, then with a formatted, wrapped message after unloading it.
It checks six frames per opening, split evenly between normal and hovered
button states. It verifies the background quad, both button sprites, glyph
submissions, Escape handling, and return to the parent screen.

At `10b4ea8f`, the fixture matched 156/156 populated frames, including all
48 disconnect frames (`run-h3dvkpmu`). Production `check.py` matched 106/106
populated frames (`run-aas1sxao`) and 107/107 after rebuilding production
classes (`run-yerliwoj`). All runs covered display lists and VBOs with render
regions on and off, with zero differing RGB pixels and zero Vulkan
validation errors.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/disconnect.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-disconnect.py renderer-port/local/parity/runs/run-h3dvkpmu
python renderer-port/tools/check.py
```
