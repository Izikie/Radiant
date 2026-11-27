# Moving piston blocks

At `093a91a0`, Vulkan submits the piston renderer's ordered block quads with atlas UVs, vertex colors, and individual
lightmap coordinates. It uses the OpenGL transform, shade model, alpha test, and blending.

The fixture (`run-ae43fu5g`) matched all 33 populated frames across the four configurations. An extending head,
retracting sticky head and base, and pushed lime stained glass moved through multiple poses. Display-list captures
4 and 8 in `run/benchmarks/terrain-pair-9305364038359504047` show the movement and translucent glass. The production
rebuild (`run-0o4ympmn`) matched all 41 populated frames with zero differing pixels and zero Vulkan validation errors.

Reproduce the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/pistons.init.gradle --warmup 2 --seconds 6`.
