# Blaze3D frame graph

Minecraft 26.3's `LevelRenderer.render` imports the main render target into a Blaze3D
`FrameGraphBuilder`. The clear, optional sky and main passes each read and write a version
of that target. Blaze3D uses those dependencies to schedule the work.

At `0918b45a`, `VulkanTerrainScene.recordMainTarget` uses the same three passes and imports
Radiant's comparison target. The clear pass opens the existing Vulkan dynamic rendering
scope with attachment load clears. Sky and main record into that scope, preserving the
existing color and depth attachments, feature order and ordered terrain submissions. The
presenter still handles image transitions, the vertical blit and swapchain submission.
RenderPearl's device, command encoder and pipelines are pending.

The production `check.py` run `run-briajoki` passed 106/106 populated frames across
display lists and VBOs with render regions on and off. It reported zero differing pixels,
zero maximum RGB channel error and zero Vulkan validation errors.
