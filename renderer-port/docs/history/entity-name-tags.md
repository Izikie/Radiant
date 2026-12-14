# Entity name tags

Minecraft 26.3 submits entity labels through `submitNameTag`. The collector turns the billboard
pose, text, background and light coordinates into text feature submissions. Normal text uses the
solid or name-tag phase, depending on opacity. See-through text uses a later phase without depth testing.

At `c68cba0b`, Radiant submits each label as ordered RenderPearl text draws. The shared font capture
supplies the legacy bitmap and Unicode glyphs and formatting geometry. The label uses Radiant's
billboard transform, centering, background color, glyph opacity, lightmap and fog.

The comparison executes the name-tag feature at the label's position in the legacy entity stream.
Radiant draws the ordinary label's background and faint text without testing or writing depth, then
draws the foreground text with depth testing and writes. Keeping that order lets the solid glyphs
cover their faint copies and lets subsequent geometry interact with the glyph depth. The sneaking
label tests depth throughout and enables writes after the background. These are the legacy ordering
and depth adaptations to the 26.3 text feature.

## Same-frame comparisons

Production `check.py` at `c68cba0b` matched 40/40 populated frames (`run-3st84tuo`) and 43/43 after
rebuilding without fixture overrides (`run-qaglo9k4`). Both runs covered all four configurations
with zero differing RGB pixels and zero Vulkan validation errors.

The fixture uses two fixed pigs with formatted labels. A foreground wall progresses from clear to
partly covered to fully covered. Each configuration shows the standing label changing 414 RGB
pixels in every phase. Its depth-tested foreground changes 101, 14 and zero pixels, respectively.
The sneaking label changes 390, 66 and zero pixels.

The foreground probe (`run-5fq2pr_m`) matched all 188 populated frames with zero differing RGB pixels
and zero Vulkan validation errors. The verifier identified both labels' RenderPearl materials in
173 populated frames and independently compared 51 saved RGB pairs. The preceding run
(`run-e6q16izd`) matched 175/175 populated frames, with both labels submitted in 174.

| Terrain configuration | Exact/populated | Both labels submitted | Clear after warmup | Partly covered after warmup | Fully covered after warmup |
| --- | ---: | ---: | ---: | ---: | ---: |
| Display lists | 45/45 | 44 | 7 | 7 | 7 |
| Display lists with render regions | 42/42 | 42 | 7 | 7 | 8 |
| VBOs | 50/50 | 43 | 7 | 7 | 7 |
| VBOs with render regions | 51/51 | 44 | 7 | 8 | 8 |

Run the fixture with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/name-tags.init.gradle --warmup 2 --seconds 2`.
It uses shader packs, antialiasing and anisotropic filtering off.
