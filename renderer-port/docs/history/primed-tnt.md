# Primed TNT

I followed Minecraft 26.3's `TntRenderer`, which uses `TntMinecartRenderer.submitWhiteSolidBlock`
to submit its model and overlay coordinates to the block-model feature. I reused Radiant's Vulkan
block-model submission for both TNT renderers. Primed TNT submits the baked atlas quads with
the original entity brightness, lightmap coordinates, pose and fuse swell.

Radiant 1.8.9 draws the flash over the textured model with texturing and lighting disabled,
source-alpha and destination-alpha blend factors, and polygon offset `(-3, -3)`. I kept that
second draw in the same block-model feature, captured its OpenGL transform and applied the same depth bias.
The flash pipeline uses alpha 1 from the baked color array, which takes precedence over the
fuse-dependent current color in `RenderTNTPrimed`. On the AMD D32 Vulkan path, I applied the
constant offset in D24 steps as in the existing block damage pipeline.

I used the ignored `primed-tnt.init.gradle` fixture to render TNT at fuses 80, 75, 3 and 8.
The four models cover flashing and steady TNT at normal size and during the final swell.
The fixture measured RGB pixels changed by the OpenGL base model and flash draws for the same
frames used in the comparison. Shader packs, antialiasing and anisotropic filtering were off.

At `2953da29`, I measured 58/58 exact populated frames in `run-xa9iwy7r`, with zero differing RGB
pixels and zero Vulkan validation errors.

| Terrain configuration | Exact/populated frames | Frames showing all four models and both flashes |
| --- | ---: | ---: |
| Display lists | 15/15 | 15 |
| Display lists with render regions | 15/15 | 14 |
| VBOs | 14/14 | 14 |
| VBOs with render regions | 14/14 | 14 |

The first populated display-list sample with render regions drew 18 of the 36 fixture quads.
In fully covered samples, each base model changed 1,764–2,556 pixels and each flash changed
1,881–2,556 pixels. All 31 saved RGB pairs from these samples also matched in a separate PNG comparison.

I ran `python renderer-port/tools/check.py` at `2953da29` before installing the fixture and again
after rebuilding the production sources. Both runs passed 113/113 populated frames across the four
configurations, with zero differing pixels, zero maximum RGB channel error and zero Vulkan validation
errors. The production logs are in `run-34pgow8p` and `run-th31who2`.

Reproduce the fixture with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/primed-tnt.init.gradle --warmup 2 --seconds 4`.

## RenderPearl block-model submission

At `96e1610f`, the textured base and untextured flash use RenderPearl pipelines and
the ordered block-model submissions. Minecraft 26.3 supplies flash overlay coordinates
to a single block-model submission. Radiant retains the additional flash draw in the
same feature so it can use the original source-alpha and destination-alpha blend factors
and write depth with polygon offset `(-3, -3)`. The AMD D32 path retains the D24 equivalent
of the constant bias in the fragment shader and sets the slope bias in the pipeline.

Production `check.py` passed 106/106 populated frames in `run-myry156u` and 102/102 after
rebuilding the production classes in `run-wb_w7u20`. The primed TNT fixture passed 58/58
in `run-lpdrnct0`. All runs reported zero differing RGB pixels and zero Vulkan validation
errors across all four terrain configurations.

| Terrain configuration | Exact/populated frames | Frames showing all four models and both flashes |
| --- | ---: | ---: |
| Display lists | 14/14 | 14 |
| Display lists with render regions | 15/15 | 14 |
| VBOs | 15/15 | 14 |
| VBOs with render regions | 14/14 | 14 |

In fully covered frames, each base model changed 1,764–2,556 OpenGL RGB pixels and
each flash changed 1,881–2,556 pixels. All 30 saved PNG pairs from those frames also
matched in a separate RGB comparison.
