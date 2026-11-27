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
- The prepared `end-portal-projection.init.gradle` diagnostic logs the CPU projective coordinates beside OpenGL
  feedback coordinates. It has a second variant selected by `RADIANT_PORTAL_PROJECTION=textureProjLod`.
  Both variants still need to run.
