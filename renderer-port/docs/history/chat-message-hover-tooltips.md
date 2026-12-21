# Chat message hover tooltips

Minecraft 26.3 collects the hovered text style during focused chat
extraction. `GuiGraphicsExtractor.extractDeferredElements` resolves
its hover event and extracts the pending tooltip in a later GUI stratum.
Radiant finds the hovered component with the existing chat hit test,
then extracts the tooltip after screen content through the existing
Vulkan tooltip layer. The OpenGL tooltip uses the same background
gradients and shadowed text submitted to Vulkan.

Radiant keeps the 1.8.9 tooltip data and layout, including explicit
line breaks in text hovers, item and entity NBT, the advanced-tooltip
setting for entity hovers, and legacy achievement hovers. Achievement
tooltip lines use a mutable list so the wrapped description can follow
the name and type.

## Same-frame comparisons

The 641×481 fixture opens the in-game chat subclass with focused
history and a populated input field. It checks cursor positions over
text, an item, an entity with advanced tooltips on and off,
an achievement, invalid item data, plain text, and empty space. It
also checks a multiline tooltip at the right edge, where it flips left.
The verifier checks for tooltip background and glyph submissions,
overlap with chat history and the input bar, and agreement with the
main OpenGL framebuffer wherever the tooltip changes pixels.
Shader packs, antialiasing and anisotropic filtering are off.

At `8252d8ec`, `run-8zd1lpn8` matched 255/255 populated frames
with zero differing RGB pixels and zero Vulkan validation errors.
All 99 visible tooltips overlapped focused chat history. The
multiline text tooltip also overlapped the input bar in 34 frames.

| Configuration | Exact populated frames | Tooltip over history | Tooltip over input |
| --- | ---: | ---: | ---: |
| Display lists | 78/78 | 26 | 9 |
| Display lists with render regions | 57/57 | 24 | 8 |
| VBOs | 60/60 | 25 | 9 |
| VBOs with render regions | 60/60 | 24 | 8 |

Production `check.py` at `8252d8ec` matched 100/100 populated
frames before the fixture (`run-z7fp1eg8`) and 106/106 populated
frames after rebuilding the production classes (`run-y8kbu4yk`).
Both runs covered all four configurations with zero differing RGB
pixels and zero Vulkan validation errors.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/chat-hover.init.gradle --seconds 8
python renderer-port/local/parity/fixtures/verify-chat-hover.py renderer-port/local/parity/runs/run-8zd1lpn8
python renderer-port/tools/check.py
```
