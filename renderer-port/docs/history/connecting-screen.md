# Worldless connecting screen

Minecraft 26.3’s `Screen` extracts the background in its own stratum.
`ConnectScreen` then extracts the Cancel widget through `Screen` and adds the
centered connection status. Radiant uses those background and content strata.
Within the content stratum, Radiant submits the status before the widget to
preserve the 1.8.9 draw order when their bounds overlap. The dirt texture,
translated status, text shadow, and Cancel widget use Radiant’s existing
draw coordinates and state.

## Same-frame comparisons

The 743×481 fixture opens the connecting screen before the benchmark world
loads and opens the authorizing screen after it unloads. A Netty embedded
channel supplies the authorizing state without a remote server. Each mode
compares two frames with Cancel idle and two with it hovered for each
status. The fixture checks the background quad, both Cancel sprite halves,
and the status and button glyphs. Escape leaves the screen open. Clicking
Cancel restores the parent in both states and closes the embedded channel
when authorizing.

The initial fixture opened the startup screen after the frame’s OpenGL
framebuffer bind. The loading screen unbound it and the first comparison
read the previous image. Moving fixture setup before the bind restored
same-frame capture.

At `a294dfde`, the corrected fixture matched 96/96 populated frames,
including 32 connecting-screen frames, across display lists and VBOs with
render regions on and off (`run-irppoz9i`). All eight Cancel actions passed.
The run had zero differing RGB pixels and zero Vulkan validation errors.
Production `check.py` matched 105/105 populated frames before the fixture
(`run-lrbhetr3`) and 103/103 after rebuilding production classes
(`run-ma2kmen7`), both with zero differing RGB pixels and zero Vulkan
validation errors.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/connecting.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-connecting.py renderer-port/local/parity/runs/run-irppoz9i
python renderer-port/tools/check.py
```
