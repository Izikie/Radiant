# Mount hearts

Minecraft 26.3's `Hud.extractVehicleHealth` emits a container and any full
or half fill through `GUI_TEXTURED` in `GUI before blur`. Radiant submits
the corresponding regions of the 1.8.9 HUD icon atlas through the existing
textured stats batch. The draw uses up to 30 hearts in rows of ten and
rounds the vehicle's current health up to a half-heart unit.

26.3 positions air above the mount rows and extracts it before the mount
hearts. Radiant uses the armor row to position air. A bubble can cover a
heart on the second or third mount row, so the stats batch keeps Radiant's
painter order and submits the bubbles after the hearts.

## Same-frame comparisons

The fixture supplies a horse to the HUD during the creative benchmark and
drives the underwater predicate and air supply without moving the camera.
It cycles through one row on land, two rows with air over the second row,
and a mount above the 30-heart cap with air over the third row. Each phase
shows full, half and empty hearts. Both underwater phases show full and
popping bubbles. The fixture checks the submitted sprite counts and order
and measures the OpenGL pixels changed by both draws.

All 672 populated frames at `a338bf62` showed mount hearts and matched
with zero RGB differences and zero Vulkan validation errors
(`run-w36uj2m3`). Air bubbles changed 368 of the pixels drawn by the hearts
in the two-row phase and 408 in the three-row phase.

| Configuration | Exact frames | One row | Two rows with bubbles | Three rows with bubbles |
| --- | ---: | ---: | ---: | ---: |
| Display lists | 173/173 | 57 | 56 | 60 |
| Display lists with render regions | 167/167 | 57 | 55 | 55 |
| VBOs | 167/167 | 57 | 55 | 55 |
| VBOs with render regions | 165/165 | 56 | 54 | 55 |

Production `check.py` passed 110/110 populated frames before the fixture
(`run-782ciuob`) and 103/103 after rebuilding without the fixture
(`run-hlf_y35c`). Both runs used `a338bf62` and had zero RGB differences
and zero Vulkan validation errors.

The production comparison and fixture use an 854 × 480 framebuffer with
shader packs, antialiasing and anisotropic filtering off. Run the fixture
with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/mount-hearts.init.gradle --seconds 5`.
