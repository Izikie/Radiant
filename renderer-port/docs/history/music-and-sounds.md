# In-game Music & Sounds

Minecraft 26.3's `SoundOptionsScreen` places the master volume first at full
width and the remaining sound sources in paired rows. `OptionsSubScreen`
registers the title, options list, and Done footer in that order. `Screen`
extracts these renderables into the content stratum after the background.
`AbstractSliderButton` extracts the track, handle, and label in that order.

Radiant's `GuiScreenOptionsSounds` follows that extraction order over the
in-world gradient. It supplies the 1.8.9 positions, font, category labels,
and button atlas coordinates. Each slider supplies two atlas halves for the
track and two for the eight-pixel handle. The 1.8.9 screen offers volume
settings for its nine sound categories.

## Same-frame comparisons

Production `check.py` at `63abab0e` matched 106/106 populated frames across
all four configurations before the fixture (`run-_e30re82`) and 105/105
after rebuilding production classes (`run-4c8g9j8r`). Both runs reported
zero differing RGB pixels and zero Vulkan validation errors.

The 743×481 fixed-yaw fixture clicks Music & Sounds in the real Options
screen. It samples the pointer outside the controls and over every slider
and the Done button. The verifier checks the title glyphs, all 38 atlas
halves, and every control label. It checks that the Music handle and label
update from 100% to 50% during a drag. Every changed title and control pixel
must appear over the in-world gradient and match the main OpenGL
framebuffer. The fixture uses default assets with shader packs,
antialiasing, and anisotropic filtering off.

Fixture `run-fvl1cmza` matched 199/199 populated frames, including 113 with
Music & Sounds visible. It reported zero differing RGB pixels and zero
Vulkan validation errors. All four configurations showed the Music slider
at both volumes.

| Configuration | Exact populated frames | Music & Sounds visible |
| --- | ---: | ---: |
| Display lists | 46/46 | 28 |
| Display lists with render regions | 52/52 | 28 |
| VBOs | 50/50 | 31 |
| VBOs with render regions | 51/51 | 26 |

Run the fixture from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/music-and-sounds.init.gradle --seconds 4
python renderer-port/local/parity/fixtures/verify-music-and-sounds.py renderer-port/local/parity/runs/run-fvl1cmza
python renderer-port/tools/check.py
```
