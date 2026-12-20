# Creative inventory tab and destroy-slot tooltips

Minecraft 26.3's `CreativeModeInventoryScreen.extractRenderState` queues a
tooltip for the first hovered tab and for the destroy slot on the inventory
tab. `GuiGraphicsExtractor.extractDeferredElements` submits the pending
tooltip in its own GUI stratum, with the background and frame before the text.

Radiant routes both labels through the existing deferred tooltip layer above
the carried item. The 1.8.9 hover bounds, localized labels, placement, gradient
frame, and shadowed glyphs come from the same code that draws them in OpenGL.
Both labels remain eligible while the player carries a stack.

## Same-frame comparisons

The 743×481 fixture hovers the unselected Search Items tab, the selected
Survival Inventory tab with a carried stack, and the destroy slot with and
without a carried stack. It also hovers the destroy-slot coordinates on the
Building Blocks tab to confirm that there is no tooltip there. The verifier
checks the exact label, nine background quads followed by glyphs, and visible
OpenGL pixel changes. Shader packs, antialiasing, and anisotropic filtering are
off.

The first fixture used a mouse-following player preview and matched 330/331
populated frames (`run-sn33fxkl`). Display-list render-regions sample 112
showed one differing player preview pixel at `(247, 151)` in the capture, with
OpenGL RGB `(82, 118, 80)` and Vulkan RGB `(82, 122, 80)`. The Survival Inventory
tooltip was visible elsewhere in the frame. The isolated fixture centers the
player preview's pose while keeping the pointer at the actual hover targets.

At `5fad2992`, `run-1_vhs_f2` matched all 327 populated frames with zero
differing RGB pixels and zero Vulkan validation errors. There were 70 frames
with tab tooltips and 65 with the destroy-slot tooltip.

| Configuration | Exact populated frames | Search Items | Survival Inventory, carried | Destroy Item | Destroy Item, carried | No tooltip |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Display lists | 75/75 | 9 | 9 | 8 | 8 | 8 |
| Display lists with render regions | 80/80 | 9 | 9 | 9 | 8 | 8 |
| VBOs | 84/84 | 8 | 8 | 8 | 8 | 8 |
| VBOs with render regions | 88/88 | 9 | 9 | 8 | 8 | 8 |

Production `check.py` at `5fad2992` matched 101/101 populated frames before
the fixture (`run-o4sypom6`) and 104/104 after rebuilding production classes
(`run-37izr80b`). Both checks covered all four configurations with zero
differing RGB pixels and zero Vulkan validation errors.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/creative-label-tooltip.init.gradle --seconds 8
python renderer-port/local/parity/fixtures/verify-creative-label-tooltip.py renderer-port/local/parity/runs/run-1_vhs_f2
python renderer-port/tools/check.py
```
