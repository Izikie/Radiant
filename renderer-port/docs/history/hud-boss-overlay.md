# HUD boss health overlay

Minecraft 26.3 calls `Hud.extractBossOverlay` after the hotbar decorations
and effects. `BossHealthOverlay.extractRenderState` opens a GUI stratum and
submits the background, clipped progress sprite and shadowed title in that
order. Radiant appends those draws to `GUI before blur` after the selected
item name. OpenGL draws the overlay at its existing HUD call site and
supplies the same sprites and glyph geometry to the comparison.

Radiant uses the single boss slot and expiry counter from `BossStatus`,
decremented once per eligible HUD render. The legacy `icons.png` background
is blended twice at GUI y=12. The fill uses the legacy truncation of
`health * 183`, which yields a 183-pixel fill at full health over the
182-pixel background. The title is centered at y=2 and keeps its legacy
formatting and shadow. The existing HUD gate governs both backends,
including its allowance for an open screen when the HUD is hidden.

## Same-frame comparisons

Production `check.py` at `1238a73f` matched 101/101 populated frames
across all four configurations (`run-62u9921f`). Rebuilding without
the fixture matched 98/98 (`run-3kt2_gxs`). Both runs reported zero
differing RGB pixels and zero Vulkan validation errors.

The focused fixture at `1238a73f` matched 650/650 populated frames,
including 403 with the overlay visible. It reported zero differing RGB
pixels and zero Vulkan validation errors (`run-jsugks1h`).

| Configuration | Exact frames | Overlay visible |
| --- | ---: | ---: |
| Display lists | 153/153 | 94 |
| Display lists with render regions | 168/168 | 104 |
| VBOs | 165/165 | 101 |
| VBOs with render regions | 164/164 | 104 |

Every configuration exercised 0-, 1-, 91- and 183-pixel fills, plain
and formatted titles, a Unicode title, the final visible frame before
expiry, an expired timer, a missing title and the HUD hidden during
gameplay. At GUI scale 2, OpenGL center-row samples confirmed both
edges of the 91-pixel fill and the first texel of the 1-pixel fill.
Saved OpenGL captures showed a bright foreground and dark shadow for
plain and Unicode titles. The benchmark also sampled 10 visible frames
with the HUD hidden and a screen open. The fixture used the default
assets with shader packs, antialiasing and anisotropic filtering off.

Run the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/boss-health.init.gradle --seconds 5`.
