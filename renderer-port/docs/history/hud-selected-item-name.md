# HUD selected item name

Minecraft 26.3 calls `Hud.extractSelectedItemName` after the contextual HUD
bar and experience number. `GuiGraphicsExtractor.textWithBackdrop` submits
the optional backdrop and shadowed text in `GUI before blur`. Radiant uses
that draw order with the 1.8.9 font and no backdrop or automatic rarity tint,
matching the legacy HUD. The font supplies the same four glyph corners to
both backends, including the horizontal offset for italics, and submits
underline and strikethrough quads in glyph order.

The legacy tooltip setting, spectator gate and item highlight timer still
control visibility. The text is centered at 59 GUI units above the bottom,
or 45 when the game mode suppresses the player stats. The existing timer
supplies the fade alpha and the font uses the legacy alpha test.

## Same-frame comparisons

Production `check.py` at `d98e6703` matched 107/107 populated frames across
all four configurations after rebuilding without the fixture
(`run-cbkno8b4`). It reported zero differing RGB pixels and zero Vulkan
validation errors.

The initial production check at `d98e6703` matched 104/105 populated frames
with zero Vulkan validation errors (`run-7p3tjt27`). The VBO render-regions
sample 22 differed by one green level on 37 first-person hand pixels in
columns 608–616 and rows 474–479.

The focused fixture at `d98e6703` matched 604/604 populated frames, including
366 with the name visible, with zero differing RGB pixels and zero Vulkan
validation errors (`run-o69wnxf6`).

| Configuration | Exact frames | Name visible |
| --- | ---: | ---: |
| Display lists | 154/154 | 92 |
| Display lists with render regions | 153/153 | 93 |
| VBOs | 149/149 | 91 |
| VBOs with render regions | 148/148 | 90 |

The fixture injected plain Diamond, an aqua custom name with italics,
bold, underline and strikethrough, and an italic Unicode name. It held the
highlight timer at fixed values to exercise alpha 255, 204, 128, 51 and 25.
The alpha test discarded the name at 25. The fixture also checked expiry,
an empty selection, spectator mode and disabled held-item tooltips.

At 854 × 480 and GUI scale 2, the styled name changed OpenGL pixels in
columns 382–471 and rows 362–381 in survival. Creative moved it down 28
pixels. The plain name and the Unicode name both showed a white foreground
and a dark shadow. The fixture used the default font with shader packs,
antialiasing and anisotropic filtering off.

Run the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/selected-item-name.init.gradle --seconds 5`.
