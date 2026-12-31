# Worldless save list error screen

Minecraft 26.3's `WorldSelectionList` opens `ErrorScreen` when it cannot find
the level candidates. `ErrorScreen` extracts the full-screen gradient
separately from the foreground, which contains the Cancel button and
centered text. Radiant uses the existing Vulkan GUI background and content
paths. It keeps the legacy gradient colors, shadowed title and single-line
message at GUI y=90 and y=110, and the Cancel button at y=140. The foreground
keeps Radiant's submission order, with the title and message before the
button.

The 743×481 fixture temporarily moves the saves directory inside each
disposable profile, clicks Singleplayer, and restores the directory as soon
as the save loader failure has opened the error screen. It checks the
gradient, title, message, and button submissions and compares Vulkan against
the main OpenGL framebuffer from the same frame. Each configuration
renders three frames with Cancel idle and three with Cancel hovered, then
clicks Cancel and checks that the title screen returns.

At `79aa5fb9`, the fixture matched 88/88 populated frames, including all
24 save list error frames, with zero differing RGB pixels and zero Vulkan
validation errors (`run-yfy54ldy`).

Production `check.py` at `79aa5fb9` matched 103/103 populated frames across
display lists and VBOs with render regions on and off, with zero differing
RGB pixels and zero Vulkan validation errors (`run-1v6zke0m`). After
rebuilding production classes, `check.py` again passed in all four
configurations with 99/99 exact populated frames and zero Vulkan validation
errors (`run-dxe8g9dn`).

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-error.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-error.py renderer-port/local/parity/runs/run-yfy54ldy
python renderer-port/tools/check.py
```
