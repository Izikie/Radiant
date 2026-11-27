# Beacon beam

At `d1c13995`, Vulkan submits the rotating core and translucent glow in segment order, using the scrolled repeating
texture from OpenGL. The core writes depth and the glow blends without writing depth.

The fixture (`run-9icl0j4r`) matched all 24 populated frames across the four configurations. A powered beacon under
red and blue stained glass exercised three beam segments. Display-list capture 6 in
`run/benchmarks/terrain-pair-17676607381358151943` shows the beam through both filters. The production rebuild
(`run-p39ije3o`) matched all 44 populated frames with zero differing pixels and zero Vulkan validation errors.

Reproduce the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/beacon.init.gradle --warmup 2 --seconds 4`.
