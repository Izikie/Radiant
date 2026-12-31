# Achievement notification

Minecraft 26.3's `Gui` extracts toasts after the active screen.
`ToastManager` starts a new GUI stratum, and `AdvancementToast` submits
the background, unshadowed text and item icon. Radiant submits its
`GuiAchievement` notification in that order after the screen and its
tooltips. Both backends use the same legacy notification time and slide
offset. The toast uses the original 160 × 32 sprite, two-line unlock
text or wrapped hint, and the achievement's item model.

The toast's 1.8.9 projection rounds both scaled dimensions up before
covering the full framebuffer. Vulkan uses that projection for the sprite
and glyphs. The item atlas honors the legacy disabled depth test. The
enchanted icon's two glint draws blend over the composed background and
icon in draw order.

## Same-frame comparison

The 743 × 481 fixture samples Taking Inventory with the HUD visible and
both the Benchmarking hint and Overpowered unlock over Creative
Inventory. It checks the sprite, glyphs, icon and glint submissions,
including partly clipped and fully offscreen poses. Each toast sample
also compares the OpenGL reference against the main framebuffer and
checks whether the toast changed the expected frame.

At `c73aeae1`, fixture `run-swwgq127` matched all 164 populated frames,
including 72 toast poses and 60 frames with visible notification pixels.
The run had zero differing RGB pixels and zero Vulkan validation errors.
Shader packs, antialiasing and anisotropic filtering were off.

| Configuration | Exact populated frames | Exact toast poses | Visible toasts |
| --- | ---: | ---: | ---: |
| Display lists | 41/41 | 18/18 | 15 |
| Display lists with render regions | 43/43 | 18/18 | 15 |
| VBOs | 39/39 | 18/18 | 15 |
| VBOs with render regions | 41/41 | 18/18 | 15 |

Production `check.py` at `c73aeae1` matched 129/129 populated frames before
the fixture (`run-h_ii3304`) and 88/88 after rebuilding production classes
(`run-_9qxrpiv`). Both runs had zero differing RGB pixels and zero Vulkan
validation errors.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/achievement-toast.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-achievement-toast.py renderer-port/local/parity/runs/run-swwgq127
python renderer-port/tools/check.py
```
