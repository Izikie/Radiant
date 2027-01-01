# Minecraft 26.3 rendering reference

Use this map to find the Radiant code that serves the same responsibility. Modern classes may split one legacy renderer across several passes.

| 26.3 source | Radiant entry points |
| --- | --- |
| `net.minecraft.client.renderer.GameRenderer`, `LevelRenderer` | `EntityRenderer.renderWorldPass`, `RenderGlobal` |
| `renderer.chunk.SectionRenderDispatcher`, `SectionCompiler`, `CompiledSectionMesh` | `ChunkRenderDispatcher`, `ChunkRenderWorker`, `RenderChunk`, `CompiledChunk` |
| `renderer.chunk.ChunkSectionsToRender`, `ChunkSectionLayer` | `RenderGlobal.renderBlockLayer`, `TerrainDrawSubmitter`, `RenderLayer` |
| `renderer.SkyRenderer`, `renderer.state.level.SkyRenderState` | `RenderGlobal.renderSky`, `generateSky`, `generateSky2`, `generateStars`. Vulkan draws the upper and lower sky planes from `VulkanSkyBackground.State`. |
| `renderer.SkyRenderer.renderSunriseAndSunset` | `RenderGlobal.drawTwilight` supplies the transformed, colored fan to `VulkanSkyBackground.drawTwilight` between the sky planes. |
| `renderer.SkyRenderer.renderSun`, `renderMoon` | `RenderGlobal.drawCelestialBody` supplies the sun or moon quad, including Radiant's moon-phase UVs. `VulkanCelestialPipeline` draws each with its bound texture and rain-dependent color. |
| `renderer.SkyRenderer.renderStars` | `RenderGlobal.renderStars` builds Radiant's seeded star quads. `VulkanSkyBackground.drawStars` draws that mesh with the celestial transform, star brightness and shared quad indices. |
| `renderer.CloudRenderer.prepare`, `render` | `RenderGlobal.renderClouds` and `renderCloudsFancy` build the display-list geometry. `VulkanCloudPipeline` draws fast clouds once and fancy clouds in depth and color passes, using Radiant's translation, projection, fog and texture. |
| `renderer.WeatherEffectRenderer.prepare`, `render` | `EntityRenderer.renderRainSnow` supplies Radiant's lightmapped rain and snow column batches in draw order. `VulkanWeatherPipeline` draws them between opaque and translucent terrain. |
| `renderer.LevelRenderer.submitBlockOutline` | `RenderGlobal.drawSelectionBox` supplies the selected bounds. `VulkanBlockOutlinePipeline` draws their edges with the world depth buffer. |
| `renderer.LevelRenderer.submitBlockDestroyAnimation` | `RenderGlobal.drawBlockDamageTexture` supplies baked block quads with crack-stage sprite UVs. `VulkanBlockDamagePipeline` draws them after the selection outline. |
| `renderer.WorldBorderRenderer.prepare`, `render` | `RenderGlobal.renderWorldBorder` supplies the visible sides, scroll phase and fade. `VulkanWorldBorderPipeline` draws the prepared mesh after precipitation and before translucent terrain. |
| `renderer.texture.TextureAtlas` | `TextureMap`, `VulkanTerrainPreview.captureAtlas`, `VulkanAtlasUpdates` |
| `com.mojang.blaze3d.pipeline.RenderTarget`, `platform.Window` | `Framebuffer`, `Display`, `OpenGlWindowBlit`, `VulkanRenderTarget`, `VulkanPresenter` |
| `com.mojang.renderpearl.api.commands.CommandEncoder`, `api.pipeline.RenderPipeline`, `backend.opengl.GlDevice`, `backend.vulkan.VulkanDevice` | `OpenGlTerrainDrawSubmitter`, `VulkanTerrainDrawSubmitter`, `VulkanTerrainScene`, `VulkanTerrainPipeline`, `VulkanPresenter` |

Run the extractor from the repository root. It downloads the 26.3 client JAR (SHA-1
`e877b6a07acd633fb3bb475002175cec036e7b87`) and Vineflower 1.12.0 if they are missing, decompiles the render classes and
writes `renderer-port/local/reference/symbols.md`, one line per type, method and constructor with its file and line.

```sh
python renderer-port/tools/extract_reference.py
rg -n extractRenderState renderer-port/local/reference/symbols.md
```

If a download fails, copy `versions/26.3/26.3.jar` from the launcher directory (Windows `%APPDATA%\.minecraft`, macOS
`~/Library/Application Support/minecraft`, Linux `~/.minecraft`) to `renderer-port/local/reference/jars/26.3.jar`, and
use an existing decompiler from [Vineflower releases](https://github.com/Vineflower/vineflower/releases) with
`--decompiler <path>`. The extractor verifies both default JARs, including cached copies. If a default file fails
verification, replace it with the pinned version or move it aside and rerun. A custom decompiler is your responsibility.

`--map-only` rebuilds the symbol map from existing sources. A full extraction replaces the generated source tree,
so keep any manually decompiled classes elsewhere. A failed recovery leaves backups in
`renderer-port/local/reference/.extract-lock/`. If a run is interrupted, check for a running extractor and inspect
that directory before removing a stale lock.
