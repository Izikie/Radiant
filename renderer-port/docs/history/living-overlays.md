# Living-entity damage tint and model layers

At `d56f4722`, living-entity model draws carry the current model tint and the OpenGL texture environment's damage or color-multiplier overlay. Vulkan applies the overlay between the base texture and the lightmap, preserves the legacy alpha test, and submits standard textured model layers in entity order.

All 297 populated frames in `run-3yucgtat` matched same-frame OpenGL with zero differing RGB pixels and zero Vulkan validation errors across display lists and VBOs with render regions off and on. The fixture added saddles to three pigs, exposed cyan wool on a sheep, rendered all four entities hurt, cleared the hurt state, and removed the entities. The paired captures exercised texture cutouts, per-layer color, and the wool layer's damage overlay.

Reproduce the fixture in this checkout with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/living-overlays.init.gradle --warmup 2 --seconds 2`.

The production rebuild from `python renderer-port/tools/check.py` matched all 113 populated frames in `run-r2py6y0u` with zero differing RGB pixels and zero Vulkan validation errors.

### Next-session checks

Port additive eye and charged-mob layers. Compare full-bright eyes in shadow, the animated aura texture transform, and layer depth and blend behavior. Armor glint and specialized geometry also need parity.
