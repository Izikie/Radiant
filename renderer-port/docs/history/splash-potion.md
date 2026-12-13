# Splash potion

Minecraft 26.3 registers the splash potion with `ThrownItemRenderer`.
It resolves the stack in the ground display context and submits the baked
item with camera orientation and the entity light coordinates. The item
feature reads each baked quad's tint index and selects the foil render type.

At `5b298eca`, Radiant routes `RenderPotion` through the existing RenderPearl
baked thrown-item submission. Potion damage still selects the 1.8.9 model
and liquid tint. The baked item submission carries the original ground
transform, billboard rotation, lightmap coordinates, tinted liquid and white
bottle. The potion's effect list still controls whether the two animated
glint layers are drawn. The base writes depth and the glint tests for equal
depth with depth writes disabled.

Production `check.py` at `5b298eca` matched 104/104 populated frames
(`run-avomz3ey`) and 108/108 after rebuilding without fixture overrides
(`run-w5xgr_ez`). Both runs covered all four terrain configurations with
zero differing RGB pixels and zero Vulkan validation errors.

## Same-frame comparisons

The fixture holds a splash potion of poison (damage 16452) behind a wall
that goes from absent to low to fully covering the bottle. Its verifier
checks the baked liquid tint (`#4e9331`) and white bottle (`#ffffff`), matches
the comparison draws to executed RenderPearl base and glint draws, and
compares saved RGB image pairs. The glint uses the live clock.

The fixture (`run-eany7_s6`) matched 308/308 populated frames with zero
differing RGB pixels and zero Vulkan validation errors. RenderPearl submitted
the base and both glint layers in 307 of those frames. The verifier
independently compared 80 saved RGB image pairs.

After warmup, the base and each glint layer changed 95 pixels in clear view,
21 behind the low wall and zero behind the high wall in each configuration.

| Terrain configuration | Exact/populated | Potion submitted | Clear after warmup | Partly covered after warmup | Fully covered after warmup |
| --- | ---: | ---: | ---: | ---: | ---: |
| Display lists | 77/77 | 77 | 13 | 13 | 13 |
| Display lists with render regions | 77/77 | 77 | 13 | 13 | 13 |
| VBOs | 77/77 | 77 | 13 | 13 | 13 |
| VBOs with render regions | 77/77 | 76 | 13 | 13 | 13 |

Run `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/splash-potion.init.gradle --warmup 2 --seconds 2`.
The fixture uses all four terrain configurations with shader packs,
antialiasing and anisotropic filtering off.
