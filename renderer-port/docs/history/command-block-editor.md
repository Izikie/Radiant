# In-game command block editor

Minecraft 26.3's `AbstractCommandBlockEditScreen` extracts the command and previous output fields and their
labels. `CommandBlockEditScreen` supplies the block editor's controls. Radiant uses the shared screen-content
extraction and preserves the 1.8.9 selector hints, field positions, caret, selection, and output tracking. The
legacy widgets draw after the text fields to preserve their priority when they overlap on a short window.

Production `check.py` at `104dd3a4` matched 101/101 populated frames across all four configurations
before the fixture (`run-1zvo8r9d`) and after the production rebuild (`run-nq6ep4on`). Both runs had zero
differing RGB pixels and zero Vulkan validation errors.

The fixed-yaw 743×481 fixture matched 248/248 populated frames, including 18 editor frames per configuration,
with zero differing RGB pixels and zero Vulkan validation errors (`run-pxth14t8`). The fixture activated a real
command block through the player entry point and exercised nine states. It measured the gradient, title,
selector hints, command and output fields, caret and selection, output toggle, and Done and Cancel buttons
against the main OpenGL framebuffer. Cases included output tracking off and on, empty previous output,
and a disabled Done button.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/swarm-command-block.init.gradle --seconds 4
python renderer-port/local/parity/fixtures/verify-swarm-command-block.py renderer-port/local/parity/runs/<fixture-run>
```
