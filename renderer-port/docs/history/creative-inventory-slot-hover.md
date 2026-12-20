# Creative inventory slot hover highlights

Minecraft 26.3's `AbstractContainerScreen.extractSlotHighlightBack` submits
the back sprite before the slot contents. `extractSlotHighlightFront`
submits the front sprite above the contents. Both methods use the hovered
slot and its highlight eligibility.

Radiant uses the 1.8.9 hover hit test and `Slot.canBeHovered()`. The legacy
back layer is fully transparent, so it contributes no draw. The front layer
uses a 16×16 white quad at the slot position with alpha 128/255. Its blend
preserves destination alpha to match the OpenGL color mask. The Vulkan GUI
renderer consumes the front layer above the slot contents. The OpenGL
comparison replays the highlight at its original position in the slot loop.

## Same-frame comparisons

The 743×481 fixture visits a Building Blocks catalog slot, a stack with a
count, an empty inventory slot, an empty armor slot, a translucent glass
stack and a position outside the slots. It holds the player preview facing
forward and measures the OpenGL pixels changed by the highlight. Hovered
samples must change pixels inside the selected slot only, and unhovered
samples must submit zero highlights. Shader packs, antialiasing and
anisotropic filtering are off.

At `93257f1c`, `run-eus6npld` matched all 297 populated frames with zero
differing RGB pixels and zero Vulkan validation errors. Highlights visibly
rendered in 137 frames. The cursor was outside the slots in 24 frames.

| Configuration | Exact populated frames | Catalog | Stack count | Empty | Armor | Glass | Outside |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Display lists | 64/64 | 7 | 7 | 6 | 6 | 6 | 6 |
| Display lists with render regions | 86/86 | 7 | 7 | 7 | 7 | 7 | 6 |
| VBOs | 74/74 | 7 | 7 | 7 | 7 | 7 | 6 |
| VBOs with render regions | 73/73 | 7 | 7 | 7 | 7 | 7 | 6 |

The production check before the fixture matched 94/94 populated frames
(`run-809yurmh`). The production rebuild after the fixture matched 106/106
populated frames (`run-1d6tl49k`). Both ran at `93257f1c` across all four
configurations with zero differing RGB pixels and zero Vulkan validation
errors.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/creative-slot-hover.init.gradle --seconds 8
python renderer-port/local/parity/fixtures/verify-creative-slot-hover.py renderer-port/local/parity/runs/run-eus6npld
python renderer-port/tools/check.py
```
