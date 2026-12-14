# HUD portal overlay

Minecraft 26.3 extracts the portal overlay in `Hud.extractPortalOverlay`, after
the other camera overlays. The extractor applies a fourth-power fade and blits the
portal particle sprite with `GUI_TEXTURED`. Radiant submits the corresponding
full-screen blit from `GuiIngame.renderPortal` to the shared `GUI before blur` range.
The vignette, pumpkin and portal blits draw in that order when all three are present.

Radiant uses the legacy interpolated portal intensity, sprite UVs and quad diagonal.
The GUI vertices carry fractional alpha at float precision to match the OpenGL color.
The GUI shader samples level zero of the live block atlas, so the overlay follows the
same animation as the OpenGL draw. The existing GUI blend applies source alpha to RGB
and replaces destination alpha. The legacy HUD and nausea checks control whether the
draw is submitted.

## Same-frame comparisons

The initial production `check.py` at `6026bcc8` (`run-emwq9vot`) matched 106/106
populated frames across all four configurations with zero differing RGB pixels and
zero Vulkan validation errors.

The portal fixture at `6026bcc8` (`run-raz8924v`) matched 580/580 populated frames
with zero differing RGB pixels and zero Vulkan validation errors. Display lists
matched 144/144 frames both with and without render regions. VBOs matched 149/149
frames and 143/143 with render regions. A saved fade PNG pair matched in each
configuration. The fixture used an 854 × 480 framebuffer with shader packs,
antialiasing and anisotropic filtering off.

The comparison logged Vulkan draw order and counted OpenGL RGB changes from
immediately before the portal draw. The portal changed all 409,920 pixels on each
of its 355 populated frames. The fade phase sampled interpolated alpha from
0.20000003 through 0.945139. Three additional populated frames occurred before
the fixture phases started.

| Fixture phase | Populated frames | GUI draw order |
| --- | ---: | --- |
| Portal fade in and out | 65 | Vignette, pumpkin, portal |
| Full portal intensity | 72 | Vignette, pumpkin, portal |
| Pumpkin removed | 72 | Vignette, portal |
| Vignette disabled | 71 | Pumpkin, portal |
| Zero portal intensity | 74 | Vignette, pumpkin |
| Nausea active with full portal intensity | 74 | Vignette, pumpkin |
| HUD hidden | 74 | No GUI draws |
| Screen open with HUD hidden | 75 | Vignette, pumpkin, portal |

After the fixture, production `check.py` rebuilt without source overrides at
`6026bcc8` (`run-e1b55sts`) and matched 95/95 populated frames across all four
configurations with zero differing RGB pixels and zero Vulkan validation errors.

Run the fixture with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/hud-portal.init.gradle --warmup 1 --seconds 2`.
