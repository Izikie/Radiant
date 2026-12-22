# In-game Controls

Minecraft 26.3's `ControlsScreen` extracts an options list. Its separate
`KeyBindsScreen` extracts a list of category labels, key descriptions,
and change and reset buttons. `AbstractSelectionList` extracts the list
background, clipped rows, separators, and scrollbar. `OptionsSubScreen`
registers a title header and a footer around the list.

Radiant's 1.8.9 Controls screen supplies its mouse settings and key-binding
rows in one content stratum over the in-world gradient. The list viewport
is transparent in-world. Its tiled header and footer cover the portions of
rows outside the viewport and act as the legacy clip. The four-pixel fades
and six-pixel scrollbar follow the masks. The title draws after the header
texture so that the texture leaves the glyphs visible. The footer buttons
and mouse options follow the title. Button sprites, text, tints, and
positions come from the same screen draws as the OpenGL main window.

## Same-frame comparisons

Production `check.py` at `accdec3c` matched 112/112 populated frames
before the fixture (`run-jtt039a4`) and 88/88 after rebuilding production
classes (`run-sqdjibmr`). Both runs passed all four configurations with
zero differing RGB pixels and zero Vulkan validation errors.

The 743×481 fixed-yaw fixture clicks Controls in the in-game Options
screen. It samples a key hover, key selection and rebinding, a 17-pixel
scroll with partially visible rows, the bottom of the list, Done hover,
and reset. The verifier checks both tiled masks, the fades and scrollbar,
row glyphs, title glyphs, widget sprites, and Done glyphs. It checks that
list pixels change over the in-world gradient and that the title and
footer are visible over the legacy tiles. The affected pixels must also
match the main OpenGL framebuffer. The fixture uses default assets with
shader packs, antialiasing, and anisotropic filtering off.

Fixture `run-9yg8xjj_` matched 226/226 populated frames across all four
configurations, including 126 with Controls visible. It reported zero
differing RGB pixels and zero Vulkan validation errors. Every configuration
exercised all eight fixture states.

| Configuration | Exact populated frames | Controls visible |
| --- | ---: | ---: |
| Display lists | 53/53 | 31 |
| Display lists with render regions | 56/56 | 32 |
| VBOs | 56/56 | 32 |
| VBOs with render regions | 61/61 | 31 |

Run the fixture from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/controls.init.gradle --seconds 5
python renderer-port/local/parity/fixtures/verify-controls.py renderer-port/local/parity/runs/run-9yg8xjj_
python renderer-port/tools/check.py
```
