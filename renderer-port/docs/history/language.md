# In-game Language

Minecraft 26.3's `LanguageSelectScreen` registers a title and search
field, an `ObjectSelectionList`, and footer controls with the options
screen. The list extracts the selected row's outline and interior
before its label, then extracts the separators and scrollbar.

Radiant supplies the 1.8.9 title, language rows, accuracy warning and
buttons to the shared screen content layer after the in-world gradient.
The list uses the legacy gray outline and black interior. Its tiled
bands and edge fades cover rows that extend past the list as it
scrolls, preserving the original visible bounds. Row glyphs retain
Radiant's bidirectional shaping and font selection.

## Same-frame comparisons

The 743×481 fixed-yaw fixture opens Language through in-game Options.
It samples the initial list, scrolls to the selected English row,
selects Hebrew, returns to English and toggles Force Unicode Font,
then hovers Done. It checks the title, warning, row labels, selection,
scrollbar and footer buttons, and compares the screen drawing against
the main OpenGL framebuffer. Shader packs, antialiasing and anisotropic
filtering are off.

Production `check.py` at `cacc13eb` matched 110/110 populated frames
before the fixture (`run-3b6sj05d`) and 106/106 after rebuilding
production classes (`run-27g0y3np`). Both runs covered all four
configurations with zero differing RGB pixels and zero Vulkan
validation errors.

Fixture `run-t85fj084` matched 194/194 populated frames, including 92
with Language visible, with zero differing RGB pixels and zero Vulkan
validation errors.

| Configuration | Exact populated frames | Language visible |
| --- | ---: | ---: |
| Display lists | 47/47 | 23 |
| Display lists with render regions | 46/46 | 22 |
| VBOs | 54/54 | 24 |
| VBOs with render regions | 47/47 | 23 |

Run the fixture from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/language.init.gradle --seconds 5
python renderer-port/local/parity/fixtures/verify-language.py renderer-port/local/parity/runs/run-t85fj084
python renderer-port/tools/check.py
```
