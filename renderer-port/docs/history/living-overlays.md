# Living-entity damage tint and model layers

At `d56f4722`, living-entity model draws carry the current model tint and the OpenGL texture environment's damage or color-multiplier overlay. Vulkan applies the overlay between the base texture and the lightmap, preserves the legacy alpha test, and submits standard textured model layers in entity order.

All 297 populated frames in `run-3yucgtat` matched same-frame OpenGL with zero differing RGB pixels and zero Vulkan validation errors across display lists and VBOs with render regions off and on. The fixture added saddles to three pigs, exposed cyan wool on a sheep, rendered all four entities hurt, cleared the hurt state, and removed the entities. The paired captures exercised texture cutouts, per-layer color, and the wool layer's damage overlay.

Reproduce the fixture in this checkout with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/living-overlays.init.gradle --warmup 2 --seconds 2`.

The production rebuild from `python renderer-port/tools/check.py` matched all 113 populated frames in `run-r2py6y0u` with zero differing RGB pixels and zero Vulkan validation errors.

### Additive eyes and charged-mob layers

At `e7b0c03f`, Vulkan carries the OpenGL texture matrix and depth-write state into additive living layers. The fixture
shows spider eyes in sunlight and under a roof, partially occluded invisible Enderman eyes, a powered creeper and an
armored Wither. The initial spider and creeper run (`run-1lox718f`) matched 200 populated frames. The expanded fixture
(`run-9s7fqgkx`) matched 195 populated frames with zero differing RGB pixels across display lists and VBOs with render
regions off and on. The production check (`run-etq1bzbo`) matched all 120 populated frames with zero differing pixels
and zero Vulkan validation errors.

Reproduce the expanded fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/living-emissive.init.gradle --warmup 2 --seconds 2`.

### Enchanted armor glint

At `2f41626f`, Vulkan draws both glint passes with the captured texture transform, depth equality, and depth writes
disabled. A zombie wore all four pieces of diamond armor with and without enchantment beside a terrain occluder.
The fixture (`run-zl0fvldw`) matched 195 populated frames with zero differing RGB pixels across display lists and VBOs
with render regions off and on. The production check (`run-tuq19q0t`) matched all 117 populated frames with zero
differing pixels and zero Vulkan validation errors.

Reproduce the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/armor-glint.init.gradle --warmup 2 --seconds 2`.

### Next-session checks

Port the Ender Dragon's base model and depth-equal eyes. Its hurt and death rendering, death rays, and crystal healing
beam also need parity.
