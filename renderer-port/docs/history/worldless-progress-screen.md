# Worldless progress screen

Minecraft 26.3's `Screen` extracts the background before `ProgressScreen`
extracts the centered progress text. Radiant's worldless preview now uses
the same background and content layers as the in-world progress screen.
The dirt background retains its repeating texture and RGB 64 tint.
OptiFine custom backgrounds retain the texture and UVs selected for the
current dimension. The completed screen returns to the main menu before
submitting either layer, and Vulkan suspends the worldless preview on that
frame.

The 743×481 fixture uses the default dirt before joining the benchmark world
and loads custom backgrounds from a fixture resource pack after unloading the
world. It covers fixed, full, and stretch scaling at 0%, 37%, and 100%.
It checks the extracted tint, UVs, and glyph submissions against each
fixture state, compares Vulkan with the same OpenGL framebuffer, and
verifies that each screen closes at completion.

At `66983d1f`, the fixture matched 113/113 populated frames, including all
48 worldless progress frames, and verified 16 returns to the main menu
(`run-u5dflmxd`). Production `check.py` matched 115/115 populated frames
(`run-hqf2eolv`) and 113/113 after rebuilding production classes
(`run-8psc1k8i`). All runs covered display lists and VBOs with render
regions on and off, with zero differing RGB pixels and zero Vulkan
validation errors.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-progress.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-progress.py renderer-port/local/parity/runs/run-u5dflmxd
python renderer-port/tools/check.py
```
