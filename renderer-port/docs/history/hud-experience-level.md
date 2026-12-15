# HUD experience-level number

Minecraft 26.3's `Hud.extractHotbarAndDecorations` calls
`ContextualBar.extractExperienceLevel` after the contextual bar background.
It submits four cardinal black outline draws followed by the green number.
`GuiRenderer.prepareText` expands those draws to glyphs in `GUI before blur`.
Radiant uses the same sequence with the 1.8.9 font geometry, centering, and
vertical offset. The Vulkan GUI renderer uses the same textured glyph
submission path as hotbar item counts. The OpenGL main window continues to
draw the level with its font renderer.

Radiant keeps the 1.8.9 visibility rule. The level is visible above the
experience bar in survival and adventure when it is greater than zero.
A saddled horse selects the jump bar and hides the level even with positive
experience. The default green is `#80FF20`, with the existing OptiFine custom
color hook applied before the text draws.

## Same-frame comparisons

Production `check.py` at `17af6c71` matched 103/103 populated frames
before the fixture (`run-vvp5x9an`) and 108/108 after rebuilding without
it (`run-3x4sc_6a`). Both runs covered all four configurations with
zero differing RGB pixels and zero Vulkan validation errors.

The focused fixture at `17af6c71` matched 611/611 populated frames with
zero differing RGB pixels and zero Vulkan validation errors
(`run-kb2fzzbq`). Levels 7, 123 and 98765 were visible in 228 frames.
The fixture checked that the level stayed hidden at zero, in creative
without a horse, and with a saddled horse in survival and creative. An
unsaddled horse left the experience level visible in adventure.

| Configuration | Exact frames | Level visible |
| --- | ---: | ---: |
| Display lists | 154/154 | 57 |
| Display lists with render regions | 149/149 | 57 |
| VBOs | 153/153 | 57 |
| VBOs with render regions | 155/155 | 57 |

At 854 × 480 and GUI scale 2, the level changed comparison framebuffer
pixels on rows 408–425 in all four configurations. The inclusive columns
were 418–431 for 7, 406–443 for 123 and 394–455 for 98765. Every visible
sample contained both black outline and `#80FF20` fill pixels. The fixture
used the default font and color with shader packs, antialiasing and
anisotropic filtering off.

Run the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/experience-level.init.gradle --seconds 5`.
