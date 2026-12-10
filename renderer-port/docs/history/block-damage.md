# Block damage overlay

At `b6440d4b`, Vulkan draws Radiant's ordered block damage mesh after the selection outline and before particles and weather. The baked model supplies the crack sprite UVs and vertex colors. The pass samples level zero of the shared block atlas, uses Radiant's destination-color/source-color blend and alpha test, and applies the polygon offset before writing depth. Clearing the mesh at the start of each frame removes stale cracks when damage ends.

On the RX 7900 XT at 854 × 480, all 365 populated comparisons in `run-mdc3knxc` matched OpenGL with zero differing RGB pixels and zero Vulkan validation errors. Display lists and VBOs each ran with render regions off and on. A stationary camera selected a quartz slab behind sandstone. The slab progressed through stages 0, 4 and 9, with simultaneous sandstone damage at stages 1 and 6 during the last two phases. The final phase cleared both through `World.sendBlockBreakProgress`.

In the list-regions omission control (`run-flvy429p`), each measured frame differed by 67 pixels at slab stage 0, 1,463 at stage 4 and 9,302 at stage 9. The undamaged baseline and cleared phases both had zero differences.

Removing only the polygon offset in the VBO control (`run-bnaaq5qt`) changed 36,931 pixels while damage was active. Both controls stayed exact during the baseline and cleared phases and reported zero validation errors. After restoring production classes, the ordinary route in `run-hbdtx4c5` matched all 123 populated comparisons with zero validation errors.

To reproduce the fixture in this checkout, run `python renderer-port/tools/terrain_parity.py run --warmup 3 --seconds 3 --init-script renderer-port/local/parity/fixtures/block-damage.init.gradle`. Run `python renderer-port/tools/check.py` afterward to restore production classes.

## RenderPearl block damage

At `5a70240d`, the main world pass draws the captured block damage mesh through a RenderPearl quad pipeline. The
26.3 reference is `LevelRenderer.submitBlockDestroyAnimation`, `SubmitNodeCollection.submitBreakingBlockModel` and
`BlockModelFeatureRenderer.buildGroup`, which queue baked model quads for the crumbling pipeline. Radiant supplies
its existing camera-relative quads, block atlas crack UVs, vertex colors and captured fog and alpha test. RenderPearl
binds the shared atlas and quad indices and uploads the mesh and draw uniforms to transient buffers.

The color blend matches 26.3's crumbling pipeline. Radiant's depth state keeps forward depth, enables depth writes
and applies the legacy slope and constant bias. The existing AMD OpenGL D24 bias correction still applies when the
Vulkan target uses D32. The draw remains after the selection outline and before particles in the main world pass.

Production `check.py` matched 117/117 populated frames in `run-m7ti2_fq`. The block damage fixture matched 366/366
populated frames in `run-82m_u6x6`, including 108 measured frames with active cracks. Both sweeps covered display
lists and VBOs with render regions off and on, with zero differing RGB pixels and zero Vulkan validation errors.
Compared with the undamaged baseline, captures differed by 67 pixels at slab stage 0, 1,463 at slab stage 4 with
sandstone stage 1, and 9,302 at slab stage 9 with sandstone stage 6 in every configuration. After both blocks
cleared, the captured images matched the undamaged baseline exactly in every configuration.

The depth-bias control in `run-_kk6scng` disabled the Vulkan slope and constant offsets. At slab stage 9, it
produced 2,149 differing RGB pixels per measured frame with render regions off, 8,847 with display lists and
render regions on, and 9,250 with VBOs and render regions on. All four configurations differed at every active
crack stage and matched OpenGL during the baseline and cleared phases. The control reported zero validation errors.

The final production rebuild and `check.py` at `5a70240d` matched 102/102 populated frames with zero differing
RGB pixels and zero Vulkan validation errors (`run-n34eti7_`).
