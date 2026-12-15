# Player armor, hearts, hunger and air

Minecraft 26.3 calls `Hud.extractPlayerHealth` after extracting the hotbar.
It submits armor, heart, food and air sprites through the GUI textured
pipeline in `GUI before blur`. Radiant sends the corresponding sprites
from `GuiIngame.renderPlayerStats` to that stratum after the hotbar item
decorations. Radiant's OpenGL and Vulkan paths use the same stat
positions, icon atlas regions and painter order.

Radiant supplies the 1.8.9 health blink, regeneration and low-health
jitter, heart and armor row spacing, hunger jitter and underwater
bubble rules. Air uses the legacy armor-row height and full or popping
bubble sprites. The GUI vertex buffer grows to fit the extracted sprites
when extra health or absorption adds rows.

## Same-frame comparisons

The fixture enables the stats draw in the creative-mode benchmark and
drives the underwater predicate and air supply independently of the
world camera. It records the submitted sprite regions and the number of
pixels the stats changed in the OpenGL reference. Every configuration
showed full, half and empty armor, low poisoned health, damage and healing
flashes, hardcore wither hearts, a hunger half icon, regeneration,
absorption, and full and popping air bubbles.

All 644 populated frames at `9ef18774` showed stats and matched across the
entire frame with zero RGB differences and zero Vulkan validation errors.
The largest state submitted 564 stat sprites and changed 31,068 reference
pixels. It appeared in 96 sampled frames and exercised GUI buffer growth.

| Configuration | Exact frames with visible stats | Damage flash | Healing flash | Popping air | Run |
| --- | ---: | ---: | ---: | ---: | --- |
| Display lists | 151/151 | 6 | 4 | 18 | `run-3k12c68y` |
| Display lists with render regions | 164/164 | 10 | 6 | 18 | `run-v5lkdbiy` |
| VBOs | 161/161 | 11 | 7 | 19 | `run-4o4urc7l` |
| VBOs with render regions | 168/168 | 12 | 7 | 19 | `run-4o4urc7l` |

After rebuilding production classes, `check.py` at `9ef18774` matched
119/119 populated frames across all four configurations (`run-8qc_ivwq`),
with zero RGB differences and zero Vulkan validation errors.

Run the fixture with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/player-stats.init.gradle --seconds 5`.
The comparison uses an 854 × 480 framebuffer with shader packs,
antialiasing and anisotropic filtering off.
