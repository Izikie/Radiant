# Player inventory slot hover highlights

Minecraft 26.3's `AbstractContainerScreen.extractSlotHighlightBack` submits
the back sprite before the slot contents, and `extractSlotHighlightFront`
submits the front sprite above the contents. Survival inventory now uses
the same extraction path as creative inventory. Radiant's 1.8.9 hit test
and `Slot.canBeHovered()` determine which slot draws a highlight.

The legacy back layer is transparent and emits no draw. The front layer
uses a 16×16 white quad with alpha 128/255 and preserves destination alpha,
matching the OpenGL color mask. Vulkan draws the front layer above the
slot contents. The main OpenGL window and comparison reference draw the
highlight at its original position in the slot loop.

## Same-frame comparisons

The 743×481 fixture holds the player preview facing forward and suppresses
tooltips to isolate the highlight. It visits a crafting input and output,
a counted stack, an empty inventory slot, an empty armor slot, stained
glass, a counted hotbar stack and a cursor position outside the slots.
Shader packs, antialiasing and anisotropic filtering are off.

At `2831946e`, fixture `run-o3apgigp` matched all 324 populated frames with
zero differing RGB pixels and zero Vulkan validation errors. In 154 frames,
the highlight changed pixels only within the expected slot and the
highlighted slot matched the main OpenGL framebuffer. The 20 sampled frames
with the cursor outside the slots submitted zero highlights.

| Configuration | Exact populated frames | Craft input | Craft output | Stack count | Empty | Armor | Glass | Hotbar | Outside |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Display lists | 76/76 | 6 | 6 | 6 | 5 | 5 | 5 | 5 | 5 |
| Display lists with render regions | 88/88 | 6 | 6 | 6 | 6 | 5 | 5 | 5 | 5 |
| VBOs | 83/83 | 6 | 6 | 6 | 6 | 5 | 5 | 5 | 5 |
| VBOs with render regions | 77/77 | 6 | 6 | 6 | 5 | 5 | 5 | 5 | 5 |

Production `check.py` at `2831946e` matched 100/100 populated frames
before the fixture (`run-qolgb10n`) and 107/107 after rebuilding production
classes (`run-ls1dj402`). Both runs covered all four configurations with
zero differing RGB pixels and zero Vulkan validation errors.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/player-slot-hover.init.gradle --seconds 8
python renderer-port/local/parity/fixtures/verify-player-slot-hover.py renderer-port/local/parity/runs/run-o3apgigp
python renderer-port/tools/check.py
```
