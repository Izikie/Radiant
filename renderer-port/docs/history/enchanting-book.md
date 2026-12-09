# Enchanting table book

At `6cd63688`, Vulkan submits the textured book model with the bob, rotation, spread, and page poses from the OpenGL draw.

The fixture (`run-be3g_td_`) matched all 248 populated frames across the four configurations. Its five phases exercised
the closed book, opening, the open book, page turns, and closing while the book rotated. The production rebuild and check
(`run-o2kezzjf`) matched all 111 populated frames with zero differing pixels and zero Vulkan validation errors.

Reproduce the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/enchanting-book.init.gradle --warmup 2 --seconds 2`.

## RenderPearl submission

At `0d52e151`, the placed book uses the RenderPearl model submission shared by chests and skulls.
Minecraft 26.3's `EnchantTableRenderer` extracts time, yaw, spread, and page flip, then submits
the posed `BookModel` through `SubmitNodeCollector` with the entity-solid material. Radiant supplies
the 1.8.9 pose, texture, lightmap, and model geometry to the opaque pipeline. The legacy covers,
spine, and flipping pages have zero thickness. Breaking the table uses the 1.8.9 block damage pass.

Production `check.py` matched 105/105 populated frames (`run-4er05egl`) and 102/102 after rebuilding
production classes (`run-454kno7q`). The book fixture (`run-jwmtc7sg`) matched 253/253 populated
frames. In each configuration, three saved pairs per phase show the visible book closed, opening,
open, turning pages, and closing. All runs covered display lists and VBOs, each with render regions
on and off, and had zero differing pixels and zero Vulkan validation errors.
