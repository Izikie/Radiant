# Overworld sky background

At `dde18013` Vulkan clears to the world fog color and draws the upper sky and lower horizon before terrain. The reference copies the same frame's OpenGL clear, then replays Radiant's sky planes and ordered terrain layers. Every RGB pixel enters the comparison, including frames with only sky. A frame counts as terrain-populated when terrain changes the background color of at least one pixel.

On the RX 7900 XT at 854 × 480, all 117 populated ordinary-route samples and all 110 populated sunset and night pitch-sweep samples matched exactly across display lists and VBOs with regions on and off. The runs reported zero differing pixels and zero Vulkan validation errors. Under `renderer-port/local/parity/runs/`, see `run-01f_vcsq` for the sweep, `run-jy4n3deb` for both display-list results, and `run-q84t5k_s` and `run-nj2el1l1` for the completed VBO runs.

Omitting the Vulkan upper plane produced 3,764,548 differing pixels (`run-dbjb3opv`). Near sea level, a fixture compared the sky before terrain could obscure the lower plane. Omitting the lower plane produced 10,177,803 differing pixels (`run-ss98twud`), and restoring it gave an exact match (`run-l_is9wn_`).

With VBOs and render regions on, the transition fixture installed the 64-pixel stone-brick texture, hid the preview at the menu with zero retained sections, and reopened the same save in a distinct client world. All 40 populated samples matched, with zero differing pixels and zero Vulkan validation errors (`run-92qukdhr`). Twilight gradients, celestial bodies and clouds remain outside this comparison.

## RenderPearl sky pass

Minecraft 26.3's `LevelRenderer` schedules `SkyRenderer` after the main target clear.
`SkyRenderer` opens a RenderPearl pass that loads the color and depth attachments. Its
`SKY` pipeline draws the upper disc, then the celestial features, then the dark disc.
The sky shaders read the position buffer, projection, dynamic transforms and sky fog.

At `2ba62e70`, Radiant opens the sky pass through RenderPearl and uses one RenderPearl
Vulkan pipeline for both background planes. It binds a small vertex buffer with the
original tile triangles and a uniform buffer with the captured OpenGL transform, eye-Z,
color and fog. This preserves the legacy triangle diagonals and fog interpolation.
The pipeline uses Radiant's attachment formats, clip volume and non-writing depth test.
Radiant compiles the sky GLSL through its existing shaderc path and passes the resulting
SPIR-V to RenderPearl's Vulkan pipeline builder.

Twilight, sun, moon and stars issue their existing Vulkan commands on the active sky
pass command buffer between the two background draws. Terrain loads the attachments
in the following main pass. OpenGL continues to present the main window.

Production `check.py` at `2ba62e70` passed 132/132 populated frames in `run-i13n8aer`
across display lists and VBOs with render regions on and off. It reported zero differing
pixels, zero maximum RGB channel error and zero Vulkan validation errors.

