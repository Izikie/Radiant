# In-world resource-pack progress screen

Minecraft 26.3's `Screen` extracts the background before `ProgressScreen`
extracts its centered progress text. Radiant uses those same GUI layers for
the existing in-world gradient and shadowed text. The header and stage retain
their legacy positions at GUI y=70 and y=90. Radiant shows both lines only at
positive progress, while 26.3 can show the header at zero. The completed screen
closes before it submits either layer.

The fixed-yaw 743×481 fixture opens `GuiScreenWorking` over the benchmark
world and drives its progress callbacks through 0%, 37%, 100%, and completion.
It checks the submitted background and both text rows, confirms that the
completed screen closes, and compares the OpenGL reference with the main
framebuffer before comparing the same frame with Vulkan.

At `66ca9e26` the fixture matched 158/158 populated frames, including all 36
with the progress screen visible and all four close frames (`run-vngrfz1q`).
Production `check.py` matched 106/106 populated frames after the fixture
rebuild (`run-a1h1d6es`). Both runs covered display lists and VBOs with render
regions on and off, with zero differing RGB pixels and zero Vulkan validation
errors.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/resource-pack-progress.init.gradle --seconds 4
python renderer-port/local/parity/fixtures/verify-resource-pack-progress.py renderer-port/local/parity/runs/run-vngrfz1q
python renderer-port/tools/check.py
```
