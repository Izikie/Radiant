# Beacon beam

At `d1c13995`, Vulkan submits the rotating core and translucent glow in segment order, using the scrolled repeating
texture from OpenGL. The core writes depth and the glow blends without writing depth.

The fixture (`run-9icl0j4r`) matched all 24 populated frames across the four configurations. A powered beacon under
red and blue stained glass exercised three beam segments. Display-list capture 6 in
`run/benchmarks/terrain-pair-17676607381358151943` shows the beam through both filters. The production rebuild
(`run-p39ije3o`) matched all 44 populated frames with zero differing pixels and zero Vulkan validation errors.

Reproduce the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/beacon.init.gradle --warmup 2 --seconds 4`.

## RenderPearl submission

In 26.3, `BeaconRenderer` extracts animation time, colored sections, and a distance-scaled radius. It submits
custom quads for the opaque core and translucent glow through distinct beacon render types. `CustomFeatureRenderer`
emits the quads by render type. The core writes depth, and the glow has depth writes disabled and an OIT variant.

At `cd11a35e`, both beacon materials use RenderPearl quad pipelines and share one sampled beam texture. The
Vulkan comparison keeps the 1.8.9 per-segment core-then-glow sequence, rotation, radii, scrolled repeating texture,
and alpha test. The glow uses source-alpha blending with separate alpha replacement and leaves depth writes disabled.

Production `check.py` matched all 106 populated frames (`run-yd88opqu`) and all 110 after rebuilding the production
classes following the fixture (`run-_za7413n`). The three-segment beacon fixture (`run-09ytgzcu`) matched all 72
populated frames, 18 per terrain configuration. All three runs had zero differing pixels and zero Vulkan
validation errors. Paired capture 24 shows the core and glow in each configuration.
The capture directories under `run/benchmarks/` are `terrain-pair-13866945740574036324` (display lists),
`terrain-pair-4943959793508912743` (display lists with regions), `terrain-pair-3317018911529826363` (VBOs),
and `terrain-pair-5193013116680211700` (VBOs with regions).
