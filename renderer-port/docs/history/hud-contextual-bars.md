# Contextual HUD bars

Minecraft 26.3's `Hud.extractHotbarAndDecorations` selects the contextual
bar after player and vehicle health. `ExperienceBar` and `JumpableVehicleBar`
extract a 182 × 5 background and a left-aligned progress crop into
`GUI before blur`. Radiant feeds this stage the matching regions of its
1.8.9 HUD icon atlas and captures the OpenGL alpha cutoff and disabled
blending. The main window continues to draw the sprites with OpenGL.

Radiant selects the jump bar for a saddled horse and the experience bar
in survival or adventure when the player has no saddled horse. Both fills
use `(int) (progress * 183)`, so a full fill submits a 183-pixel crop.
The horse bar uses the 1.8.9 jump power through its countdown. The 26.3
cooldown sprite would change those pixels. The experience-level number
is a separate HUD element and still draws through the legacy text path.

## Same-frame comparisons

Production `check.py` at `ca835fa5` matched 100/100 populated frames before
the fixture (`run-2qe3i4zh`) and 111/111 after rebuilding without it
(`run-xru404f3`). Both runs covered all four configurations with zero
differing RGB pixels and zero Vulkan validation errors.

The fixture drives the real contextual bar selection with temporary game
modes, a saddled or unsaddled horse, and fixed experience and jump values.
It logs the sprite regions and crop widths and measures the columns changed
by each sprite in the OpenGL comparison framebuffer. Both comparisons use
an 854 × 480 framebuffer with shader packs, antialiasing and anisotropic
filtering off.

All 606 populated fixture frames matched at `ca835fa5` with zero differing
RGB pixels and zero Vulkan validation errors (`run-r6epev7q`).
The fixture observed a bar in 526 frames. In each configuration, creative
without a horse hid the bar, a saddled horse took priority over experience
and drew in creative, and an unsaddled horse let the experience bar draw.
Each bar showed an empty background, a partly filled bar and a full bar.
The partial experience crops changed 45 and 91 GUI columns. The partial
jump crop changed 113 columns. Each full crop changed 182 columns because
its final atlas column is transparent.

| Configuration | Exact frames | Bar visible |
| --- | ---: | ---: |
| Display lists | 160/160 | 140 |
| Display lists with render regions | 149/149 | 129 |
| VBOs | 148/148 | 128 |
| VBOs with render regions | 149/149 | 129 |

Run the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/contextual-bars.init.gradle --seconds 5`.
