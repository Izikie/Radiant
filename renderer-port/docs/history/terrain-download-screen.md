# Terrain download screen

Minecraft 26.3's `LevelLoadingScreen` extracts its background separately from
the centered terrain status. Radiant uses that structure with the legacy
repeating dirt texture tinted to RGB 64 or the dimension-specific custom
loading texture. The textured background uses the same submission path as
the End credits. The status keeps its localized white text, shadow, and
position 50 GUI pixels above the vertical center.

The fixed-yaw 743×481 fixture opens the terrain download screen with the
default background and a custom texture in fixed, full, and stretch modes.
It samples three frames per background in each configuration, checks the
extracted background and glyphs, and compares the OpenGL reference against
the main OpenGL framebuffer.

At `f18bf452` the fixture matched 163/163 populated frames, including 48
terrain download frames (`run-yovgwk4o`). Production `check.py` matched
108/108 populated frames (`run-m_14xa5g`) and 100/100 after rebuilding
production classes (`run-30n6kudd`). The runs covered display lists and VBOs
with render regions on and off, with zero differing RGB pixels and zero
Vulkan validation errors.

The End credits fixture also matched 176/176 populated frames, including
64 End credits frames, through the shared background path (`run-ntye_jj9`).

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/terrain-download.init.gradle --seconds 4
python renderer-port/local/parity/fixtures/verify-terrain-download.py renderer-port/local/parity/runs/run-yovgwk4o
```
