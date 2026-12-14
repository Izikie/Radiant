# Lightning bolt

Minecraft 26.3's `LightningBoltRenderer` extracts the bolt seed and submits
position-color quads through `submitCustomGeometry` with the lightning render
type. The pipeline uses source-alpha additive blending and writes depth.

At `9940b1dd`, Radiant submits one indexed quad draw per bolt to RenderPearl.
The geometry comes from the existing 1.8.9 generator, which supplies the
seeded trunk and branches, layer radii, camera-relative offset and packed
vertex colors to both backends. Each strip becomes four quads with the
original winding and triangle diagonal. The draw uses the inherited lightmap
coordinates, fog, alpha test and culling, with depth testing and writes enabled.

The comparison keeps lightning in Radiant's weather-entity order and retains
the generator's quad order. This preserves which additive fragments pass the
depth test against terrain and earlier bolt layers. Minecraft 26.3's lightning
render type sorts on upload and can use its order-independent transparency
pipeline.

## Same-frame comparisons

Production `check.py` at `9940b1dd` matched 46/46 populated frames
(`run-i4ad1a5i`) and 43/43 after rebuilding without fixture overrides
(`run-bb_8fa9h`). Both runs covered all four terrain configurations with
zero differing RGB pixels and zero Vulkan validation errors.

The fixture holds a daylight bolt with seed `681889` at a fixed position and
raises a foreground stone-brick wall between phases. The verifier matches
the OpenGL comparison draw to one executed RenderPearl draw containing
224 quads per sample. After warmup the bolt changes 6,228 RGB pixels in
clear view, 5,144 behind the low wall and zero behind the high wall in each
configuration.

The fixture (`run-dm_boc3y`) matched 178/178 populated frames with the bolt
submitted in every frame, zero differing RGB pixels and zero Vulkan
validation errors. The verifier independently compared 48 saved RGB pairs.

| Terrain configuration | Exact/populated | Clear after warmup | Partly covered after warmup | Fully covered after warmup |
| --- | ---: | ---: | ---: | ---: |
| Display lists | 46/46 | 8 | 8 | 7 |
| Display lists with render regions | 44/44 | 7 | 7 | 7 |
| VBOs | 44/44 | 7 | 7 | 7 |
| VBOs with render regions | 44/44 | 8 | 7 | 7 |

Run the fixture with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/lightning.init.gradle --warmup 2 --seconds 2`.
It uses shader packs, antialiasing and anisotropic filtering off.
