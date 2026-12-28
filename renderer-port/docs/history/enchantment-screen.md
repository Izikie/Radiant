# In-game enchanting screen

Minecraft 26.3's `EnchantmentScreen` extracts the panel, book, and offer
rows with the background. It shares labels, slots, and the carried stack
with the container screen and submits the hovered offer tooltip after
the container contents. Radiant supplies the 1.8.9 panel and offer sprites,
seeded Standard Galactic text, legacy cost placement, and tooltip strings.
The legacy name generator advances for empty rows too.

The book uses the shared GUI picture-in-picture pass. Its perspective
projection, scaled viewport, page poses, and fixed-function lighting come
from the 1.8.9 draw. The legacy panel already occupies depth 0.5 when the
book draws. Radiant clears the book preview's depth attachment to that
plane and composites the fragments closer than the plane over the labels,
preserving the depth test where the book crosses the title.

The 743×481 fixed-yaw fixture opens a named enchanting table through the
player's interaction entry point. It samples closed, opening, open,
flipping and closing poses, empty rows, available and highlighted offers,
missing lapis, insufficient levels, the creative exemption, offer and
slot tooltips, and a carried item. It checks that the book changes visible
pixels and compares pixels changed by the screen in the main OpenGL
framebuffer with the same-frame OpenGL reference.

The first four-mode fixture (`run-fzkc05rd`) found 86 differing pixels
per mode. Seven pixels on each of two frames came from the title covering
the opening book. The other affected frames had two or eight extra cover
pixels. Capturing the book's depth for label composition resolved the
title overlap. The negative-viewport probe left the cover differences
unchanged (`run-clpb1apy`). The projected depth probe
(`run-8ix_r33m`) located those cover fragments behind the panel plane.

At `e0614be2` the fixture matched all 182 populated frames, including all
80 with the enchanting screen visible (`run-9bd143uz`). Display lists
and VBOs each matched with render regions on and off, with zero differing
RGB pixels and zero Vulkan validation errors. Production `check.py` at
the same commit matched 99/99 populated frames (`run-wwl4gkev`) and
107/107 after rebuilding production classes (`run-viruz60y`), both with
zero differing RGB pixels and zero Vulkan validation errors.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/enchantment-screen.init.gradle --seconds 4
python renderer-port/local/parity/fixtures/verify-enchantment-screen.py renderer-port/local/parity/runs/<run-directory>
```
