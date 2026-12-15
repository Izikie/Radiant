# HUD overlay message

Minecraft 26.3 opens a GUI stratum in `Hud.extractOverlayMessage` and
places the centered message at the HUD anchor 68 pixels above the
bottom. Radiant extracts that text into its own stratum in
`GUI before blur`. Both backends use the legacy font and start the
unshadowed text four pixels above the anchor.

The game derives alpha from the remaining time and partial tick over
the last 20 ticks. Radiant retains the legacy submission cutoff of
alpha 8 and the font's alpha test. Plain messages are white, and
record messages use the legacy HSV animation at hue
`remaining / 50`, saturation 0.7 and value 0.6.

The message draws over the sleep tint. Radiant submits its message
before the scoreboard stratum inside the same GUI pass because
the legacy sidebar covers the message where they overlap in a short
window.

## Same-frame comparisons

Production `check.py` at `13ba69a9` matched 109/109 populated frames
across all four configurations (`run-ii2rwrs0`). The production
rebuild after the fixtures matched 111/111 (`run-shf19z1y`). Both
runs reported zero differing RGB pixels and zero Vulkan validation
errors.

The 640×220 camera-sweep fixture matched 884/887 populated frames
(`run-7kxnlt0q`). Three frames differed by one pixel each. The
display-list render-regions sample 72 differed at (394, 204), below
the message and sidebar. VBO sample 118 and VBO render-regions
sample 127 differed at (316, 88) and (324, 88), respectively, with
the message inactive. All four runs reported zero Vulkan validation
errors.

The fixed-yaw fixture matched 307/307 populated frames across all
four configurations (`run-q05vnw1r`) with zero differing RGB pixels
and zero Vulkan validation errors. It sampled plain and animated
messages at full and partial opacity, a suppressed message below the
fade cutoff, and glyphs submitted below the alpha-test threshold.
It checked the OpenGL blend against the message color and alpha,
allowing one channel level for blend rounding. A long message and
a full sidebar in the short window exposed their overlap. The sleep
phases drew the message over the active tint.

| Configuration | Exact populated frames | Message visible | Sidebar overlap | Sleep tint |
| --- | ---: | ---: | ---: | ---: |
| Display lists | 65/65 | 44 | 14 | 15 |
| Display lists with render regions | 86/86 | 57 | 19 | 20 |
| VBOs | 88/88 | 58 | 20 | 20 |
| VBOs with render regions | 68/68 | 46 | 14 | 16 |

The runs used the default assets with shader packs, antialiasing and
anisotropic filtering off. Run the fixed-yaw fixture from the repository
root in PowerShell.

```powershell
$env:RADIANT_OVERLAY_MESSAGE_STILL_CAMERA = '1'
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/overlay-message.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-overlay-message.py renderer-port/local/parity/runs/run-q05vnw1r
```
