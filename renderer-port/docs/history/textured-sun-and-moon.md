# Textured sun and moon

At `c59f5405`, Vulkan draws the sun and moon after twilight and before the lower horizon. Both backends consume the same textured quads, including Radiant's moon-phase coordinates. Vulkan uses the bound texture, the celestial transform and the rain-dependent color with source-alpha additive blending.

On the RX 7900 XT at 854 × 480, all 191 samples of the rotating-camera fixture matched across display lists and VBOs with regions on and off. Each mode sampled the noon sun and all eight midnight moon phases, alternating clear sky and 0.375 rain strength. The camera then lowered to include terrain. Omitting the Vulkan bodies changed 526,811 pixels during the sun segment and 233,855 during the moon segment, with differences in every phase. The ordinary production route matched all 175 samples, including 127 with visible terrain.

A VBO render-regions run replaced both textures during a resource reload with asymmetric RGBA images using linear filtering and clamped edges. The fixture verified the 32-pixel sun and its filter after reload. All 47 samples matched. All nine positive runs reported zero differing pixels and zero Vulkan validation errors.

Local logs under `renderer-port/local/parity/runs/` are `run-6nxf5143` (celestial fixture), `run-ohwu3shw` (omission control), `run-4r1y_rh7` (ordinary route) and `run-1ge17_fz` (resource reload). Repeat the celestial fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/celestial.init.gradle --seconds 6`.

## RenderPearl celestial pipeline

In 26.3, `SkyRenderer.renderSun` and `renderMoon` submit indexed position-texture
quads through the shared `CELESTIAL` pipeline on the sky pass. They bind the
celestial atlas and supply the transform and rain-dependent color as dynamic
uniforms. The moon selects its quad by phase.

At `2a6b11cc`, Radiant binds the captured projection-model-view matrix and
rain color as uniforms, with the captured positions and moon-phase UVs in a
transient vertex buffer. The shared index buffer uses the OpenGL quad diagonal.
RenderPearl uploads the two OpenGL textures before the draw pass, binds their
captured filter and wrap modes, and uses the source-alpha additive RGB blend.

Production `check.py` passed 113/113 populated frames in `run-f_f7ju34` with zero
differing pixels, zero maximum RGB channel error and zero Vulkan validation errors.
The fixture at `renderer-port/local/parity/fixtures/celestial-renderpearl.init.gradle`
passed 272/272 populated frames in `run-c9oleoqq` across display lists and VBOs
with render regions on and off. It reported zero differing pixels and zero
Vulkan validation errors. OpenGL readbacks around each celestial draw confirmed
11,308 to 31,177 pixels attributable to the sun or moon in the final comparison
for 253 samples. Every configuration showed the sun in clear weather and at
0.375 rain strength, and the moon in all eight phases.

After removing the fixture overrides, production `check.py` passed 118/118
populated frames in `run-rwz7ajw1` with zero differing pixels, zero maximum
RGB channel error and zero Vulkan validation errors.

