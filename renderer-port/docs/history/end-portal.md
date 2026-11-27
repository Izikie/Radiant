# End portal surface

At `c8f80fe1`, Vulkan captures the eye plane and texture matrix for each legacy layer, interpolates projective texture
coordinates, and submits the alpha-blended sky layer followed by the additive portal layers. The full fixture
(`run-0imx0qsf`) matched 3 of 37 populated frames across the four configurations. It reported 5,007 differing pixels
in total, a maximum channel error of 16, and zero Vulkan validation errors. The first display-list difference is
sample 3 in `run/benchmarks/terrain-pair-6990971899748810820`. The differences in the inspected image pairs are
confined to the portal surface.

The base-layer-only display-list diagnostic (`run-8fwku709`) matched 0 of 5 populated frames. It reported 734 differing
pixels in total and a maximum channel error of 15. Its paired captures are in
`run/benchmarks/terrain-pair-267253281738161148`. The base layer alone reproduces the discrepancy.

The restored production check (`run-tleik3vh`) matched 41 of 41 populated frames with zero Vulkan validation errors.
It leaves the End portal comparison to the fixture above.

- Run the full fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/end-portal.init.gradle --warmup 2 --seconds 6`.
- Run the base-layer fixture with `python renderer-port/tools/terrain_parity.py run --mode list --init-script renderer-port/local/parity/fixtures/end-portal-layers.init.gradle --warmup 2 --seconds 3`.

The display-list coordinate diagnostic (`run-vl7l_4xq`) measured Q differences up to about `2.4e-7` for the first
reported quad. OpenGL feedback split that quad along vertices 0 and 2. The Vulkan quad indices split it along 1 and 3.
OpenGL reported nearest filtering for both minification and magnification.

- Matching the feedback diagonal and changing the arithmetic (`run-q5m7105o`) left 608 differing pixels across five
  mismatched frames.
- Replaying the coordinates from OpenGL feedback for accepted, unclipped quads (`run-7jrtfsjw`) left 356 differing
  pixels across five mismatched frames. The sample pairs are in `run/benchmarks/terrain-pair-15854521571568612134`.
- Using Vulkan `textureProjLod` with the production coordinate calculation (`run-ag671quy`) left 794 differing
  pixels across six frames.

- Explicit wrapping and `texelFetch` (`run-51yanweb`) left 701 differing pixels across five frames.
- Setting Q to the same constant on both backends (`run-b9vi8dit`) matched all five populated display-list frames.
  This fixture changes both renderers. It isolates the mismatch to the legacy Q path under the tested camera and
  layer conditions. The production renderer still uses eye-linear Q.

The diagnostic overrides are under `renderer-port/local/parity/fixtures/`. Reproduce the constant-Q experiment with
`python renderer-port/tools/terrain_parity.py run --mode list --init-script renderer-port/local/parity/fixtures/end-portal-constant-q.init.gradle --warmup 2 --seconds 3`.
For the production fix, compare the eye-linear plane evaluation and interpolation at actual pixel centers, then rerun
the full four-mode fixture with the unchanged OpenGL renderer.

After the diagnostics, the restored production check (`run-0e2rv4p0`) matched all 42 populated frames across the four
configurations, with zero Vulkan validation errors.

The direct plane evaluation diagnostic (`run-sr8j1d08`) used the constant object-space Q implied by the translated
eye plane while retaining fixed-function eye-linear Q on OpenGL. The base layer matched 0 of 5 populated display-list
frames, with 1,237 differing pixels and zero validation errors. Sample 4 differed within the portal surfaces in
`run/benchmarks/terrain-pair-15959618394046368585`, with a maximum RGB channel error of 15 for that sample.
Reproduce with `python renderer-port/tools/terrain_parity.py run --mode list --init-script renderer-port/local/parity/fixtures/end-portal-analytic-q.init.gradle --warmup 2 --seconds 3`.

The coordinate-encoded base-layer diagnostic (`run-t0jz9mj0`) replaced the sky texture with a 128 × 128 texture
whose red and green channels encode the column and row. It matched 0 of 5 populated frames, with 726 differing
pixels and zero Vulkan validation errors. Sample 4 had 152 differing pixels in
`run/benchmarks/terrain-pair-15330888186330973446`. At PNG pixel (389, 151), the OpenGL and Vulkan captures
reported RGB (123, 93, 228) and (123, 94, 228), respectively, after lighting and fog.

Reconstructing perspective interpolation at that pixel center gives OpenGL Q ≈ −0.0135243400 and Vulkan
Q ≈ −0.0135245106. The projected texture row before wrapping is approximately −6561.025 in OpenGL and
−6560.943 in Vulkan. Nearest sampling therefore selects row 94 or 95 after wrapping, consistent with the one-row
shift in the capture. Substituting the reconstructed Vulkan Q alone into the OpenGL calculation gives
−6560.942, which crosses the same boundary. The reconstruction uses OpenGL feedback positions and depth to
estimate clip W, so the reported Q and projected rows are estimates. The earlier feedback replay still differed,
leaving raster interpolation and sampling precision to isolate after matching the vertex Q values.

Reproduce with `python renderer-port/tools/terrain_parity.py run --mode list --init-script renderer-port/local/parity/fixtures/end-portal-texels.init.gradle --warmup 2 --seconds 3`.
The local `end-portal-pixel.py` script reconstructs pixel coordinates from the saved sample and its corresponding log.

The unchanged 16-layer fixture (`run-cyic4z6h`) matched 4 of 36 populated frames across the four configurations.
Only the four samples before the portals appeared matched.
It recorded 4,704 differing pixels, a maximum RGB channel error of 15, and zero Vulkan validation errors.
The first mismatch was sample 4 in all four modes. In each pair, the difference bounds covered the portal surfaces.

The restored production check (`run-hu0kf1en`) matched all 44 populated frames across the four configurations,
with zero Vulkan validation errors.
