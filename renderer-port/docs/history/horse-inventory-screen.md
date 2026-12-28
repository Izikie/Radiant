# In-game horse inventory

Minecraft 26.3's `HorseInventoryScreen` uses `AbstractMountInventoryScreen`
to extract the panel, conditional chest and equipment slots, and a
mouse-following mount preview. Radiant uses the 1.8.9 horse atlas for the
panel and slot sprites. The saddle slot is baked into the panel, the
armor sprite follows the legacy horse type check, and a chest adds five
columns. The shared container extraction handles labels, slot contents,
hover highlights, carried stacks, and tooltips.

The mount uses the shared inventory entity picture-in-picture pass.
Radiant supplies the legacy mount geometry, texture layers, lighting,
scale, and mouse-relative pose, including the legacy vertical offset
between the draw anchor and the point the mount follows.

The fixed-yaw 743×481 fixture opens the screen through the client
player's horse inventory entry point. It exercises a bare horse, an
armored and saddled horse, unchested and chested donkeys, a chested mule,
and a skeleton horse. It samples different cursor poses, armor and
storage tooltips, item counts, and a carried stack. For every visible
screen sample it checks that the mount changes pixels and compares the
pixels changed by the screen in the main OpenGL framebuffer with the
same-frame OpenGL reference.

At `8f49023e` the fixture matched 173/173 populated frames, including all
56 frames with the horse inventory visible (`run-teb46ib8`). Display
lists and VBOs each matched with render regions on and off, with zero
differing RGB pixels and zero Vulkan validation errors. Production
`check.py` at the same commit matched 109/109 populated frames across
all four configurations (`run-579ywi8m`) and 99/99 after rebuilding
production classes following the fixture (`run-s9b9809j`). Both runs
had zero differing RGB pixels and zero Vulkan validation errors.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/horse-inventory.init.gradle --seconds 4
python renderer-port/local/parity/fixtures/verify-horse-inventory.py renderer-port/local/parity/runs/run-teb46ib8
```
