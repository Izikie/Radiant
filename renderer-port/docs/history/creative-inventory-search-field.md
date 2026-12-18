# Creative inventory search field

Minecraft 26.3's `CreativeModeInventoryScreen.extractBackground` extracts
the search box after the panel and before the scrollbar and selected tab.
Radiant submits the widget to the same GUI layer and uses the
`EditBox.extractWidgetRenderState` layout of visible text split at the
caret, a one-pixel insertion caret or an underscore, and a clamped
selection rectangle. The shared layout uses Radiant's font advances,
including the right edge of the shadowed prefix, and preserves the
legacy field's width, text origin and cursor timing.

The legacy selection applies blue `GL_OR_REVERSE` over text and any
overlapping caret pixels. Vulkan uses 26.3's invert and additive
text-highlight blends with a white quad followed by a blue quad. The
invert complements the destination RGB and the additive highlight
saturates blue. The selection follows the caret so its rectangle covers
the same pixels as the legacy operation.

## Same-frame comparisons

The 743×481 fixture samples a non-Search tab, the empty field with an
underscore, typed text with an underscore, an insertion caret in the
middle of text, forward and backward selections, and a maximum-length
query of wide characters. It measures the OpenGL pixel changes around
the draw and compares that frame against Vulkan in all four
configurations. The runs use default assets with shader packs,
antialiasing and anisotropic filtering off.

At `ad97b2f1`, all 365 populated fixture frames matched with zero
differing RGB pixels and zero Vulkan validation errors
(`run-uv_89t2b`). The search field produced visible pixels in 194
of those frames.

| Configuration | Exact populated frames | Hidden | Empty | Append caret | Insert caret | Backward selection | Forward selection | Wide query |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Display lists | 91/91 | 9 | 8 | 9 | 9 | 7 | 7 | 8 |
| Display lists with render regions | 92/92 | 9 | 9 | 8 | 9 | 9 | 7 | 7 |
| VBOs | 92/92 | 9 | 8 | 9 | 9 | 8 | 7 | 8 |
| VBOs with render regions | 90/90 | 9 | 9 | 9 | 8 | 7 | 8 | 7 |

Production `check.py` at `ad97b2f1` matched 108/108 populated frames
before the fixture (`run-ee_6nup9`) and 106/106 after rebuilding
production classes (`run-747y0k9x`). Both runs covered all four
configurations with zero differing RGB pixels and zero Vulkan
validation errors.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/creative-search.init.gradle --seconds 10
python renderer-port/local/parity/fixtures/verify-creative-search.py renderer-port/local/parity/runs/run-uv_89t2b
python renderer-port/tools/check.py
```
