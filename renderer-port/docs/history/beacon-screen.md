# In-game beacon screen

Minecraft 26.3's `BeaconScreen` extracts the panel and payment examples as
background content, then extracts widget frames and icons and centered effect
labels through the shared container screen. Radiant submits the 1.8.9 panel
and four payment examples to the background, and uses the shared GUI
extraction for widgets, labels, slots, highlights, carried items and tooltips.

The sprite rectangles use the 1.8.9 beacon and inventory textures. The enabled,
selected and hovered states retain their legacy precedence, and the upgrade
button uses the selected primary effect's icon. Beacon tooltips use the legacy
container-local coordinates for placement and clamping. The extraction applies
the container offset to both the tooltip gradients and the glyphs.

The 743×481 fixed-yaw fixture opens a beacon through the player's chest-screen
entry point. It samples the initial controls, a disabled effect, selected and
hovered effects at level one, the payment slot and its tooltip, a selected
upgrade with a carried stack, and the hovered confirmation button. The verifier
checks the submitted layers and button states and compares the changed screen
pixels in the main OpenGL framebuffer with the same-frame reference.

At `2eb83b77` the fixture matched 125/125 populated frames, including all 48
frames with the beacon screen visible, with zero differing RGB pixels and zero
Vulkan validation errors (`run-v2eo0qqw`). It covered display lists and VBOs,
each with render regions on and off.

Production `check.py` at `2eb83b77` matched 90/90 populated frames with zero
differing RGB pixels and zero Vulkan validation errors (`run-der9b2jn`).
The production rebuild after the fixture matched 111/111, also with zero
differing RGB pixels and zero Vulkan validation errors (`run-w7aopxo5`).

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/beacon-screen.init.gradle --seconds 3
python renderer-port/local/parity/fixtures/verify-beacon-screen.py renderer-port/local/parity/runs/run-v2eo0qqw
```
