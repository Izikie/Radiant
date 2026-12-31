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

## Worldless screen

The worldless preview now accepts `GuiDownloadTerrain`. It uses the same
background and text submissions as the in-world screen and compares the
result with the main OpenGL framebuffer from that frame.

The 743×481 fixture opens the production screen before the benchmark world
loads and holds it for three frames per background. It uses the default
dirt and a fixture resource pack for the fixed, full, and stretch modes.
It verifies one background quad with the expected tint and UVs, plus all
36 glyph submissions for the English status and its shadow. The fixture
drives the worldless interval locally before allowing the normal benchmark
join to proceed.

At `d8dbb891`, the fixture matched 86/86 populated frames, including all 48
worldless terrain download frames (`run-wtdv4yif`). Display lists and VBOs
with render regions on and off had zero differing RGB pixels and zero Vulkan
validation errors. After rebuilding production classes, `check.py` matched
37/37 populated frames across all four configurations with zero differing RGB
pixels and zero Vulkan validation errors (`run-xrog_zrj`).

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/terrain-download.init.gradle --seconds 4
python renderer-port/local/parity/fixtures/verify-terrain-download.py renderer-port/local/parity/runs/run-yovgwk4o
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-download.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-download.py renderer-port/local/parity/runs/run-wtdv4yif
python renderer-port/tools/check.py
```
