# Entity debug hitboxes

Minecraft 26.3's `EntityHitboxDebugRenderer` emits gizmos that `DrawableGizmoPrimitives` groups
for `GizmoFeatureRenderer`. The feature lowers the line group to a depth-tested, unculled draw.
Radiant supplies the camera-relative vertices from its original white bounding box, red eye-height
box and blue two-block view vector. Each entity submits one ordered group of line segments to
RenderPearl. The comparison replays the same geometry with OpenGL.

Radiant's world gizmos test depth without writing it and draw at the entity's position in the
ordered stream, so intervening entity draws retain their legacy effect on coverage. The line
pipeline uses aliased coverage and captures the current line width, including the two-pixel
width left by block selection. During the spectator outline pass, the same geometry goes into
the existing outline mask with depth testing disabled, before the Sobel and blur chain.

At `78e161d5`, the fallback without the line-rasterization extension uses center-line coverage to
rasterize two pixels along the minor window axis. The [forced fallback sweep](world-rendering-sweep.md#line-rasterization-without-the-extension)
matched 144/144 populated frames across all four configurations, including clear, partially occluded and covered draws.
The VBO spectator mask also matched in all 13 active frames. A separate floor-level case still has
missing white edge pixels in the ordinary world view.

## Same-frame comparisons

At `1d4bc4bc`, production `check.py` matched 47/47 populated frames across all four
configurations (`run-ky0h1san`) and 42/42 after rebuilding without fixture overrides
(`run-mx9ixo2_`). Both production runs had zero differing RGB pixels and zero Vulkan
validation errors. The hitbox fixture (`run-am3okv5a`) matched all 222 populated
frames with zero differing RGB pixels and zero Vulkan validation errors. It recorded a
25-segment RenderPearl submission in 221 populated frames and independently compared 60 saved
OpenGL and Vulkan RGB pairs.

The fixture uses a fixed pig with an angled view vector and alternates one- and two-pixel line
widths in each foreground-wall phase. The changed RGB pixels for the white box, red eye-height
box and blue vector were the same in all four configurations after warmup.

| Line width | Clear | Partly covered | Fully covered |
| --- | --- | --- | --- |
| 1 px | 106 / 25 / 41 | 28 / 8 / 39 | 0 / 0 / 0 |
| 2 px | 172 / 33 / 82 | 48 / 10 / 78 | 0 / 0 / 0 |

The initial fixture (`run-9wu82vwt`) found wider OpenGL lines in the display-list-with-regions
and VBO modes. The matching PNGs showed 86 differing pixels on sample 20 in both modes.
Capturing the active width resolved the differences in the four-mode rerun. Two-pixel gizmos
on devices without `VK_EXT_line_rasterization` still use the one-pixel Vulkan fallback.

The VBO spectator fixture (`run-e5begguw`) matched 22/22 populated frames with zero Vulkan
validation errors. Ten sampled frames had the outline composite active. The trace recorded
the one-pixel gizmo pipeline drawing into the outline mask, and all 11 saved RGB pairs matched.

Run the occlusion fixture with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/entity-hitboxes.init.gradle --warmup 2 --seconds 3`.
The fixture uses shader packs, antialiasing and anisotropic filtering off.
