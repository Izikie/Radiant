# HUD pumpkin overlay

Minecraft 26.3 extracts the equipment camera overlay in `Hud.extractCameraOverlays`, after
the vignette. It submits a full-screen `GUI_TEXTURED` blit to `GuiRenderer` for the
`GUI before blur` draw range. Radiant extracts the overlay from
`GuiIngame.renderPumpkinOverlay` using the legacy first-person helmet and HUD visibility
checks. The shared GUI renderer prepares and draws the vignette and pumpkin together in
the same pass.

The blit uses Radiant's bound pumpkin texture and sampler, the rounded HUD extent, and the
legacy quad diagonal. The textured pipeline supplies Radiant's source-alpha RGB blend
and replaces the destination alpha. The draw disables depth testing, depth writes and the
legacy alpha cutoff, preserving the texture's partially transparent pixels.

## Same-frame comparisons

The initial production `check.py` at `2919061b` (`run-i7n03qwl`) matched 107/107 populated
frames across all four configurations, with zero differing RGB pixels and zero Vulkan
validation errors.

The fixture at `2919061b` (`run-0x520u3s`) matched 514/514 populated frames, with zero
differing RGB pixels and zero Vulkan validation errors. Display lists matched 124/124 frames
and 126/126 with render regions. VBOs matched 137/137 frames and 127/127 with render regions.
The saved sample 20 OpenGL and Vulkan PNGs also matched in all four configurations with the
overlay drawn.

The fixture kept the player at the same position and changed the helmet, camera perspective,
HUD visibility and vignette setting. It counted Vulkan draws and measured the OpenGL RGB
changes from immediately before the pumpkin draw. All four configurations used an 854 × 480
framebuffer, with shader packs, antialiasing and anisotropic filtering off. All 211 populated
frames with the overlay drew the 256 × 256 texture and changed every pixel on all four edges.
Between 8,527 and 8,832 pixels retained their RGB values in those frames.

| Fixture phase | Populated frames | Pumpkin draws per frame |
| --- | ---: | ---: |
| First person with pumpkin and vignette | 65 | 1 |
| Third person, rear view | 72 | 0 |
| Third person, front view | 72 | 0 |
| Pumpkin removed | 72 | 0 |
| HUD hidden | 77 | 0 |
| First person with pumpkin and vignette disabled | 74 | 1 |
| Screen open with HUD hidden | 72 | 1 |

After the fixture, production `check.py` rebuilt without source overrides at `2919061b`
(`run-i6hd0pna`) and matched 88/88 populated frames across all four configurations with
zero differing RGB pixels and zero Vulkan validation errors.

Run the fixture with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/hud-pumpkin.init.gradle --warmup 1 --seconds 2`.
