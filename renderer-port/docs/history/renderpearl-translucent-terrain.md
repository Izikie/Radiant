# RenderPearl translucent terrain

Minecraft 26.3 calls `ChunkSectionsToRender.renderGroup(TRANSLUCENT, ...)`
inside the main render pass in classic transparency mode. Its separate draw
path binds the terrain uniform, block atlas, lightmap, and section uniform
before issuing indexed draws in sorted order.

Radiant uses that same submission path for its captured translucent sections.
The group consumes the reverse visible-section order already shared with OpenGL
and uses each mesh's existing quad order. It shares the shader inputs and quad
indices with the opaque group. Translucent fragments use the legacy alpha
threshold, source-alpha RGB blending, source alpha for the target's alpha
channel, and less-than-or-equal depth testing with writes disabled. The group
keeps its existing position after weather and the world border to preserve the
1.8.9 composition.

Production `check.py` at `065ae20f` passed 107/107 populated same-frame
comparisons in `run-_varasah`. The block gallery exercises stained glass,
stained glass panes, and ice. Display lists passed 27/27 frames with render
regions off and 26/26 with them on. VBOs passed 27/27 in each render-region
setting. All four modes reported zero differing pixels, zero maximum RGB
channel error, and zero Vulkan validation errors.
