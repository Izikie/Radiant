# In-game Options controls

Minecraft 26.3 registers Options controls as renderable widgets. `Screen`
extracts them in registration order in the content stratum after the
background. `Button` submits its sprite before its label, and
`AbstractSliderButton` submits the track, handle and label in that order.

Radiant's Options screen submits its existing widget list after the title in
the same content stratum. The controls feed the 1.8.9 atlas coordinates,
dimensions, label colors and hover or disabled states into the existing GUI
texture and text pipelines. The split atlas sprites preserve the legacy track,
handle and button edges. The difficulty button and lock use the same widget
submission path, with the lock sprite selected from its existing state.

## Same-frame comparisons

Production `check.py` at `a5f25d98` matched 112/112 populated frames before
the fixture (`run-rbhphqax`) and 101/101 after rebuilding production classes
(`run-4ji6b9h3`). Both runs covered all four configurations with zero
differing RGB pixels and zero Vulkan validation errors.

The 743×481 fixed-yaw fixture opens the real `GuiOptions` during the
benchmark's screen phase. It exercises the normal controls, Done hover, FOV
drag, difficulty lock hover and locked difficulty. The fixture drives the
slider through its mouse handlers and sets the difficulty lock widget state
directly. It checks the atlas rows and slider position, the title and controls
over the gradient, and the changed pixels against the main OpenGL framebuffer.
The runs use default assets with shader packs, antialiasing and anisotropic
filtering off.

At `a5f25d98`, fixture run `run-_xzh9_yr` matched all 155 populated frames
with zero differing RGB pixels and zero Vulkan validation errors. The 36
Options samples each submitted 23 control sprite quads plus label glyphs.
All five control states appeared in every configuration.

| Configuration | Exact populated frames | Options visible |
| --- | ---: | ---: |
| Display lists | 43/43 | 9 |
| Display lists with render regions | 45/45 | 9 |
| VBOs | 34/34 | 9 |
| VBOs with render regions | 33/33 | 9 |

Run the fixture from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/options-controls.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-options-controls.py renderer-port/local/parity/runs/run-_xzh9_yr
python renderer-port/tools/check.py
```
