# Hotbar item decorations

Minecraft 26.3 calls `GuiGraphicsExtractor.itemDecorations` after restoring
the slot pose in `Hud.extractSlot`. It emits GUI fills for the durability bar
and shadowed GUI text for the stack count. `GuiRenderer` prepares the item
atlas and glyphs before drawing the stratum in `GUI before blur`.

Radiant extracts these elements from `RenderItem.renderItemOverlayIntoGUI`
after the pickup transform is popped. The count uses the legacy font
texture, glyph positions, color, shadow and alpha cutoff. The bar uses the
legacy rounded width and color, black base and dark underlay. Its three
fills retain the OpenGL draw order over the count when both share a slot.
Radiant submits both decorations after the item atlas blits. The fill
samples a one-pixel white texture because RenderPearl attempts an invalid
zero-write descriptor push for the descriptor-free pipeline
(`VUID-vkCmdPushDescriptorSet-descriptorWriteCount-arraylength`).

## Same-frame comparisons

The fixture animates a stack of 64 apples, a damaged diamond sword, a
red zero count and a bow with both a count and a zero-width durability
fill. It checks each decoration's submitted bounds and the positions
and colors of the pixels changed in the OpenGL reference. The first
fixture run (`run-rpyhj_ci`) reproduced the descriptor validation error.
Its two differing pixels in display-list modes were on unused animated
glass icons, outside the decorated slots. The focused fixture exercises
the four decorated slots with the other slots empty.

The focused fixture at `eb14300b` (`run-0ywm22wy`) matched the hotbar in
all 235 samples across four configurations, including 195 with the pickup
pose active. The pixel positions and colors of all four measured
decorations stayed fixed through both pickup phases. Vulkan reported
zero validation errors.

| Configuration | Exact full comparisons | Exact hotbar | Pickup pose active |
| --- | ---: | ---: | ---: |
| Display lists | 58/58 | 58/58 | 48 |
| Display lists with render regions | 59/59 | 59/59 | 49 |
| VBOs | 58/59 | 59/59 | 49 |
| VBOs with render regions | 59/59 | 59/59 | 49 |

VBO sample 22 differed by one RGB level at 909 world pixels above
the hotbar, within `x=597–639, y=340–414`. The hotbar matched in the
paired captures under `run/benchmarks/terrain-pair-16390716917615332622`.

After rebuilding production classes, `check.py` at `eb14300b`
matched 46/46 populated frames across all four configurations
(`run-mxyyfwb0`), with zero RGB differences and zero Vulkan validation errors.

Run the focused fixture with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/hotbar-decorations-targeted.init.gradle --seconds 3`.
The comparison uses an 854 × 480 framebuffer with shader packs,
antialiasing and anisotropic filtering off.
