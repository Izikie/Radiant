# End portal surface

**Current state.** At `a559d721`, Vulkan matches same-frame Radiant OpenGL for the End portal: 342/342 populated frames
across display lists and VBOs with render regions on and off, all 16 layers, both camera poses, and fixed and advancing
scroll phases, with zero differing pixels and zero Vulkan validation errors (`run-fob6n2d1`).

- Vulkan captures the eye plane and texture matrix for each legacy layer, interpolates projective texture coordinates,
  and submits the alpha-blended sky layer followed by the additive portal layers.
- The mismatches came from float operation order in fixed-function texture-coordinate generation. Vulkan now uses the
  observed order: eye-space positions and the eye-plane dot product (`8df96a55`), slot-dependent product order
  (`ee793d0a`), then the X product rounded first with the Z product and Q translation fused after it, for S and T in
  every slot (`a559d721`). Changing the quad diagonal, `textureProjLod`, `noperspective` interpolation and clip-position
  arithmetic did not fix it.
- The texture scroll varies with wall-clock time. Compare the backends within each sample. For cross-run comparisons set
  `RADIANT_PORTAL_PHASES` (for example `26796`, the oblique-pose regression, or `17510`) and `RADIANT_PORTAL_PHASE_STEP=0`.
- Standard fixture: `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/end-portal-poses-x-first-sweep.init.gradle --warmup 2 --seconds 6`.
  Diagnostic fixtures and scripts are in the ignored `renderer-port/local/parity/fixtures/`.
- Run IDs, capture directories and rejected experiments are in [the probe record](archive/end-portal.md).
