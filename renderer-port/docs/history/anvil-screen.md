# In-game anvil screen

Minecraft 26.3's `AnvilScreen` and `ItemCombinerScreen` supply the panel, rename field, error icon,
and labels to the container screen extraction. Radiant submits 1.8.9 panel sprites and cost labels
through the existing screen strata. The shared container extraction handles item slots, highlights,
floating items and tooltips. The rename text uses the existing field glyph, caret and selection
pipelines. OpenGL's floating items write depth, so a carried item covers the rename text. Slot
tooltips draw with depth testing disabled, so the rename text draws over a tooltip where they
overlap. Radiant selects the later GUI layer for the name field when a slot tooltip is present.

The first fixed-yaw 743×481 fixture at `8f95c8cc` matched 125/125 populated frames across all four
configurations with zero differing RGB pixels and zero Vulkan validation errors (`run-1m7m_6gx`).

The extended fixture opened the anvil through the player screen entry point. It covered the empty
anvil, invalid repair, valid rename with cost, selected rename text, an input tooltip and highlight,
a carried item overlapping the rename field, and a long slot tooltip overlapping the field. It
compared the modified pixels against the main OpenGL framebuffer and verified the submitted GUI
layers and item models.

The long tooltip probe before the fix found 1,088 differing RGB pixels in the rename text
(`run-66se00j0`, display lists, sample 20). The cropped pair showed the tooltip covering the
name field in Vulkan. After the fix at `97cd1130`, the extended fixture matched 137/137 populated
frames across all four configurations, including 14 anvil frames per configuration, with zero
differing RGB pixels and zero Vulkan validation errors (`run-1lxrw22_`).

Production `check.py` at `97cd1130` matched 96/96 populated frames after the fixture rebuild across
all four configurations with zero differing RGB pixels and zero Vulkan validation errors
(`run-9i1d3zc8`).

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/swarm-anvil-tooltip.init.gradle --seconds 3
python renderer-port/local/parity/fixtures/verify-swarm-anvil.py renderer-port/local/parity/runs/<fixture-run>
```
