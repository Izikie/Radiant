# RenderPearl main target clear

Minecraft 26.3's `VulkanGpuSurface` acquires a swapchain image with a binary semaphore.
It queues a separate blit through the command encoder after the acquire wait, signals the
image's present semaphore, then presents while waiting on that semaphore. The encoder
tracks submission completion with its timeline semaphore. `LevelRenderer` clears the main
color and depth textures through the encoder before scheduling sky and main draws.

Radiant now uses `VulkanBackend.createDevice` and `VulkanCommandEncoder` in the comparison
window. The in-game Gradle slice redirects RenderPearl's SDL instance extension and queue
queries to GLFW. It supplies the startup values and math used by these classes and adds
the optional clip-volume and wide-line features used by Radiant's existing pipelines.
The probe still uses the original 26.3 JAR in a separate JVM.

The clear pass records `clearColorAndDepthTextures`, and the existing sky and main draws
load the results. The target bridge preserves Radiant's selected Vulkan color and depth
formats and the UNORM attachment view used when the swapchain requires sRGB. A transfer
clear addresses the image's format, so the sRGB path linearizes the legacy encoded clear
color before writing it. The clear uses Radiant's fog RGB, alpha `1` and depth `1`.

The encoder orders the clear and world commands before the swapchain acquire wait and
vertical blit. The GLFW presenter retains the image layout transitions,
flipped presentation and capture. It waits on the encoder fence before reusing legacy
per-frame resources. OpenGL presents the main window and supplies the same-frame reference.

Production `check.py` at `69491d5e` passed 117/117 populated frames in `run-6t1uqaas`
across display lists and VBOs with render regions on and off. It reported zero differing
pixels, zero maximum RGB channel error and zero Vulkan validation errors.
