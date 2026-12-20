# Creative inventory player preview

Minecraft 26.3's `CreativeModeInventoryScreen.extractBackground` calls
`InventoryScreen.extractEntityInInventoryFollowsMouse` after the selected
tab. Its GUI entity renderer submits the model into a dedicated
picture-in-picture color and depth target. The GUI composites that
texture with a nearest-sampled premultiplied-alpha blit.

Radiant extracts the living model and its layers at the same point
through the existing 1.8.9 entity submissions. The legacy inventory
helper supplies the mouse pose, item lighting, skin and equipment.
The preview captures whether each legacy draw uses the lightmap.
This preserves the inventory lighting when the world lightmap is
disabled and the inherited lightmap state when a layer enables it.
In the first fixture, display-list sample 44 had 1,756 darker Vulkan
pixels within the preview, with a maximum channel error of four.

The 1.8.9 preview can extend past the backdrop in its inventory texture.
Target bounds therefore come from the projected model and its equipment,
intersected with the screen. A whole-pixel viewport shift preserves the
original rasterization inside the offscreen target, including at odd
framebuffer dimensions.

## Same-frame comparisons

The 743×481 fixture switches between a regular creative tab and the
Inventory tab. It compares a centered mouse pose, opposing yaw and pitch
poses, an equipped diamond sword, and a preview placed against the left
framebuffer edge. The OpenGL reference records the pixels changed by
each preview. It confirms that the sword draws outside the black
backdrop and the edge pose reaches the leftmost framebuffer pixel.
Shader packs, antialiasing and anisotropic filtering are off.

At `1626a147`, all 273 populated frames in `run-li7k_fme` matched
with zero differing RGB pixels and zero Vulkan validation errors.
The preview drew visible pixels in 125 of those frames.

| Configuration | Exact populated frames | Centered | Positive mouse offsets | Negative mouse offsets | Sword | Sword outside backdrop | Left edge |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Display lists | 59/59 | 5 | 5 | 5 | 6 | 6 | 5 |
| Display lists with render regions | 60/60 | 5 | 6 | 6 | 6 | 5 | 4 |
| VBOs | 54/54 | 5 | 5 | 5 | 6 | 6 | 5 |
| VBOs with render regions | 100/100 | 10 | 9 | 9 | 9 | 9 | 9 |

After rebuilding production classes, `check.py` at `1626a147`
matched 108/108 populated frames across all four configurations with
zero differing RGB pixels and zero Vulkan validation errors
(`run-agvlvi47`).

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/creative-preview.init.gradle --seconds 10
python renderer-port/local/parity/fixtures/verify-creative-preview.py renderer-port/local/parity/runs/run-li7k_fme
python renderer-port/tools/check.py
```
