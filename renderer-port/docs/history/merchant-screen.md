# In-game villager trading screen

Minecraft 26.3's `MerchantScreen` extracts the panel and out-of-stock marker
with the background, shares labels, widgets and slots with the container
screen, and extracts the offer icons, decorations and tooltips with the
contents. Radiant supplies the 1.8.9 panel, two navigation buttons, the
selected offer, and both sold-out markers from the legacy villager texture
and trade state.

The shared GUI composition places offer models behind carried items. Legacy
offer counts and durability bars draw with depth testing disabled after the
carried item, so Radiant submits those decorations to the late GUI overlay.
Slot tooltips do not write depth. When one is present, the late overlay also
receives the offer models so they cover an overlapping slot tooltip. Offer
tooltips follow the models and decorations.

The 743×481 fixed-yaw fixture opens trades through the player trading-screen
entry point. It samples missing and empty offers, one and two inputs, both
navigation directions and button states, both sold-out markers and their
tooltips, item tooltips, a durability bar, a populated result slot, and
overlaps with a carried stack and a payment-slot tooltip. The verifier
checks the extracted elements and compares screen pixels changed in the main
OpenGL framebuffer with the same-frame OpenGL reference.

The initial fixture found 100 differing pixels on each frame where the
carried stack overlapped the first offer count (`run-zip8f6n9`). The expanded
display-list fixture verified that overlap fix and found 112 differing
pixels on each frame where a payment-slot tooltip crossed the offer models
(`run-wollczx4`).

At `01776abe` the fixture matched 183/183 populated frames, including all
88 frames with the trading screen visible (`run-ws5fmjfl`). Display lists
and VBOs each matched with render regions on and off, with zero differing
RGB pixels and zero Vulkan validation errors. Production `check.py` at
the same commit matched 105/105 populated frames with zero differing RGB
pixels and zero Vulkan validation errors (`run-kq1lhpbl`). The production
rebuild after the fixture matched 82/82 populated frames, also with zero
differing RGB pixels and zero Vulkan validation errors (`run-xh7r2zhp`).

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/merchant-screen.init.gradle --seconds 4
python renderer-port/local/parity/fixtures/verify-merchant-screen.py renderer-port/local/parity/runs/run-ws5fmjfl
```
