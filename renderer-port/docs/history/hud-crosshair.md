# 2D HUD crosshair

Minecraft 26.3 extracts the crosshair sprite in its own stratum in
`Hud.extractCrosshair`, after the camera overlays. `GuiRenderer` draws it with
the textured `CROSSHAIR` pipeline in `GUI before blur`. The pipeline uses
`ONE_MINUS_DST_COLOR` and `ONE_MINUS_SRC_COLOR` for RGB and replaces destination
alpha with source alpha. Radiant uses the same pipeline and pass order.

Radiant's `GuiIngame.renderGameOverlay` submits the original 16 × 16 region of
`icons.png` at `(scaledWidth / 2 - 7, scaledHeight / 2 - 7)`, using integer
division for the sprite position and the fractional scaled dimensions for
projection. The shared blit shader discards fragments at or below the active
OpenGL alpha cutoff. The same `showCrosshair()` and HUD visibility checks control
both draws. Radiant allows the crosshair in third person and for spectators
pointing at any entity or an inventory block. Full debug suppresses the 2D
crosshair and either reduced-debug flag restores it. A screen open with the HUD
hidden still enters legacy HUD rendering.

## Same-frame comparisons

The fixture runs with shader packs, antialiasing and anisotropic filtering off
at 854 × 480. It logs Vulkan's GUI draw order and compares OpenGL RGB
immediately before the crosshair with the final comparison framebuffer.
The spectator phases feed controlled hits into the existing visibility check,
including a real chest tile entity for the inventory case.

At `18b3b98d`, the initial production `check.py` (`run-owva1v6j`) matched
105/105 populated frames across all four configurations with zero differing RGB
pixels and zero Vulkan validation errors.

The fixture (`run-_rs9w2cg`) matched 637/637 populated frames, with 419 showing
the crosshair during the named phases. Display lists matched 158/158 frames and
159/159 with render regions. VBOs matched 160/160 frames both with and without
render regions. Vulkan validation reported zero errors. A saved PNG pair with
all three camera overlays and the crosshair matched in each configuration.
The crosshair inverted all 68 covered pixels at GUI scale 2 and all 17 covered
pixels at GUI scale 1.

| Fixture phase | Populated frames | GUI draw order |
| --- | ---: | --- |
| All camera overlays | 46 | Vignette, pumpkin, portal, crosshair |
| GUI scale 1 | 56 | Vignette, pumpkin, portal, crosshair |
| Third person | 53 | Vignette, portal, crosshair |
| Full debug | 52 | Vignette, pumpkin, portal |
| Reduced debug option | 56 | Vignette, pumpkin, portal, crosshair |
| Reduced debug player flag | 52 | Vignette, pumpkin, portal, crosshair |
| Spectator miss | 52 | Vignette, pumpkin, portal |
| Spectator targeting a non-inventory block | 56 | Vignette, pumpkin, portal |
| Spectator targeting a chest | 52 | Vignette, pumpkin, portal, crosshair |
| Spectator targeting an entity | 52 | Vignette, pumpkin, portal, crosshair |
| HUD hidden | 56 | No GUI draws |
| Screen open with HUD hidden | 52 | Vignette, pumpkin, portal, crosshair |

Two additional populated frames occurred while joining.

After the fixture, production `check.py` rebuilt without source overrides at
`18b3b98d` (`run-l6qzhisu`) and matched 113/113 populated frames across all four
configurations with zero differing RGB pixels and zero Vulkan validation errors.

Run the fixture with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/hud-crosshair.init.gradle --warmup 1 --seconds 1`.
