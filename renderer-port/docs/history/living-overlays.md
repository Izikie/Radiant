# Living-entity damage tint and model layers

**Current state.** RenderPearl draws opaque and additive living layers, enchanted armor glint and the slime shell. The slime shell at
`8137ae2b` matched OpenGL in all four terrain configurations, including during damage tint and recovery.

Open: a one-off 54-pixel red-channel difference on a pig in `vbo-regions` has no identified cause. The dragon work
under "Next-session checks" and the native dragon eyes noted below are superseded by the
[Ender Dragon history](ender-dragon.md).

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

### RenderPearl opaque model layers

At `9cef792a`, standard opaque textured living-model layers use the RenderPearl cutout pipelines shared with base
living models. In 26.3, `RenderLayer.renderColoredCutoutModel` submits `entityCutout` with lightmap, overlay and tint to
`ModelFeatureRenderer`. Radiant feeds the existing pipelines the captured pose, texture, culling, alpha test, lighting,
tint and overlay in legacy entity order.

Production `check.py` matched 42/42 populated frames in `run-barol0x3` and 46/46 after restoring production classes
in `run-eo4vgd1z`. The `living-overlays` rerun matched 105/105 populated frames in `run-gn75429o`. All three runs
reported zero differing RGB pixels and zero Vulkan validation errors across display lists and VBOs with render
regions off and on. Fixture captures showed three pig saddles and cyan sheep wool, with nine samples in the layers
phase and eight in the hurt phase.

The initial fixture run (`run-6kpc7yf7`) differed by one red-channel level on 54 pixels along a pig in the first hurt
warmup sample in `vbo-regions`. The native-layer control (`run-xwwbnjeb`, `vbo-regions`, 26/26 exact) and the
RenderPearl rerun did not reproduce the difference. Its cause remains open.

### RenderPearl additive eyes and charged-mob layers

At `2412ec76`, RenderPearl draws the additive living-model layers with a less-or-equal depth test. In 26.3,
`EyesLayer` and `EnergySwirlLayer` submit order-1 model nodes. The `eyes` render type uses an emissive shader,
translucent blending and disabled depth writes. The `energySwirl` render type uses additive blending and an animated
texture transform.

Radiant feeds the existing RenderPearl model submission the legacy one-plus-one blend, captured alpha test, lightmap,
fog, tint and texture-matrix UVs. Separate pipelines honor the depth-write mask captured from each draw, including
invisible Enderman eyes. The dragon's depth-equal eye draw still uses the native model pipeline.

The `living-emissive` fixture (`run-igyq86ks`) matched 68/68 populated frames, with 17 per terrain configuration.
Each configuration captured two spiders' eyes, partially occluded invisible Enderman eyes, a charged Creeper and
an armored Wither. The logs contain 16 populated samples in the eyes phase and 20 in the charged phase.
Production `check.py` matched 44/44 populated frames in `run-i5zygalj`. Both runs reported zero differing RGB pixels
and zero Vulkan validation errors across display lists and VBOs with render regions off and on.

The first production rerun after the fixture (`run-swdyiwm8`) matched 44/45 populated frames. At `list` sample 7,
the block gallery differed at pixel (479, 254), next to the glowstone stack. OpenGL returned RGB (25, 20, 13) and
Vulkan returned RGB (42, 34, 22). The sample contains no additive mob layers. The next production run
(`run-nx8tezk_`) matched 57/57 populated frames with zero differing RGB pixels and zero Vulkan validation errors.
The block-gallery difference did not recur.

### RenderPearl enchanted armor glint

At `e8cacc38`, the two armor glint model draws use the RenderPearl pipeline and the shared model vertex and uniform
bindings. In 26.3, `EquipmentLayerRenderer` submits ordered models to `ModelFeatureRenderer`. Its
`armorCutoutNoCullGlint` render type samples glint in the armor shader, while `trimmedArmorGlint` submits a separate
model using the unculled `GLINT` pipeline with depth equality and disabled depth writes.

Radiant uses the separate glint draw for its 1.8.9 armor. The two captured texture transforms, legacy tint, alpha test,
lightmap, fog and source-color additive blend reproduce the animated overlay over existing armor depth.

Production `check.py` (`run-5vetzsca`) matched 43/43 populated frames. The `armor-glint` fixture (`run-dzqc5aid`)
matched 190/190 populated frames, including 48 in the enchanted phase. Paired captures show the glint on the zombie's
diamond armor beside the terrain occluder in all four configurations. Both runs reported zero differing RGB pixels
and zero Vulkan validation errors across display lists and VBOs with render regions off and on.

### RenderPearl slime shell

At `8137ae2b`, Radiant submits the slime shell through RenderPearl. In 26.3, `SlimeOuterLayer` submits an order-1
`entityTranslucent` model with lightmap and overlay to the translucent model phase. That render type enables
sort-on-upload and offers order-independent transparency pipelines. Radiant keeps the captured model-part order
and alpha test, uses `SRC_ALPHA` and `ONE_MINUS_SRC_ALPHA` for color and alpha, enables LEQUAL depth testing and
depth writes, and disables culling. It shares this pipeline with the guardian apparition.

Production `check.py` matched 105/105 populated frames in `run-2rw69lac` and 111/111 in `run-y4mn_kxw` after
rebuilding without fixture overrides. The `slime-gel` fixture matched 288/288 in `run-2qhm6r0m`, including 145 with
the shells enabled. Toggling the shells changed 60,436 to 60,478 RGB pixels in paired captures. The fixture exercised
damage tint and recovery. All three runs reported zero differing RGB pixels and zero Vulkan validation errors
across display lists and VBOs with render regions off and on.

Reproduce with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/slime-gel.init.gradle --warmup 2 --seconds 2`.
