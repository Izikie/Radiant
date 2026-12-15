# F3 world-direction crosshair

Minecraft 26.3's `GameRenderer.render3dHud` calls `DebugCrosshairRenderer` in a dedicated pass after
the hand and screen effects. It loads HUD depth and draws a black outline before the colored axes.
Radiant keeps the dedicated pass and supplies the one-pixel, unlit wire boxes from
`EntityRenderer.renderWorldDirections` in X, Z, Y order. A single RenderPearl line draw applies
the legacy projection and interpolated camera transform. It tests HUD depth with writes disabled
and clears that depth when the crosshair is the first HUD draw.

The existing visibility check combines F3, hidden HUD, the player's reduced-debug flag and the
client's reduced-debug option. Radiant's third-person camera still submits the 3D axes with its
legacy camera offset. The one-pixel aliased Vulkan pipeline uses Bresenham rasterization when
`VK_EXT_line_rasterization` is available. The [forced fallback sweep](world-rendering-sweep.md#line-rasterization-without-the-extension)
matched 442/442 frames with the selection outline suppressed across all four configurations.

## Same-frame comparisons

At `33d61c53`, the fixture (`run-qs0t7sd2`) matched 628/628 populated frames and all 93 saved
OpenGL and Vulkan RGB pairs. Production `check.py` matched 100/100 populated frames after
rebuilding without fixture overrides (`run-a9sxqzfx`). Both runs covered display lists and VBOs
with render regions on and off, with zero differing RGB pixels and zero Vulkan validation errors.

The three first-person poses each produced the same coverage in all four configurations.

| Yaw | Pitch | Populated samples | Red pixels | Green pixels | Blue pixels |
| --- | --- | --- | --- | --- | --- |
| 0° | 0° | 72 | 33 | 12 | 0 |
| 28° | 23° | 74 | 22 | 11 | 11 |
| −35° | 40° | 68 | 20 | 18 | 14 |

The four visibility phases measured 79 frames with F3 off, 83 with the HUD hidden, 80 with the
server's reduced-debug flag and 81 with the client's reduced-debug setting. All 323 frames
omitted the crosshair in both backends. The third-person phase submitted 36 line segments in
79 populated frames. At the tested distance those segments changed zero RGB pixels.

The initial fixture (`run-stgc493u`) found matching coverage in the three first-person poses.
The shared gizmo shader applied world light, producing channel value 250 on the axes where
OpenGL produced 255. The crosshair now uses the vertex-color fragment shader, which preserves
the supplied RGB values.

Run the fixture with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/debug-crosshair.init.gradle --warmup 1 --seconds 2`.
The fixture uses shader packs, antialiasing and anisotropic filtering off.
