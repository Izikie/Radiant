# In-game Add Server and Edit Server

Minecraft 26.3's `ManageServerScreen` uses the shared `Screen` background and
extracts the resource-pack control and action buttons through `Screen`. It
extracts the title, labels and two `EditBox` fields into screen content.

Radiant's `GuiScreenAddServer` uses the existing in-world background stratum
and extracts the title, labels, `GuiTextField` draws and buttons into screen
content. It preserves the legacy text, positions, colors and button sprites.
The fields draw before the buttons, preserving legacy pixel precedence where
the controls overlap in a short viewport. The shared field extractor includes
the legacy blue color-logic selection.

## Same-frame comparisons

The 743×481 fixed-yaw fixture uses the Multiplayer button in the pause menu,
then clicks Add Server, saves a fixture entry and clicks Edit on that entry.
It checks initial focus and field values, disabled and enabled Add states, the
gradient, title, labels, both field borders and fills, button hover states and
the selection in a horizontally scrolled address. The fixture cycles the
resource-pack mode and checks that canceling Edit preserves the saved entry
when the benchmark reaches the cancel action. It compares the pixels changed
by the form in the main OpenGL framebuffer with the OpenGL comparison image.
Shader packs, antialiasing and anisotropic filtering are off.

At `97716a19`, the fixture matched 313/313 populated frames with zero differing
RGB pixels and zero Vulkan validation errors. The display-list results are
from `run-i1sqr6k2`, and the VBO results are from `run-5_k353an`.

| Configuration | Exact populated frames | Add Server visible | Edit Server visible |
| --- | ---: | ---: | ---: |
| Display lists | 79/79 | 12 | 12 |
| Display lists with render regions | 70/70 | 12 | 10 |
| VBOs | 81/81 | 12 | 12 |
| VBOs with render regions | 83/83 | 12 | 11 |

Production `check.py` rebuilt the client after the fixture and matched 61/61
populated frames at `97716a19` across all four configurations, with zero differing
RGB pixels and zero Vulkan validation errors (`run-z54xpb16`).

The initial display-list probe used a name longer than the legacy field limit,
which clipped the text before a selection could be drawn. The corrected probe
selects text in the address field. The initial display-list render-regions
benchmark also ended without the completion marker, with zero differing RGB
pixels in its captured frames.

Run the fixture and rebuild production from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/server-form.init.gradle --seconds 5
python renderer-port/local/parity/fixtures/verify-server-form.py renderer-port/local/parity/runs/<fixture-run>
python renderer-port/tools/check.py
```
