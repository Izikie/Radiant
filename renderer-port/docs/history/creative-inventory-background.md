# Creative inventory background

Minecraft 26.3 advances to the screen-background stratum before calling
`CreativeModeInventoryScreen.extractBackground`. The creative screen
extracts the unselected tabs, the active tab's panel, the scrollbar when
the tab supports scrolling, and the selected tab. Radiant submits these
sprites in that order after the world-screen gradient, through the
existing textured GUI pipeline.

The panel uses the active tab's 1.8.9 texture. Tabs and scrollbar thumbs
use source rectangles from the legacy `tabs.png` atlas, preserving the
original spacing, overlaps, thumb travel, and enabled and disabled
sprites. Tab icons, search text, the inventory player preview, and slot
content remain pending for the Vulkan comparison.

## Same-frame comparisons

The 743×481 fixture at `43c75457` opened the real creative inventory over
the benchmark world. It cycled through Building Blocks with the enabled
thumb three quarters down the track, Search with a query that produced
no results and a disabled thumb, and the Inventory tab with the scrollbar
hidden. It verified the sprite rectangles and submission order and checked
for visible RGB changes in each sprite region.

All 274 populated frames matched, including 120 with the creative
background visible, with zero differing RGB pixels and zero Vulkan
validation errors (`run-w1cyicee`).

| Configuration | Exact populated frames | Enabled | Disabled | Hidden |
| --- | ---: | ---: | ---: | ---: |
| Display lists | 76/76 | 11 | 10 | 9 |
| Display lists with render regions | 73/73 | 10 | 10 | 10 |
| VBOs | 63/63 | 10 | 11 | 9 |
| VBOs with render regions | 62/62 | 9 | 11 | 10 |

Production `check.py` at `43c75457` matched 114/114 populated frames before
the fixture (`run-jyxnd_ec`) and 116/116 after rebuilding production
classes (`run-37u0zs3q`). Both production runs covered all four
configurations with zero differing RGB pixels and zero Vulkan validation
errors.

The runs used default assets with shader packs, antialiasing, and
anisotropic filtering off. Run the fixture and rebuild production classes
from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/creative-inventory-background.init.gradle --seconds 6
python renderer-port/local/parity/fixtures/verify-creative-inventory-background.py renderer-port/local/parity/runs/run-w1cyicee
python renderer-port/tools/check.py
```
