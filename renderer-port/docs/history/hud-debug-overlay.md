# F3 debug text

Minecraft 26.3's `Hud.extractDebugOverlay` delegates to
`DebugScreenOverlay.extractRenderState`, which opens a GUI stratum
and extracts the left column followed by the right. Radiant follows
that structure in its Vulkan GUI state. Both backends use the same
cached 1.8.9 text and font draws, including reduced debug information,
right-aligned text, blank lines and glyph shadows.

Radiant uses the legacy white text with shadows in place of 26.3's
gray text and translucent line backgrounds. It composes the debug
stratum at its legacy position, above the selected item name and
below the overlay message, title, scoreboard sidebar, chat and player
list. In 26.3, the GUI extracts debug text after the HUD and screens.

## Same-frame comparisons

Production `check.py` at `998f94c3` matched 105/105 populated frames
before the fixture (`run-utb5qud_`) and 94/94 after rebuilding the
production classes (`run-9knmef7l`). Both runs covered all four
configurations with zero differing RGB pixels and zero Vulkan
validation errors.

The 461×181 fixed-yaw fixture at `998f94c3` matched 252/252 populated
frames in `run-dekex20n`, with zero differing RGB pixels and zero
Vulkan validation errors. Sampling before and after each column
confirmed its alignment, white glyphs and dark shadows in full and
reduced modes. In every overlap frame, the overlay message, title,
sidebar, chat and player list each changed pixels already drawn by
the debug overlay.

| Configuration | Exact populated frames | F3 off | Full F3 | Reduced F3 | Full F3 with HUD overlap |
| --- | ---: | ---: | ---: | ---: | ---: |
| Display lists | 53/53 | 13 | 14 | 13 | 13 |
| Display lists with render regions | 64/64 | 17 | 16 | 16 | 15 |
| VBOs | 73/73 | 17 | 19 | 19 | 18 |
| VBOs with render regions | 62/62 | 15 | 16 | 16 | 15 |

The runs used default assets with shader packs, antialiasing and
anisotropic filtering off. Run the fixture from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/hud-debug.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-hud-debug.py renderer-port/local/parity/runs/run-dekex20n
```
