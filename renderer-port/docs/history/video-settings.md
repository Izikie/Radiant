# In-game Video Settings

Minecraft 26.3's `VideoSettingsScreen` builds on `OptionsSubScreen`. It
registers a title in the header, adds display, quality and preference
controls to the options list, and inherits the Done button in the footer.
`Screen` extracts the background, the registered renderables, and then the
deferred tooltip. Slider tracks and handles are separate sprites followed
by the value text.

Radiant supplies its 1.8.9 two-column layout, title, version labels,
OptiFine submenu buttons and Done button to the screen content layer over
the in-world gradient. The sliders submit the legacy widget-atlas pieces
through the same extraction used by the other option screens. The delayed
OptiFine tooltip submits its solid translucent rectangle and glyphs to the
deferred tooltip layer, using the blend and alpha-test state of the OpenGL fill.

## Same-frame comparisons

Production `check.py` at `b7d6968a` matched 104/104 populated frames before
the fixture (`run-_y46jrw_`) and 103/103 after rebuilding production
classes (`run-sh7xts79`). Both runs had zero differing RGB pixels and zero
Vulkan validation errors across all four configurations.

The 743×481 fixed-yaw fixture opens Video Settings through the in-game
Options button. It samples the initial layout, drags the brightness slider
to 50%, hovers Done, and holds the pointer over Graphics until its tooltip
appears. The verifier checks the title and version glyphs, control sprites,
slider handles, Done glyphs and hover sprite, and tooltip fill and glyphs.
It checks that each group changes pixels over the in-world gradient and
matches the same-frame main OpenGL framebuffer. The fixture uses default
assets with shader packs, antialiasing, and anisotropic filtering off.

Fixture `run-qztcadvd` matched 222/222 populated frames with zero differing
RGB pixels and zero Vulkan validation errors. Video Settings was visible
in 122 populated frames, including 90 with the Graphics tooltip.

| Configuration | Exact populated frames | Video Settings visible | Tooltip visible |
| --- | ---: | ---: | ---: |
| Display lists | 52/52 | 29 | 21 |
| Display lists with render regions | 61/61 | 32 | 24 |
| VBOs | 54/54 | 29 | 21 |
| VBOs with render regions | 55/55 | 32 | 24 |

Run the fixture from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/video-settings.init.gradle --seconds 5
python renderer-port/local/parity/fixtures/verify-video-settings.py renderer-port/local/parity/runs/run-qztcadvd
python renderer-port/tools/check.py
```
