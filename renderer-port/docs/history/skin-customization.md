# In-game Skin Customization

Minecraft 26.3's `SkinCustomizationScreen` builds model-part cycle buttons in
enum order and appends the main-hand option to its `OptionsList`.
`OptionsSubScreen` registers the title, options list, and Done footer in that
order. `Screen` extracts those renderables into the content stratum after
extracting the background.

Radiant's `GuiCustomizeSkin` extracts the existing title and ordered controls
into that content stratum after the in-world gradient. It supplies the 1.8.9
positions, font, and button atlas halves. The options data contains the seven
model-part toggles and the OptiFine Cape control, with Done as the footer. The
legacy options have no main-hand setting on this screen.

## Same-frame comparisons

Production `check.py` at `86dcafc3` matched 100/100 populated frames across all
four configurations after rebuilding production classes (`run-mu5ez6au`). It
reported zero differing RGB pixels and zero Vulkan validation errors. The first
production run (`run-rg1tfmh2`) matched its 67 populated frames but failed because
the display-list configuration produced no comparison samples.

The 743×481 fixed-yaw fixture clicks Skin Customization in the real Options
screen. It samples the pointer outside the buttons and over each of the nine
controls. The verifier checks the title glyphs, the 18 button atlas halves,
the glyphs for every control label, and the highlighted atlas halves. It also
checks that every changed title and control pixel appears over the in-world
gradient and matches the main OpenGL framebuffer. The extended run clicks the
Cape model-part toggle and verifies both label values. Both runs use default
assets with shader packs, antialiasing, and anisotropic filtering off.

The initial fixture (`run-lv53s6zl`) matched 189/189 populated frames across all
four configurations, including 41 with the screen visible. The short capture
window reached the toggled Cape label in one configuration.

Extended fixture `run-3pwzf82i` at `86dcafc3` matched 164/164 populated frames,
including 94 with the screen visible, with zero differing RGB pixels and zero
Vulkan validation errors. Both Cape label values appeared in every configuration.

| Configuration | Exact populated frames | Skin Customization visible |
| --- | ---: | ---: |
| Display lists | 38/38 | 23 |
| Display lists with render regions | 37/37 | 23 |
| VBOs | 44/44 | 23 |
| VBOs with render regions | 45/45 | 25 |

Run the fixture from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/skin-customization-full.init.gradle --seconds 3
python renderer-port/local/parity/fixtures/verify-skin-customization.py renderer-port/local/parity/runs/run-3pwzf82i
python renderer-port/tools/check.py
```
