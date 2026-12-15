# Hotbar item icons

Minecraft 26.3 extracts items in `Hud.extractSlot`. The pickup pose applies
to the icon and is popped before extracting decorations. `GuiRenderer`
prepares the models in `GuiItemAtlas` and submits nearest-sampled,
premultiplied-alpha blits after the hotbar widgets in `GUI before blur`.

Radiant captures the baked quads and built-in models from
`GuiIngame.renderHotbarItem` with their legacy GUI lighting, item tint,
depth state and pickup pose. The existing item feature renderer draws
those submissions into a separate color and depth atlas each frame. The
GUI stratum composites its blits over the hotbar background and selection.
The OpenGL comparison replays the same item draws with the legacy GUI depth
clear.

To preserve the legacy pickup sampling, Radiant sizes each atlas slot to
the projected pixel bounds of the item and translates the original
viewport by whole pixels into the slot. The blit maps those pixels back
to their source positions at the comparison resolution. The two legacy
glint layers share the item model geometry and use the same X-first
texture coordinate calculation as first-person glint. The initial
world-item coordinate calculation produced isolated one-level blue
channel differences on the enchanted sword and potion
(`run-hwzvsams`).

## Same-frame comparisons

At `83598e6c`, the hotbar fixture matched all 212 sampled frames
(`run-i65qiky_`), including 168 frames with populated terrain and 175 with
the pickup pose active. Each sample rendered all nine slots, including
flat sprites, baked 3D blocks, a built-in ender chest, and an enchanted
sword and potion with live glint. The fixture counts the pixels changed
by each icon in the OpenGL reference. There were zero differing RGB
pixels and zero Vulkan validation errors.

| Configuration | Exact samples | Populated terrain | Pickup pose active |
| --- | ---: | ---: | ---: |
| Display lists | 53 | 40 | 44 |
| Display lists with render regions | 53 | 40 | 44 |
| VBOs | 51 | 44 | 42 |
| VBOs with render regions | 55 | 44 | 45 |

Production `check.py` at `83598e6c` matched 41/41 populated frames
before the fixture (`run-n8ale4ft`) and 43/43 after rebuilding the
production classes (`run-pvwf3fo7`). Both runs covered all four
configurations with zero differing RGB pixels and zero Vulkan validation errors.

The fixture uses an 854 × 480 framebuffer with shader packs,
antialiasing and anisotropic filtering off. Run it with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/hotbar-items.init.gradle --seconds 3`.
