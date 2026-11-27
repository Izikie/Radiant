# Enchanting table book

At `6cd63688`, Vulkan submits the textured book model with the bob, rotation, spread, and page poses from the OpenGL draw.

The fixture (`run-be3g_td_`) matched all 248 populated frames across the four configurations. Its five phases exercised
the closed book, opening, the open book, page turns, and closing while the book rotated. The production rebuild and check
(`run-o2kezzjf`) matched all 111 populated frames with zero differing pixels and zero Vulkan validation errors.

Reproduce the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/enchanting-book.init.gradle --warmup 2 --seconds 2`.
