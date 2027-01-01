# Glowstone outline coverage probes

## Original comparisons

The initial Video Settings production check (`run-ly8j2d9t`) had one differing block gallery pixel in VBO
render regions, with a maximum channel error of 17. The four-configuration rerun matched 106/106 frames (`run-8kqufax6`).
The same block gallery pixel at (479, 254) recurred during the spectator hotbar production check
with display lists and render regions (`run-aj2sj70x`, sample 17). Both runs had OpenGL RGB
(25, 20, 13) and Vulkan RGB (42, 34, 22) at that pixel.
The [staged gallery capture](../block-selection-outline.md#glowstone-corner-coverage)
reproduced the pixel. Vulkan draws the vertical edge and misses the first bottom edge's
fragment even with the outline depth test bypassed. The corner projects within 0.002
pixels of a minor-axis half-pixel boundary.
The title panorama's animated fixture had one block gallery difference at (383, 257)
with display lists and render regions (`run-sm47ehb5`, sample 377).
OpenGL read RGB (32, 31, 20) and Vulkan read RGB (53, 52, 34).
The [odd-size gallery sweep](../block-selection-outline.md#glowstone-corner-coverage)
reproduced the missing blend at the same coordinate.

## Glowstone corner coverage

The diagnostic reads the native OpenGL world framebuffer at the end of world rendering and
the default OpenGL back buffer after the game blit. It also reads the replay before HUD
composition and at presentation, and the Vulkan swapchain image after its final blit.
It keeps the sample immediately before and after the first mismatch. The ordinary gallery camera
sweep matched all 137 staged comparisons across the four configurations in `run-7h4i0z4x`.

At 854 × 480, a display-list render-regions sweep from 18.60° through 20.19° yaw
in 0.01° increments reproduced the historical (479, 254) discrepancy at 18.97° and
18.98° yaw and 4° pitch (`run-ppy9py1p`). The camera was at (0.5, 193, 0.5) and
the crosshair selected glowstone at (-2, 194, 5). Four frames differed by one RGB pixel
each over two visits to those angles. OpenGL read (70, 56, 36) before drawing the outline
and (25, 20, 13) after drawing it. The native world, replay and back buffer kept
(25, 20, 13), while the Vulkan window read (42, 34, 22). Frame 786 matched.
Frames 787 and 788 differed. Their staged PNGs are in
`run/benchmarks/gallery-stages-3596913002537525036/`. The run reported zero Vulkan validation errors.

The fixed fixture uses yaw 18.975° and pitch 4°. In display-list frame 714
(`run-23ge1ye7`), OpenGL read (73, 73, 73) at the same coordinate before the
outline, (44, 44, 44) after the bottom loop and again after the top loop, and
(26, 26, 26) after the vertical edges. The final OpenGL and Vulkan windows
read (26, 26, 26) and (44, 44, 44). The staged PNGs are in
`run/benchmarks/gallery-stages-6967325183068017086/`.
The pixel differed in 7/8 fixed-pose display-list frames, 9/9 display-list render-regions
frames, 7/8 VBO frames, and 5/7 VBO render-regions frames. All four runs reported zero
Vulkan validation errors. VBO frame 737 in `run/benchmarks/gallery-stages-6426149182071311301/`
also reproduced the historical (25, 20, 13) and (42, 34, 22) values.
The local fixture runs with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/block-gallery-fixed.init.gradle`.

The 743 × 481 display-list render-regions sweep (`run-0peyvmm7`) also reproduced
the missing blend at the historical odd-size coordinate (383, 257). At 16.13° yaw
and 4° pitch the crosshair selected the adjacent glowstone block at (-1, 194, 5).
Frame 809 matched. On frames 810 and 811, OpenGL read (90, 88, 58) before
the outline and (32, 32, 21) afterward, and Vulkan read (54, 53, 35).
The native world, replay and OpenGL back buffer agreed. The staged PNGs are in
`run/benchmarks/gallery-stages-3804044782340978669/`. The sweep reported 20
one-pixel mismatches in 280 populated comparisons and zero Vulkan validation errors.

### Isolating the missing fragment

The Vulkan color probe used red for the bottom loop and green for the vertical edges.
In frame 713 at 854 × 480 (`run-zmk5gcoz`), the affected pixel kept only the green blend.
Bypassing the Vulkan outline depth test (`run-arhqoac0`) exposed other occluded pixels and
left the affected pixel green. The odd-size probe (`run-l24qz7v2`) also kept only the green
blend there. The per-edge probes colored only the first and closing bottom edges.
OpenGL showed the first bottom edge from min X to max X at min Z at both affected pixels.
Vulkan missed it in even-size frame 713 (`run-6ga_sk9v`) and odd-size frame 739
(`run-uzfromiz`).
The local per-edge fixtures are `block-gallery-fixed-outline-individual.init.gradle`
and `block-gallery-odd-outline-individual.init.gradle`.

At the even-size pose, the shared corner projects to (479.44213, 224.50111) in bottom-left
window coordinates. At the odd-size pose, OpenGL feedback gives (383.49747, 222.49806)
and the Vulkan transform gives (383.49748, 222.49805) (`run-id9h07cs`). Both poses put
the corner's Y within 0.002 pixels of a half-pixel boundary. Changing the two horizontal
loops to Vulkan line strips reproduced the same gap at both poses (`run-nyy7ckho`,
`run-vvd8y3y4`).

Forcing the existing triangle-expanded lines matched all 35 fixed even-size comparisons
(`run-hw_ne4yl`). The wider even and odd sweeps reported 265 and 312 differing pixels,
respectively (`run-h30lgiyk`, `run-zk33f6t1`). A positive endpoint adjustment near the
half-pixel boundary matched 261/261 even-size comparisons (`run-d0wnwn4j`) and left or
introduced 22 differing pixels at odd size (`run-h9kmpy68`). Adjusting only the minor axis
on both sides of the boundary regressed both sweeps (`run-4jgy5070`, `run-i2pcz0j0`).
Limiting that adjustment to the start of edges whose minor coordinate decreases still
produced 31 differing pixels at odd size and 67 at even size (`run-gph7o4xz`, `run-vqd7xty5`).

After restoring the production classes, `check.py` matched 91/91 populated frames across
all four configurations in `run-e7oz3pfs`, with zero differing RGB pixels and zero Vulkan
validation errors. The fixed gallery poses still expose the coverage gap.
