# Spectator player outlines

`RenderGlobal.renderEntities` draws eligible players into the 1.8.9 outline framebuffer with `GL_ALWAYS`. The outline branch in `RendererLivingEntity.renderModel` used to bypass `ModelCapture.LIVING`. It now submits the posed model parts to a dedicated outline batch. The silhouette uses the current OpenGL team color, with skin and lightmap texturing disabled. An invisible player that the spectator can see uses the legacy white tint and source-alpha blending.

In 26.3, `LevelRenderer.executeOutline` draws ordered feature submissions to a depthless color target. The post chain runs Sobel, horizontal blur, vertical blur and a blit through a swap target before `GameRenderer` composites the result over the world and first-person rendering. Radiant follows that sequence through RenderPearl. It uses the 1.8.9 nearest-sampled, five-tap blur on each axis, averages RGB, sums alpha and uses the legacy source-alpha blend for the post blit. The 26.3 composite blend preserves destination alpha. The OpenGL comparison replays the original composite over its same-frame reference.

The 1.8.9 shader blend cache can leave Sobel blending disabled after the preceding frame's blit. Sobel RGB contributes to the blur even where its alpha is zero in this case. Radiant captures the effective OpenGL blend state after shader setup and uses the corresponding Vulkan pipeline. The outline and swap targets clear to transparent black.

At `5f5734e4`, the fixture matched 183/183 populated frames at 854 × 480 in `run-cfex0v16`, with zero differing RGB pixels and zero Vulkan validation errors across all four configurations. Each mode matched ten frames with a green player in view and a red player behind an opaque quartz wall, including the first frame with Sobel blending enabled. It also matched nine frames with invisibility enabled on the occluded player. The OpenGL composite changed 4,458–4,666 pixels per colored-outline frame and 4,876–4,994 per frame in the invisibility phase. The baseline, players with the outline key released, and post-release phases matched as well.

The local fixture uses `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/spectator-outlines.init.gradle --warmup 1 --seconds 2`.

After restoring production classes, `check.py` matched 107/107 populated frames at `5f5734e4` in `run-pcm8ldua` across all four configurations, with zero differing RGB pixels and zero Vulkan validation errors.
