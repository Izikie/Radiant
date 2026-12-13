# Large and small fireballs

Minecraft 26.3 extracts the entity's item in the ground display context.
Its thrown-item renderer scales the pose by 3.0 for large fireballs or 0.75
for small fireballs, applies the camera orientation and submits full-bright
item quads through the item feature renderer with no overlay.

At `d7c797dc`, Radiant submits both fireballs to the RenderPearl item feature
renderer in entity draw order. The thrown-item material uses the existing
opaque cutout pipeline and the block atlas. Radiant feeds it the original
fire-charge sprite, billboard pose, upward normal, full-bright lightmap
coordinates and scales of 2.0 and 0.5. The quad spans Y = −0.25 to 0.75 before
scaling, preserving the legacy offset.

The fixture (`run-vm1oxlf6`) matched all 287 populated frames across the four
configurations. The verifier matched each observed OpenGL billboard draw to a
RenderPearl thrown-item submission and compared 74 saved RGB image pairs. The
unobstructed billboards changed 1,948 RGB pixels for the large fireball and 116
for the small one. A low foreground wall reduced that to 1,170 and 32 pixels.
A higher wall fully covered both, so neither draw changed any RGB pixels.

| Terrain configuration | Both clear | Both partly covered | Both fully covered |
| --- | ---: | ---: | ---: |
| Display lists | 23 | 24 | 24 |
| Display lists with render regions | 21 | 24 | 23 |
| VBOs | 24 | 26 | 24 |
| VBOs with render regions | 23 | 23 | 24 |

Production `check.py` at `d7c797dc` matched 100/100 populated frames before the
fixture (`run-g_edlgm1`). The first production rebuild after the fixture
(`run-tsuk_x8z`) matched 100/101 populated frames. In display-list sample 20
during the block gallery, Vulkan's blue channel was one level lower on 1,833
first-person arm pixels. The difference did not recur in the production rerun
(`run-bb55e52v`), which matched 103/103 populated frames. The cause remains
open. All runs used shader packs, antialiasing and anisotropic filtering off
and reported zero Vulkan validation errors.

Run the local fixture with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/fireballs.init.gradle --warmup 2 --seconds 2`.
`verify-fireballs.py` in the fixture directory accepts the resulting run
directory and checks both scales, foreground coverage, pipeline selection and
saved RGB pairs.
