# Standing and wall signs

At `94749800`, Vulkan submits standing and wall sign models and their breaking overlays. The standing sign includes
its post.

The blank-sign fixture (`run-lx116_t9`) matched all 247 populated frames across the four configurations. It exercised
breaking stages 0, 4, and 9 on both signs and clearing the overlays. Display-list captures 16 and 54 in
`run/benchmarks/terrain-pair-15365505138061900586` show both sign models before and during breaking. The production
rebuild and check (`run-hnqur9k_`) matched all 114 populated frames with zero differing pixels and zero Vulkan
validation errors.

Reproduce the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/sign-models.init.gradle --warmup 2 --seconds 2`.

## Text

At `694e2f33`, Vulkan submits the bitmap and Unicode glyphs and the formatting decorations from the OpenGL font draw.
The text uses the sign's draw transform, culling, alpha test, and a depth test with writes disabled.

The sign-text fixture (`run-j8h4offe`) matched all 88 populated frames across the four configurations. It exercised
standing and wall sign text with bitmap and Unicode glyphs, italic, underlined, and struck-through formatting, and
breaking stages 0, 4, and 9 followed by clearing the overlays. The production rebuild (`run-b37_4u7j`) matched
all 42 populated frames with zero differing pixels and zero Vulkan validation errors.

Reproduce the text fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/sign-text.init.gradle --warmup 2 --seconds 2`.
