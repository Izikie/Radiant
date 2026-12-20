# Player inventory slot contents

Minecraft 26.3's `AbstractContainerScreen.extractSlots` visits active slots in
menu order. Each slot emits an empty-slot sprite or a GUI item model with its
decorations. A quick-craft preview emits a translucent fill before the model.
`GuiRenderer` prepares the models in the GUI item atlas before drawing the
screen content.

Radiant's `GuiInventory` uses the same extraction hook as creative inventory.
The 1.8.9 container supplies the slot positions, block-atlas armor placeholders,
item models, drag-splitting state, counts and durability bars in its existing
slot order. The comparison renderer translates slot content by the panel
origin and submits it after the background, player preview and crafting label.

## Same-frame comparisons

The 743×481 survival inventory fixture centers the player preview and moves
the cursor off the slots. It exercises a plank and its crafting result, all
four empty armor sprites, a counted stack, an enchanted damaged sword, a chest,
red stained glass, a stacked damaged bow and a counted hotbar slot. It
alternates between ordinary slots and a two-slot quick craft with one capped
count. Shader packs, antialiasing and anisotropic filtering are off.

The fixture measures the pixels changed by slot sprites and fills, models and
decorations, and verifies the completed slot draws against the main OpenGL
framebuffer. The full-frame comparison checks every RGB pixel against the
OpenGL comparison reference.

At `46f491f2`, fixture `run-f0rklwxr` matched all 268 populated frames
with zero differing RGB pixels and zero Vulkan validation errors. The
sampled slot pixels also matched the main OpenGL framebuffer in every mode.

| Configuration | Exact populated frames | Visible slots | Quick-craft previews |
| --- | ---: | ---: | ---: |
| Display lists | 75/75 | 30 | 15 |
| Display lists with render regions | 64/64 | 30 | 15 |
| VBOs | 65/65 | 30 | 15 |
| VBOs with render regions | 64/64 | 31 | 16 |

Production `check.py` at `46f491f2` matched 104/104 populated frames before
the fixture (`run-ze39ll1i`) and 112/112 after rebuilding production classes
(`run-ibpo0x5h`). Both runs covered all four configurations with zero
differing RGB pixels and zero Vulkan validation errors.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/player-inventory-slots.init.gradle --seconds 8
python renderer-port/local/parity/fixtures/verify-player-inventory-slots.py renderer-port/local/parity/runs/run-f0rklwxr
python renderer-port/tools/check.py
```
