# Player inventory slot item tooltips

Minecraft 26.3's `AbstractContainerScreen.extractTooltip` checks the hovered
slot after extracting the carried item. `GuiGraphicsExtractor` submits the
deferred tooltip in its own stratum, with the background and frame before
the text.

The player inventory shares the creative inventory's slot tooltip stratum.
Radiant supplies the hovered stack, item rarity and advanced tooltip details,
legacy pointer offsets and screen-edge positioning. The legacy tooltip draws
nine background and border quads followed by shadowed glyphs. An occupied
hovered slot supplies a tooltip while the cursor stack is empty.

## Same-frame comparisons

The 743×481 survival inventory fixture holds the player preview facing
forward. It hovers a stone block, repeats the hover while carrying 16 apples,
hovers a renamed damaged pickaxe with advanced tooltips enabled near the
right edge, and hovers an empty slot. The fixture checks for nine background
quads and visible glyphs, verifies that the basic tooltip opens right of the
pointer and the advanced tooltip opens left of it, and compares the changed
tooltip pixels with the main OpenGL framebuffer. Both hidden cases submit
zero tooltip draws. Shader packs, antialiasing and anisotropic filtering are off.

At `992a9fb8`, fixture `run-8tj6wr6w` matched all 332 populated frames with
zero differing RGB pixels and zero Vulkan validation errors. Tooltips were
visible in 88 frames and a carried stack suppressed the tooltip in 44 frames.

| Configuration | Exact populated frames | Basic | Advanced | Carried stack | Empty slot |
| --- | ---: | ---: | ---: | ---: | ---: |
| Display lists | 88/88 | 11 | 11 | 11 | 10 |
| Display lists with render regions | 78/78 | 11 | 11 | 11 | 11 |
| VBOs | 77/77 | 11 | 11 | 11 | 11 |
| VBOs with render regions | 89/89 | 11 | 11 | 11 | 11 |

The production check before the fixture matched 101/101 populated frames
(`run-4w9to5nz`). The production rebuild after the fixture matched 96/96
(`run-5x7kvkti`). Both ran at `992a9fb8` across all four configurations
with zero differing RGB pixels and zero Vulkan validation errors.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/player-slot-tooltip.init.gradle --seconds 8
python renderer-port/local/parity/fixtures/verify-player-slot-tooltip.py renderer-port/local/parity/runs/run-8tj6wr6w
python renderer-port/tools/check.py
```
