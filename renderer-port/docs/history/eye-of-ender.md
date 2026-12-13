# Eye of Ender

Minecraft 26.3 registers the Eye of Ender with `ThrownItemRenderer` at scale
1.0 with full-bright block light. The renderer resolves the item in the ground
display context, applies the camera orientation and submits the item with the
entity light coordinates and no overlay.

At `a57b8f85`, Radiant registers the Eye of Ender for the existing RenderPearl
baked thrown-item submission. It uses Radiant's baked eye model, ground
transform, billboard rotation, scale and item blend and depth state. The
existing `EntityEnderEye.getBrightnessForRender` override supplies packed
light `0x00F000F0`. Both backends use block and sky lightmap coordinates
of 240 and 240.

Production `check.py` at `a57b8f85` matched 116/116 populated frames
(`run-uwbffda1`) and 111/111 after rebuilding without fixture overrides
(`run-2w6qmukl`). Both runs covered display lists and VBOs with render
regions on and off, with zero differing RGB pixels and zero Vulkan
validation errors.

## Same-frame comparisons

The fixture (`run-eadq50pw`) held the eye at a fixed position beneath an
opaque ceiling at midnight. The world light at the eye was 0 in both
channels in every phase. The OpenGL comparison draw and the RenderPearl
draw both used 240 and 240 as the lightmap coordinates. The verifier
matched each OpenGL draw to the executed RenderPearl baked item draw and
independently compared 82 saved RGB image pairs.

The fixture matched 316/316 populated frames, including 314 with the eye
submitted. After warmup, the eye changed 148 RGB pixels in clear view,
60 behind the low wall and zero behind the high wall. Display-list sample
38 still showed the clear pixel count immediately after the low wall was
placed. That warmup frame also matched exactly.

| Terrain configuration | Exact/populated | Eye submitted | Clear after warmup | Partly covered after warmup | Fully covered after warmup |
| --- | ---: | ---: | ---: | ---: | ---: |
| Display lists | 80/80 | 79 | 13 | 13 | 13 |
| Display lists with render regions | 79/79 | 79 | 13 | 14 | 13 |
| VBOs | 78/78 | 78 | 13 | 13 | 13 |
| VBOs with render regions | 79/79 | 78 | 13 | 14 | 13 |

Run `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/eye-of-ender.init.gradle --warmup 2 --seconds 2`.
The fixture used all four terrain configurations with shader packs,
antialiasing and anisotropic filtering off and reported zero Vulkan
validation errors.
