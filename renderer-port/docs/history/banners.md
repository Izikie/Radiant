# Standing and wall banners

At `d12d3637`, Vulkan submits the standing and wall models with the composed banner texture and cloth pose from the
OpenGL draw. The wall banner omits the stand.

The fixture (`run-ymman1vh`) matched all 73 populated frames across the four configurations. The display-list captures
in `run/benchmarks/terrain-pair-4778199494974639273` show both cloth poses changing over successive frames. The
production rebuild and check (`run-hqakjuu7`) matched all 120 populated frames with zero differing pixels and zero
Vulkan validation errors.

Reproduce the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/banners.init.gradle --warmup 2 --seconds 4`.
