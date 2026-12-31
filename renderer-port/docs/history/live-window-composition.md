# Live world and pause transitions at the window

The comparison runs the live singleplayer lifecycle in a fresh profile.
It presents the title, launches an integrated server, renders the world as
chunks arrive, opens the pause menu, uses its Return to Game action, then
uses its disconnect action and presents the title again.

The fixture reads OpenGL's default `GL_BACK` buffer after the game blit
and before the OpenGL swap. The Vulkan readback comes from the acquired
swapchain image after the final blit. This uses the existing presentation
path, which follows the nearest, vertically flipped transfer in Minecraft
26.3's `VulkanGpuSurface.blitFromTexture`. Both windows stay hidden during
the background runs. GUI scale is automatic. Framebuffers and Vulkan
validation are enabled. Shader packs, antialiasing, and anisotropic
filtering are off.

The fixture samples consecutive frames starting at the first presentation
of each stage. It checks the title and pause menu content and confirms
terrain submissions during the initial, paused, and resumed world stages.
It also captures the standalone loading output on entry and exit.
The normal terrain benchmark runs after the lifecycle. Its samples are
counted separately from the lifecycle results below.

## Verification

At renderer commit `47a758bc`, all 784 lifecycle frames matched with zero
differing RGB pixels and zero Vulkan validation errors.

| Window | Run | Display lists | Lists with regions | VBO | VBO with regions |
| --- | --- | ---: | ---: | ---: | ---: |
| 743 × 481 | `run-amtwkcis` | 98/98 | 98/98 | 98/98 | 98/98 |
| 744 × 482 | `run-vebg60av` | 98/98 | 98/98 | 98/98 | 98/98 |

At each size, each configuration captured 16 frames each of the opening
title, initial world, pause menu, resumed world, and returned title.
The other 18 frames were 16 standalone world-loading frames, one title
frame while the local connection was pending, and one standalone loading
frame on exit.
Terrain submissions began on the third or fourth world frame and
continued throughout the world, pause, and resume samples.

Production `check.py` at docs commit `7cd762aa` rebuilt renderer
`47a758bc` without fixture overrides and matched 88/88 populated
frames, with zero differing RGB pixels and zero Vulkan validation errors
(`run-4mznovx3`).

## Reproduction

```powershell
$fixtures = 'renderer-port/local/parity/fixtures'
$env:RADIANT_LIFECYCLE_WIDTH = '743'
$env:RADIANT_LIFECYCLE_HEIGHT = '481'
python renderer-port/tools/terrain_parity.py run --init-script "$fixtures/live-window-lifecycle.init.gradle"
python "$fixtures/verify-live-window-lifecycle.py" renderer-port/local/parity/runs/run-amtwkcis 743 481
$env:RADIANT_LIFECYCLE_WIDTH = '744'
$env:RADIANT_LIFECYCLE_HEIGHT = '482'
python renderer-port/tools/terrain_parity.py run --init-script "$fixtures/live-window-lifecycle.init.gradle" --seconds 1
python "$fixtures/verify-live-window-lifecycle.py" renderer-port/local/parity/runs/run-vebg60av 744 482
```
