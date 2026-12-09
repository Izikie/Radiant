# End portal surface

**Current state.** At `f6621fdd`, RenderPearl draws the End portal in the comparison window. The fixture matched
343/343 populated frames across display lists and VBOs with render regions on and off. All 16 layers of each of the
four portal tiles were submitted in 329 of those frames (`run-5krd47je`). Both camera poses and fixed and advancing
scroll phases matched exactly. Production `check.py` passed 105/105 frames (`run-4b1smz5_`) and 102/102 after
rebuilding production classes (`run-wb1kwe3w`). All runs recorded zero differing RGB pixels and zero Vulkan validation
errors.

- Vulkan captures the eye plane and texture matrix for each legacy layer, interpolates projective texture coordinates,
  and submits the alpha-blended sky layer followed by the additive portal layers.
- The mismatches came from float operation order in fixed-function texture-coordinate generation. Vulkan now uses the
  observed order: eye-space positions and the eye-plane dot product (`8df96a55`), slot-dependent product order
  (`ee793d0a`), then the X product rounded first with the Z product and Q translation fused after it, for S and T in
  every slot (`a559d721`). Changing the quad diagonal, `textureProjLod`, `noperspective` interpolation and clip-position
  arithmetic did not fix it.
- The texture scroll varies with wall-clock time. Compare the backends within each sample. The older single-phase
  diagnostic scripts use `RADIANT_PORTAL_PHASES` and `RADIANT_PORTAL_PHASE_STEP=0` for fixed-phase comparisons.
- RenderPearl fixture command is `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/end-portal-renderpearl.init.gradle --warmup 2 --seconds 6`.
  Diagnostic fixtures and scripts are in the ignored `renderer-port/local/parity/fixtures/`.
- Run IDs, capture directories and rejected experiments are in [the probe record](archive/end-portal.md).

## RenderPearl migration

Minecraft 26.3 extracts the visible portal faces in `AbstractEndPortalRenderer`. `TheEndPortalRenderer` applies
the portal bounds to the pose and submits the faces as custom geometry under the End portal render type.
`CustomFeatureRenderer` writes the geometry to the staged vertex buffer, and `PreparedRenderType` binds the
pipeline, transforms and two textures and issues indexed quads on the existing RenderPearl render pass.
The 26.3 shader sums one sky sample and fifteen projective portal layers before applying fog.

Radiant uses the same indexed feature draw path on the existing world render pass. To preserve the 1.8.9
framebuffer blend and rounding for each layer, Radiant submits the legacy sky layer with source-alpha blending
and the fifteen ordered layers with one-plus-one blending. Each draw carries its captured projective coordinates,
tint, texture sampling state, and the existing fog and depth state. The native portal pipelines and descriptor
bindings are replaced by RenderPearl pipelines and sampled textures. OpenGL still presents the main window.

The fixture uses the production portal submission and shaders. It places a two-by-two portal in view at the
original and oblique camera angles, including scroll phases 26796 and 17510 and advancing phases. Shader packs,
antialiasing and anisotropic filtering were off. All 343 saved PNG pairs also matched in an independent RGB
comparison. The native Vulkan baseline at `a559d721` matched 342/342 populated frames with zero validation
errors (`run-fob6n2d1`).

| Terrain configuration | Exact/populated frames | Frames with all four tiles submitted |
| --- | ---: | ---: |
| Display lists | 83/83 | 81 |
| Display lists with render regions | 86/86 | 83 |
| VBOs | 84/84 | 82 |
| VBOs with render regions | 90/90 | 83 |
