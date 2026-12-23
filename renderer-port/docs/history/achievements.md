# In-game Achievements

Minecraft 26.3's `AdvancementsScreen` extracts the scrollable tab contents,
window and hover UI in successive GUI strata. Radiant supplies the 1.8.9
achievement coordinates, unlock states, cave tiles, arrows, frames, item
models and labels. The legacy window artwork covers the edges of the tree,
and the Done button retains its position in the footer.

In OpenGL the cave tiles write depth before the connectors and nodes.
Vulkan uses the tile bounds as the tree's scissor and removes the clip
before drawing the window and footer. The flattened block models receive
ambient light.
The enchanted golden apple's glint can draw through transparent icon
texels because the tiles already wrote depth there. Each glint draw uses
an atlas slot and blends into the GUI target in legacy order, so the tiles
and icon are both included in the blend. The legacy title draws after
tooltips.

## Same-frame comparisons

The 743×481 fixed-yaw fixture opens Achievements from the pause menu,
holds the stats-ready callback to sample the loading screen, and then
unlocks Taking Inventory. The fixture samples the title, unlocked and
locked tooltips, the Done hover state and the tree at all five zoom
levels. It also compares each sampled screen with the main OpenGL
framebuffer. Shader packs, antialiasing and anisotropic filtering are off.

Fixture `run-k6jns_eo` at `31c1ea4c` matched 182/182 populated frames,
including 128 with Achievements visible, with zero differing RGB pixels
and zero Vulkan validation errors.

Production `check.py` at `31c1ea4c` rebuilt the client after the fixture
and matched 98/98 populated frames across all four configurations with
zero differing RGB pixels and zero Vulkan validation errors
(`run-moax6fw1`).

| Configuration | Exact populated frames | Achievements visible |
| --- | ---: | ---: |
| Display lists | 47/47 | 32 |
| Display lists with render regions | 45/45 | 32 |
| VBOs | 45/45 | 32 |
| VBOs with render regions | 45/45 | 32 |

Run the fixture from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/achievements.init.gradle --seconds 6
python renderer-port/local/parity/fixtures/verify-achievements.py renderer-port/local/parity/runs/run-k6jns_eo
python renderer-port/tools/check.py
```
