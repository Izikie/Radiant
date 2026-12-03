# RenderPearl main world pass

In Minecraft 26.3, the classic-transparency branch of `LevelRenderer.addMainPass`
opens one RenderPearl pass named `Main`. Empty clear values load the main color and
depth attachments. The pass draws opaque terrain and solid features, then translucent
features and terrain, features that follow translucent terrain, clouds, weather, and
the world border.

Radiant opens and closes its main world scope through the same RenderPearl encoder
after the clear and sky passes. The scope loads and stores both attachments. Radiant
queues the atlas and lightmap uploads before the frame graph, then records the existing
native draw commands in their legacy order on the active pass command buffer. The
scope covers the full attachments for the first-person depth clear, while the viewport
and scissor fit the OpenGL frame. The main window continues to present OpenGL.

Production `check.py` at `2e78531c` passed 116/116 populated same-frame comparisons
across display lists and VBOs with render regions on and off. Run `run-5e54w813`
reported zero differing pixels, zero maximum RGB channel error and zero Vulkan
validation errors.
