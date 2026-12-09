# Textured quad particles

At `ce99e35e`, Vulkan stages the textured quads from `EffectRenderer.renderParticles` and draws them after the block damage overlay and before precipitation. Each batch retains its OpenGL submission order, texture, and depth-write setting. The pass uses the same lightmap and alpha test, and the block-atlas batches use the shared atlas and mipmap calibration.

All 297 populated frames in `run-kufq06qc` matched the same-frame OpenGL reference with zero RGB differences or Vulkan validation errors. The fixture ran display lists and VBOs with render regions off and on. A stationary camera captured a baseline, five sheet sprites at distinct light levels, four additional overlapping block fragments, and expiry through the normal particle update. The sheet sprites changed 11,645 OpenGL pixels in the fixture area. The fragments changed another 11,549 to 13,934 pixels across the runs. After expiry, the same area matched the baseline in each mode.

Reproduce the fixture in this checkout with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/quad-particles.init.gradle --warmup 3 --seconds 3`. After restoring production classes with `python renderer-port/tools/check.py`, run `run-a0vc8kb4` matched all 118 populated frames with zero validation errors.

### RenderPearl submission

At `35b340b0`, textured quad particle batches use RenderPearl pipelines and indexed draws in the main pass. The path follows 26.3's `QuadParticleFeatureRenderer` by staging quad vertices, selecting a pipeline per batch, and binding the batch texture and shared lightmap. Radiant retains its sheet and atlas batch order before precipitation, the packed lightmap coordinates, and the OpenGL alpha test, source-alpha blending, and depth mask for each batch. The atlas still uses the shared mipmap calibration when the batch requests mipmaps.

The production `check.py` matched 104/104 populated frames in `run-yvhzto55` and 106/106 after restoring the production classes in `run-kkp235rd`. The gradient fixture matched 301/301 populated frames in `run-gb9j37t8`, including 76 measured frames during the sheet and overlap phases. All runs covered display lists and VBOs with render regions off and on, with zero differing RGB pixels and zero Vulkan validation errors.

The fixture drew five sheet sprites and four block-atlas fragments, including overlapping quads with both depth-write settings. One billboard used packed light coordinates `0x00100010` at two corners and `0x00F000F0` at the opposite edge to exercise interpolation within a quad. In each configuration, the sheets changed 11,645 OpenGL pixels in the fixture area, the fragments changed another 11,549 pixels, and expiry restored the baseline. Run the local fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/quad-particles-gradient.init.gradle --warmup 3 --seconds 3`.
