# HUD vignette

Minecraft 26.3 extracts the vignette in `Hud.extractCameraOverlays` as a full-screen textured
blit. `GuiRenderer` builds and uploads the quad, then draws it over the main target in
`GUI before blur`. Radiant extracts the blit from `GuiIngame.renderVignette` and uses the same
GUI pass after the 3D HUD and the entity outline composite.

Radiant supplies its original per-frame brightness smoothing, cyan world-border source tint,
GUI visibility, texture sampler and alpha cutoff. The pipeline multiplies the destination RGB
by one minus the tinted texture RGB and writes the source alpha. The quad uses the rounded GUI
extent against the exact scaled viewport, matching the OpenGL projection.

The first production comparison (`run-s1aabyxl`) differed by one RGB level on 356 pixels across
the four modes. The fixture (`run-hwtxeisd`) reproduced differences at columns where the texture
filter weights were close to a rounding boundary. The OpenGL texture probe (`run-e4_tvzvl`)
showed the rounding change along the legacy quad diagonal. The GUI blit submits the four corners
in the OpenGL order so the shared RenderPearl indices reproduce that diagonal. The display-list
rerun (`run-th8jswk3`) then matched 123/123 populated frames.

## Same-frame comparisons

Production `check.py` at `d1e499a0` (`run-tweo59c6`) rebuilt without fixture overrides
and matched 109/109 populated frames across the four configurations with zero differing RGB
pixels and zero Vulkan validation errors.

The fixture at `d1e499a0` (`run-hsc0f9m2`) matched all 449 populated frames and all 41 saved
OpenGL and Vulkan RGB pairs at 854 × 480. It ran with shader packs, antialiasing and anisotropic
filtering off. Each phase ran with display lists and VBOs, each with render regions on and off,
and produced zero Vulkan validation errors.

| Fixture phase | Populated samples | Observed result |
| --- | ---: | --- |
| Daylight | 67 | Equal RGB tint decreased as the vignette faded |
| Darkening | 77 | Equal RGB tint increased at the darker light level |
| Border warning | 75 | Source tint was (0, 0.5005, 0.5005), darkening green and blue only |
| HUD hidden | 75 | Zero vignette draws |
| Vignette disabled | 78 | Zero vignette draws |
| Screen open with HUD hidden | 76 | Vignette drew in every sample |

Run the fixture with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/hud-vignette.init.gradle --warmup 1 --seconds 2`.
