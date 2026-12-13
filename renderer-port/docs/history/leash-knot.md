# Fence leash knot

Minecraft 26.3 scales the knot pose by `(-1, -1, 1)` and submits its textured
model through the entity-model collector with entity light and no overlay.
At `2d5004d7`, Radiant submits the knot through its existing RenderPearl entity
model path at the same point in the draw order as the OpenGL model. The legacy
model supplies the 32×32 texture coordinates and the box starting at Y = −6 in
model units. The 26.3 box starts at Y = −8. Radiant also supplies the current
lightmap, alpha test and disabled face culling.

The pig-to-fence fixture (`run-6t7l213u`) matched all 146 populated frames across
the four configurations. Of those, 145 had measured knot and leash draws. The
fixture traced the RenderPearl opaque model pipeline in all 145 measured frames.
With the knot visible, its reference draw changed 396–415 RGB pixels per frame.
The first foreground wall covered the middle of the leash and left the knot
visible. The second wall hid the entire knot while part of the attached leash
remained visible. The verifier also compared 38 saved RGB pairs. Both the
fixture and production comparisons used shader packs, antialiasing and
anisotropic filtering off and reported zero differing RGB pixels and zero
Vulkan validation errors.

| Terrain configuration | Clear | Leash midpoint occluded | Knot occluded |
| --- | ---: | ---: | ---: |
| Display lists | 11 | 12 | 13 |
| Display lists with render regions | 12 | 12 | 13 |
| VBOs | 12 | 12 | 12 |
| VBOs with render regions | 12 | 12 | 12 |

Production `check.py` at `2d5004d7` matched 102/102 populated frames before the
fixture (`run-mx217g7i`) and 96/96 after rebuilding without the fixture overrides
(`run-gbwiih50`).

Run the local fixture with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/leash-knot.init.gradle --warmup 2 --seconds 2`.
`verify-leash-knot.py` in the fixture directory accepts the resulting run
directory and checks knot visibility, pipeline selection, leash coverage and
saved RGB pairs.
