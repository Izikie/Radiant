# Standing and wall signs

At `94749800`, Vulkan submits standing and wall sign models and their breaking overlays. The standing sign includes
its post. The next pass is the glyph rendering from `TileEntitySignRenderer` and `FontRenderer`.

The blank-sign fixture (`run-lx116_t9`) matched all 247 populated frames across the four configurations. It exercised
breaking stages 0, 4, and 9 on both signs and clearing the overlays. Display-list captures 16 and 54 in
`run/benchmarks/terrain-pair-15365505138061900586` show both sign models before and during breaking. The production
rebuild and check (`run-hnqur9k_`) matched all 114 populated frames with zero differing pixels and zero Vulkan
validation errors.

Reproduce the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/sign-models.init.gradle --warmup 2 --seconds 2`.
