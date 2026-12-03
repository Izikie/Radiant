# RenderPearl opaque terrain

In Minecraft 26.3, `ChunkSectionsToRender.renderGroup` binds the terrain
uniform, block atlas, lightmap, and shared quad indices for the opaque group.
The group draws solid and cutout layers in the main pass. The separate-draw
path supplies a `ChunkSection` uniform and indexed draw parameters for each
section.

Radiant uses RenderPearl's separate indexed draws for the captured solid and
cutout submissions. The existing order includes the two 1.8.9 cutout layers.
Each section uniform carries the captured OpenGL transform and signed eye-space
Z row, the layer, and its mipmapping flag. The frame uniform retains Radiant's
fog and mip interpolation inputs. The shared quad index buffer keeps the
OpenGL triangle diagonal so lighting interpolates across the same triangles.
The Vulkan texture resources retain the legacy atlas and lightmap filtering.
The native translucent and feature draws share those resources with RenderPearl
where they use them. OpenGL continues to present the main window.

Production `check.py` at `9c5ad9ca` passed 119/119 populated same-frame
comparisons across display lists and VBOs with render regions on and off.
Run `run-nyxsolxq` reported zero differing pixels, zero maximum RGB channel
error, and zero Vulkan validation errors.
