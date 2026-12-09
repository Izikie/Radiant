# Standing and wall banners

At `d12d3637`, Vulkan submits the standing and wall models with the composed banner texture and cloth pose from the
OpenGL draw. The wall banner omits the stand.

The fixture (`run-ymman1vh`) matched all 73 populated frames across the four configurations. The display-list captures
in `run/benchmarks/terrain-pair-4778199494974639273` show both cloth poses changing over successive frames. The
production rebuild and check (`run-hqakjuu7`) matched all 120 populated frames with zero differing pixels and zero
Vulkan validation errors.

Reproduce the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/banners.init.gradle --warmup 2 --seconds 4`.

## RenderPearl submission

At `56064721`, standing and wall banners submit through the shared RenderPearl block-entity model pipeline.
Minecraft 26.3's `BannerRenderer` extracts attachment, transform, animation phase, and patterns. It submits
the support model and animated flag as solid models, then submits the base dye and up to 16 pattern sprites
in increasing order with translucent blending and depth writes disabled.

Radiant supplies the 1.8.9 geometry, pose, lightmap, and composed texture to the opaque model pipeline.
`LayeredColorMaskTexture` applies the legacy map-color tint and alpha composition over the banner base
before uploading the texture. The standing model includes the pole. The wall model uses the wall offset and
omits the pole.

Production `check.py` matched 113/113 populated frames (`run-l_whaz54`) and 96/96 after rebuilding without
the fixture overrides (`run-nynanbl1`). The banner fixture with `--seconds 16` matched 213/213 populated
frames (`run-527y31hj`). In each configuration, 23 saved pairs show both patterned banners and changing
cloth poses. All three runs covered display lists and VBOs with render regions on and off.

The initial four-second fixture (`run-dfa4wuau`) matched 74/75 populated frames. At VBO sample 22,
135 pixels on the standing banner's cloth were one green level higher in Vulkan. The denser VBO runs
matched 119/119 frames on RenderPearl (`run-c5hi_w7_`) and 110/110 on the previous native path
(`run-44_zydcb`). The cause remains open. All runs reported zero Vulkan validation errors.
