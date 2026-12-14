# Item hotbar background and selected slot

Minecraft 26.3 extracts the hotbar background and selected-slot sprite in
`Hud.extractItemHotbar`, in the stratum after `Hud.extractCrosshair`.
`GuiRenderer` prepares both as `GUI_TEXTURED` blits in `GUI before blur`.
Radiant extracts the two widgets while `GuiIngame.renderTooltip` has
`widgets.png` bound and queues them after the camera overlays and crosshair
for the Vulkan draw. Both use the shared textured pipeline with source-alpha
blending and the active OpenGL alpha cutoff. The renderer retains each
standalone texture used by the submitted blits, so the pumpkin overlay and
hotbar can share the pipeline while sampling different images in the same frame.

Radiant uses the 182 × 22 background and 24 × 22 highlight regions from
`widgets.png`. The 26.3 highlight is 24 × 23. The positions use Radiant's
integer GUI dimensions, the inventory slot index, and the fractional GUI
dimensions for projection. The OpenGL reference draws both rectangles at
their original point in `renderTooltip`, before the crosshair. The existing
HUD, spectator and camera-player checks govern extraction.

## Same-frame comparisons

Production `check.py` at `473158a7` (`run-pj3z28uq`) matched 116/116
populated frames across display lists and VBOs with render regions on and off.
Vulkan validation reported zero errors.

The fixture uses an 854 × 480 framebuffer with shader packs, antialiasing and
anisotropic filtering off. It records Vulkan blit order and measures the RGB
changes from each rectangle in the OpenGL reference before comparing the
complete frame.

The fixture (`run-a5vhbc1e`) matched 276/276 populated frames, 69 in each
configuration, with zero differing RGB pixels and zero Vulkan validation
errors. Both sprites changed reference pixels in 180 frames. Saved PNG pairs
with all three camera overlays, the crosshair, and both sprites matched in
all four configurations.

| Fixture phase | Populated frames | GUI draw order |
| --- | ---: | --- |
| First slot with camera overlays | 40 | Vignette, pumpkin, portal, crosshair, background, highlight |
| Middle slot at GUI scale 1 | 48 | Vignette, crosshair, background, highlight |
| Last slot with full debug | 44 | Vignette, background, highlight |
| Spectator | 48 | Vignette |
| HUD hidden | 48 | No GUI draws |
| Screen open with HUD hidden | 48 | Vignette, crosshair, background, highlight |

After the fixture, production `check.py` rebuilt without source overrides at
`473158a7` (`run-2w9ukd19`) and matched 109/109 populated frames across all four
configurations with zero differing RGB pixels and zero Vulkan validation errors.

Run the fixture with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/hud-hotbar.init.gradle --warmup 1 --seconds 1`.
