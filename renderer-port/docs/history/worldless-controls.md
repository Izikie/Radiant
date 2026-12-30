# Worldless Controls

Minecraft 26.3's `ControlsScreen` extends `OptionsSubScreen`, which registers
a title, an options list, and a Done footer. It puts mouse settings and key
bindings on separate screens. `Screen` extracts the background before the
registered widgets. Radiant uses those strata for the tiled dirt background
and the existing 1.8.9 Controls content, which combines mouse options and
key bindings on one screen.

The worldless list draws its own darker dirt tile with a vertical texture
offset tied to scroll. The legacy header and footer tiles mask rows outside
the viewport. The fades and scrollbar draw over the list and the title and
screen buttons draw over the masks, as in the in-game Controls pass.

## Same-frame comparisons

The 743 × 481 fixture clicks Options from the title menu, then Controls.
It samples the initial screen, key hover, key selection, rebinding, a
17-pixel scroll, the bottom of the list, Done hover, and Reset Keys.
It checks that Reset Keys restores the binding and Done returns to the
same Options screen. Each sampled Controls frame verifies the dirt
background, three list tiles, five fills, glyphs, and widget sprites
before verifying the paired RGB comparison. Shader packs, antialiasing,
and anisotropic filtering were off.

Fixture `run-m4q0q4bv` at `81b5bb10` matched 96/96 populated frames,
including all 32 Controls frames, with zero differing RGB pixels and zero
Vulkan validation errors.

| Configuration | Exact populated frames | Exact Controls frames |
| --- | ---: | ---: |
| Display lists | 25/25 | 8/8 |
| Display lists with render regions | 25/25 | 8/8 |
| VBOs | 22/22 | 8/8 |
| VBOs with render regions | 24/24 | 8/8 |

The initial production check at `81b5bb10` matched 101/101 populated
frames with zero differing RGB pixels and zero Vulkan validation errors
(`run-qfs9kzjy`).

The production rebuild after the fixture matched 101/102 populated
frames with zero Vulkan validation errors (`run-dj39_l1r`). Sample 1
in display-list mode differed on one splash-text pixel at (732, 83)
on the title screen. OpenGL drew yellow (255, 255, 0) and Vulkan drew
the underlying color (182, 193, 233).
The rerun matched 104/104 populated frames with zero differing RGB pixels
and zero Vulkan validation errors (`run-an2nlv0j`).

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-controls.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-controls.py renderer-port/local/parity/runs/run-m4q0q4bv
python renderer-port/tools/check.py
```
