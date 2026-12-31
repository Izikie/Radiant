# Resource loading error dialogs

Minecraft 26.3's `ErrorScreen` extracts a full-screen gradient separately
from its widgets and centered text. Both error branches of Radiant's
`Minecraft.refreshResourcesAsync` open the `GuiErrorScreen` already used by
the [save-list error](worldless-save-list-error.md). It extracts the legacy
gradient, shadowed title and single-line exception message, and Cancel button
through the shared GUI path.

The 743 × 481 worldless fixture injects a resource reload exception and a
failed resource-pack discovery future through `refreshResourcesAsync`.
It checks the gradient, title and message glyphs, and Cancel sprites and
label. Each configuration compares three frames per dialog with Cancel idle
and three with Cancel hovered, then clicks Cancel and checks that the title
screen returns.

At `ad197e8c`, which carries renderer commit `1c128d82`, the fixture matched
159/159 populated frames, including all 48 error dialog frames. Both display
list and VBO modes with render regions on and off had zero differing RGB
pixels and zero Vulkan validation errors (`run-y__b098o`).

The production rebuild and `check.py` at `ad197e8c` matched 139/139 populated
frames with zero differing RGB pixels and zero Vulkan validation errors
(`run-a28uax8i`).

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/resource-loading-error.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-resource-loading-error.py renderer-port/local/parity/runs/run-y__b098o
python renderer-port/tools/check.py
```
