# RenderPearl offscreen Vulkan target

Minecraft 26.3's `VulkanBackend.createDevice` selects the Vulkan instance extensions,
physical device and feature sets, creates the logical device and VMA allocator, and wraps
`VulkanDevice` in `FrontendGpuDevice`. `VulkanCommandEncoder` records initialization and
draw commands, submits them on the graphics queue, and tracks completion with a timeline
semaphore. Command pools and deferred destruction rotate across two submissions in flight.

At `f5d45bb5`, `:client:runRenderPearlProbe` boots the 26.3 libraries and modern Minecraft
classes in a separate JVM. It uses SDL for platform extensions and runs without creating a
window or surface. It imports a Blaze3D `TextureTarget` into the frame graph and clears its
RGBA8 and D32 attachments through RenderPearl. Each submission copies both attachments to
a mapped buffer and checks every sample after the encoder fence signals. The separate
classpath lets the probe use 26.3's LWJGL 3.4.3 and modern Minecraft classes alongside the
repository's production Minecraft 1.8.9 build.

The Vulkan probe passed three submissions with 96/96 exact RGBA8 pixels, 96/96 exact depth
samples and zero Vulkan validation errors on Windows x64. Run it with:

```sh
java -jar gradle/wrapper/gradle-wrapper.jar -q --console=plain :client:runRenderPearlProbe
```

Radiant's same-frame comparison still uses its existing presenter and Vulkan pipelines.
The probe exercises RenderPearl's target, clear, copy and submission outside the game.
At `f5d45bb5`, production `check.py` run `run-ze6f769h` passed 122/122 populated frames
across display lists and VBOs with render regions on and off. It reported zero differing
pixels, zero maximum RGB channel error and zero Vulkan validation errors.
