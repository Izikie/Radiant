# Standalone FPS text

Minecraft 26.3's `DebugEntryFps` supplies a priority line to
`DebugScreenOverlay.extractRenderState`. Debug entries marked `ALWAYS_ON`
remain available with the main debug overlay closed. The extractor
places the first priority line at the upper left in a separate GUI stratum.

Radiant extracts the glyphs from the existing `Config.drawFps` call in
`EntityRenderer.updateCameraAndRender`. This preserves the legacy FPS,
minimum FPS, chunk and entity counters, and gray text with its shadow at
(2, 2). The stratum follows the in-game HUD, including the player list.
Radiant uses the legacy `ofShowFps` and F3 gates, and draws the line before
any active screen. In 26.3, the GUI extracts debug text after screens.

## Same-frame comparisons

Production `check.py` at `17d9b144` matched 103/103 populated frames
before the fixture (`run-9isfdtyn`) and 112/112 after rebuilding the
production classes (`run-2ofvy4xj`). Both runs covered all four
configurations with zero differing RGB pixels and zero Vulkan validation
errors.

The 461×181 fixed-yaw fixture at `17d9b144` matched 385/385 populated
frames in `run-8bytivni`, with zero differing RGB pixels and zero Vulkan
validation errors. Sampling before and after the FPS submission confirmed
the gray glyphs and shadows in the upper left. With F3 on, the debug
columns rendered and the standalone line was absent. In the overlap
phase, the FPS glyphs changed pixels previously drawn by the sidebar.

| Configuration | Exact populated frames | FPS option off | FPS without scoreboard | F3 on | FPS over scoreboard |
| --- | ---: | ---: | ---: | ---: | ---: |
| Display lists | 84/84 | 22 | 21 | 20 | 21 |
| Display lists with render regions | 105/105 | 27 | 26 | 27 | 25 |
| VBOs | 113/113 | 29 | 29 | 28 | 27 |
| VBOs with render regions | 83/83 | 21 | 20 | 22 | 20 |

The runs used default assets with shader packs, antialiasing and
anisotropic filtering off. Run the fixture from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/standalone-fps.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-standalone-fps.py renderer-port/local/parity/runs/run-8bytivni
```
