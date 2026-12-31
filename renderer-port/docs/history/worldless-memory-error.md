# Worldless out-of-memory screen

Minecraft 26.3's `OutOfMemoryScreen` uses the shared screen background
stratum and extracts the title, message, and footer buttons as widgets.
Radiant uses the same background and foreground split with its legacy
tiled background, shadowed text at the original coordinates, and the
Back to Title and Quit Game buttons.

The 743×481 fixture opens `GuiMemoryErrorScreen` directly from the main
menu without exhausting the heap. It checks the background quad,
the title and eight message lines, and the button submissions. Each
configuration captures three frames with both buttons idle and three
frames with each button hovered. The fixture clicks Back to Title
and checks that the main menu returns.

At `c1c21466`, the fixture matched 99/99 populated frames, including all
36 out-of-memory frames, with zero differing RGB pixels and zero Vulkan
validation errors across display lists and VBOs with render regions on
and off (`run-0qhugj3j`).

After rebuilding production classes, `check.py` at `c1c21466` matched
104/104 populated frames across all four configurations with zero differing
RGB pixels and zero Vulkan validation errors (`run-53j6_z1p`).

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-memory.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-memory.py renderer-port/local/parity/runs/run-0qhugj3j
python renderer-port/tools/check.py
```
