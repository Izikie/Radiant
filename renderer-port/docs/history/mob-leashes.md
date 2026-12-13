# Mob leashes

Minecraft 26.3 submits leash state to its solid feature group and draws unculled,
opaque triangle strips with lightmap sampling, fog and depth writes. Radiant's
RenderPearl leash pipeline takes the two 1.8.9 strips in entity order. The legacy
vertex stream supplies the rope curve, attachment offsets and alternating tint.
The draw uses the current lightmap coordinates and the captured camera and fog state.

The initial fixture at `41bd7539` (`run-yhb8bjex`) showed smooth interpolation across
flat OpenGL color bands. On display lists, the clear frame differed on 237 leash
pixels and the occluded frame differed on 171, with a maximum channel error of 37.
At `fcf0cae3`, the flat pipeline copies each triangle's OpenGL last-vertex tint to
its Vulkan first vertex. The strips retain their positions and draw order. The
smooth pipeline handles draws that inherit smooth shading from OpenGL.

The pig-to-fence fixture (`run-nno2r4i_`) matched all 99 populated frames. It draws
the same leash with the view clear and with a stone wall in front of its midpoint.
The OpenGL draw changed pixels near both attachment ends in every frame. The wall
reduced the changes in the measured center band from 62 pixels to zero in each mode.
The visible horizontal extent stayed the same within each mode. An independent RGB
comparison also matched all 27 saved pairs with measured leash coverage. Vulkan
reported zero validation errors. Shader packs, antialiasing and anisotropic
filtering were off.

After rebuilding production classes at `fcf0cae3`, `check.py` passed 109/109
populated frames (`run-o8c3vf47`) with zero differing RGB pixels and zero Vulkan
validation errors across all four configurations.

| Terrain configuration | Exact clear frames | Exact occluded frames | Saved pairs |
| --- | ---: | ---: | ---: |
| Display lists | 12 | 13 | 7 |
| Display lists with render regions | 12 | 12 | 6 |
| VBOs | 12 | 13 | 7 |
| VBOs with render regions | 12 | 13 | 7 |

Run the local fixture with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/mob-leash.init.gradle --warmup 2 --seconds 2`.
`verify-mob-leash.py` in the fixture directory accepts the resulting run directory
and checks the endpoint coverage, wall occlusion and saved RGB pairs.
