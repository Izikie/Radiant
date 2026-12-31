# Spectator selected-action label

Minecraft 26.3 calls `SpectatorGui.extractAction` after the contextual HUD
bar, in the same position as the selected item name. It chooses the
category prompt for an empty slot or the selected action's name, centers
the text 35 GUI units above the bottom, and extracts it through
`GuiGraphicsExtractor.textWithBackdrop`.

Radiant shares the selected item name's GUI layer and captures the existing
`GuiSpectator.renderSelectedItem` draw. The legacy draw supplies the
formatted text, shadowed glyphs with no backdrop, integer fade alpha and
the cutoff at alpha 3. Vulkan uses the same glyph positions, blend state and
alpha test as OpenGL.

## Same-frame comparisons

The initial production `check.py` at `062e7f53` (`run-ymvuk03s`) matched
94/94 populated frames across all four configurations with zero differing
RGB pixels and zero Vulkan validation errors.

The focused fixture at `062e7f53` (`run-2u8pmy7f`) matched all 214
populated frames, including 169 where the label changed OpenGL RGB pixels.
All four configurations had zero differing RGB pixels and zero Vulkan
validation errors.

| Configuration | Exact populated frames | Label changed reference pixels |
| --- | ---: | ---: |
| Display lists | 53/53 | 42 |
| Display lists with render regions | 53/53 | 42 |
| VBOs | 55/55 | 44 |
| VBOs with render regions | 53/53 | 41 |

Each configuration includes one populated frame before fixture measurements.

The fixture cycles through the root, player, and team prompts, the close
action, and selected player and team names. It includes partially faded
text at automatic GUI scale and scale 1, a near-expiry phase where the
alpha test discards the glyphs, and an expired phase where the menu is
closed. The fixture counts OpenGL RGB changes immediately around the
label draw and checks that the Vulkan frame contains the same pixels.
It uses default assets at 854 × 480 with shader packs, antialiasing and
anisotropic filtering off.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/spectator-action.init.gradle --warmup 1 --seconds 2
python renderer-port/local/parity/fixtures/verify-spectator-action.py renderer-port/local/parity/runs/run-2u8pmy7f
```

Production `check.py` rebuilt without fixture overrides at `062e7f53`
(`run-5zwhq1af`). It matched 94/94 populated frames across all four
configurations with zero differing RGB pixels and zero Vulkan validation
errors.
