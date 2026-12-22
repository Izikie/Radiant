# In-game Resource Packs

Minecraft 26.3's `PackSelectionScreen` registers the header, two
`TransferableSelectionList` widgets and footer with the screen. The base
screen extracts the widgets after the background. Each list extracts its
header and rows, including pack icons, compatibility fills, transfer
controls and text. The list also submits separators and a scrollbar.

Radiant feeds its in-world gradient and existing pack-picker layout into
the shared GUI extraction. The resource-pack screen uses two shared
separators spanning the window. Its opaque tiled header and footer cover
rows that extend beyond the list edges when scrolling. The separators
retain their four-pixel alpha fades and keep the title, search field and
buttons visible above the list contents.

## Same-frame comparisons

The 903×481 fixed-yaw fixture opens Resource Packs through in-game
Options. It seeds six local packs with custom icons, including one with
an incompatible pack format, and also shows the built-in Default pack.
It hovers a transfer arrow, moves a pack to Selected, scrolls Available,
filters the available packs with the search field, shows the text
selection and hovers Done. The fixture checks the submissions for the
title, both list headers, pack icons, transfer arrow and button sprites.
It checks that both columns and the search field draw over the in-world
background, and that changed pixels match the main OpenGL framebuffer.
Shader packs, antialiasing and anisotropic filtering are off.

Production `check.py` at `609668b4` matched 101/101 populated frames
before the fixtures (`run-x_2mghsi`) and 108/108 after rebuilding
production classes (`run-2auk4gwf`). Both runs covered all four
configurations with zero differing RGB pixels and zero Vulkan
validation errors.

Fixture `run-y9pyraze` matched 215/215 populated frames, including 123
with Resource Packs visible, with zero differing RGB pixels and zero
Vulkan validation errors.

| Configuration | Exact populated frames | Resource Packs visible |
| --- | ---: | ---: |
| Display lists | 54/54 | 31 |
| Display lists with render regions | 56/56 | 33 |
| VBOs | 56/56 | 33 |
| VBOs with render regions | 49/49 | 26 |

The VBO chat input regression fixture (`run-_pjrdh6m`) checked the
shared rectangle submission across all seven input states. It
matched 66/66 populated frames, including 41 with chat input visible,
with zero differing RGB pixels and zero Vulkan validation errors.

Run the fixture from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/resource-packs.init.gradle --seconds 5
python renderer-port/local/parity/fixtures/verify-resource-packs.py renderer-port/local/parity/runs/run-y9pyraze
python renderer-port/tools/check.py
```
