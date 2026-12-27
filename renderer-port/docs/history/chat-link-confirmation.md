# In-game chat link confirmation

Minecraft 26.3's `ConfirmLinkScreen` adds the untrusted-link warning and a
row of three 100-pixel buttons to `ConfirmScreen`. `Screen` extracts the
background before the screen's contents.

Radiant extracts the in-world gradient in the shared screen background stratum
and the title, wrapped URL, buttons, and security warning in the screen content
stratum. OpenGL draws the warning after the buttons, so extraction keeps that
order along with the legacy positions, colors, labels, and button sprites.

## Same-frame comparisons

The 743×481 fixed-yaw fixture clicks an untrusted HTTPS link in in-game chat.
It checks the gradient, title, two URL lines, warning color, and the sprites
and labels for all three buttons, including each hover state. It compares
the pixels changed by the dialog in the main OpenGL framebuffer against the
OpenGL comparison image. Yes, Copy to Clipboard, and No each return to the
same chat screen. Fixture hooks verify the URI and clipboard text at the
call sites. Shader packs, antialiasing, and anisotropic filtering are off.

At `097aa182`, the fixture matched 387/387 populated frames, including 96
with the confirmation visible, with zero differing RGB pixels and zero
Vulkan validation errors (`run-64vxfe9l`).

| Configuration | Exact populated frames | Confirmation visible |
| --- | ---: | ---: |
| Display lists | 102/102 | 24 |
| Display lists with render regions | 90/90 | 24 |
| VBOs | 92/92 | 24 |
| VBOs with render regions | 103/103 | 24 |

Production `check.py` matched 112/112 populated frames before the fixture
(`run-_7a8isop`) and 109/109 after the production rebuild (`run-nowl47d7`),
both at `097aa182` across all four configurations with zero differing RGB
pixels and zero Vulkan validation errors.

Run the fixture and rebuild production from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/chat-link.init.gradle --seconds 4
python renderer-port/local/parity/fixtures/verify-chat-link.py renderer-port/local/parity/runs/<fixture-run>
python renderer-port/tools/check.py
```
