package net.radiant.render.vulkan;

import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.framegraph.FramePass;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.resource.ResourceHandle;
import com.mojang.renderpearl.api.commands.RenderPass.RenderArea;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPass;
import org.joml.Matrix4fc;
import org.joml.Vector4fc;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkFormatProperties;
import org.lwjgl.vulkan.VkPhysicalDevice;
import org.lwjgl.vulkan.VkQueue;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.OptionalDouble;

import static org.lwjgl.system.MemoryUtil.memFree;
import static org.lwjgl.vulkan.VK10.*;

final class VulkanTerrainScene implements VulkanScene {
    private final VulkanAtlasUpdates atlasUpdates = new VulkanAtlasUpdates();
    private VulkanDevice renderDevice;
    private VkPhysicalDevice physicalDevice;
    private VkDevice device;
    private VkQueue queue;
    private VkCommandBuffer commands;
    private int depthFormat;
    private VulkanTerrainMeshes meshes;
    private VulkanTerrainPipeline pipeline;
    private VulkanSkyBackground skyPipeline;
    private VulkanCelestialPipeline celestial;
    private VulkanCloudPipeline cloudPipeline;
    private VulkanBlockOutlinePipeline outlinePipeline;
    private VulkanEntityOutlines entityOutlines;
    boolean blendOutlineEdges;
    final VulkanBlockOutlinePipeline.State outline = new VulkanBlockOutlinePipeline.State();
    private VulkanBlockDamagePipeline damagePipeline;
    final VulkanBlockDamagePipeline.State damage = new VulkanBlockDamagePipeline.State();
    private ItemFeatureRenderer itemRenderer;
    final ItemFeatureRenderer.Submissions items = new ItemFeatureRenderer.Submissions();
    private VulkanGuiRenderer guiRenderer;
    private VulkanTitlePanorama panorama;
    private VulkanGuiItemAtlas guiItemAtlas;
    private VulkanGuiEntityRenderer guiEntityRenderer;
    final VulkanGuiRenderer.RenderState gui = new VulkanGuiRenderer.RenderState();
    private VulkanParticlePipeline particlePipeline;
    final VulkanParticlePipeline.State particles = new VulkanParticlePipeline.State();
    private VulkanWorldBorderPipeline borderPipeline;
    final VulkanWorldBorderPipeline.State border = new VulkanWorldBorderPipeline.State();
    private VulkanWeatherPipeline weatherPipeline;
    final VulkanWeatherPipeline.State weather = new VulkanWeatherPipeline.State();
    final VulkanCloudPipeline.State clouds = new VulkanCloudPipeline.State();
    private VulkanGpuBuffer quadIndices;
    VulkanSkyBackground.Stars stars;
    final VulkanCelestialPipeline.Body sun = new VulkanCelestialPipeline.Body(true);
    final VulkanCelestialPipeline.Body moon = new VulkanCelestialPipeline.Body(false);
    int sourceWidth, sourceHeight;
    VulkanSkyBackground.Twilight twilight;
    VulkanSkyBackground.State upperSky, lowerSky;
    private VulkanTexture atlas;
    private VulkanTexture lightmap;
    private final VulkanAtlasUpdates lightUpdates = new VulkanAtlasUpdates();
    private Atlas pendingAtlas;
    private float[] mipWeights;
    private Frame frame;
    private int[] itemLightmap;
    private int drawCalls;
    private int quads;
    private int cutoutQuads;
    private int translucentQuads;

    @Override
    public void initialize(VulkanDevice renderDevice, VkCommandBuffer commands) {
        this.renderDevice = renderDevice;
        this.device = renderDevice.vkDevice();
        this.physicalDevice = device.getPhysicalDevice();
        this.queue = renderDevice.graphicsQueue().vkQueue();
        this.commands = commands;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkFormatProperties properties = VkFormatProperties.malloc(stack);
            for (int format : new int[]{VK_FORMAT_X8_D24_UNORM_PACK32, VK_FORMAT_D32_SFLOAT, VK_FORMAT_D16_UNORM}) {
                vkGetPhysicalDeviceFormatProperties(physicalDevice, format, properties);
                if ((properties.optimalTilingFeatures() & VK_FORMAT_FEATURE_DEPTH_STENCIL_ATTACHMENT_BIT) != 0) {
                    depthFormat = format;
                    break;
                }
            }
            if (depthFormat == VK_FORMAT_UNDEFINED) throw new IllegalStateException("No terrain depth format available");
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            lightmap = VulkanTexture.createTerrainTexture(renderDevice, "Terrain lightmap", 16, 16,
                    new ByteBuffer[]{stack.calloc(1024)}, FilterMode.LINEAR);
        }
        quadIndices = VulkanQuadIndices.create(renderDevice, VulkanQuadIndices.CAPACITY);
        meshes = new VulkanTerrainMeshes(renderDevice);
    }

    VulkanTerrainMeshes.Slice upload(ByteBuffer data) {
        return meshes.upload(data);
    }

    void retire(VulkanTerrainMeshes.Slice slice) {
        meshes.retire(slice);
    }

    void setAtlas(Atlas snapshot) {
        if (pendingAtlas != null) {
            pendingAtlas.close();
        }
        pendingAtlas = snapshot;
        atlasUpdates.clear();
    }

    void updateSprite(String name, int x, int y, int width, int height, int[][] pixels) {
        atlasUpdates.update(name, x, y, width, height, pixels);
    }

    @Override
    public void recordUploads(MemoryStack stack, VkCommandBuffer commands) {
        lightUpdates.record(stack, physicalDevice, device, commands, lightmap);
        if (atlas != null) {
            atlasUpdates.record(stack, physicalDevice, device, commands, atlas);
        }
    }

    @Override
    public int depthFormat() {
        return depthFormat;
    }

    @Override
    public void configureTarget(int colorFormat) {
        if (pipeline != null) {
            pipeline.close();
        }
        if (skyPipeline != null) skyPipeline.close();
        skyPipeline = new VulkanSkyBackground(renderDevice);
        skyPipeline.initialize(colorFormat, depthFormat());
        if (celestial != null) celestial.close();
        celestial = new VulkanCelestialPipeline(renderDevice);
        celestial.initialize(colorFormat, depthFormat());
        if (cloudPipeline != null) cloudPipeline.close();
        cloudPipeline = new VulkanCloudPipeline(renderDevice);
        cloudPipeline.initialize(colorFormat, depthFormat());
        if (outlinePipeline != null) outlinePipeline.close();
        outlinePipeline = new VulkanBlockOutlinePipeline(renderDevice);
        outlinePipeline.initialize(colorFormat, depthFormat());
        if (entityOutlines != null) entityOutlines.close();
        entityOutlines = new VulkanEntityOutlines(renderDevice, colorFormat);
        if (damagePipeline != null) damagePipeline.close();
        damagePipeline = new VulkanBlockDamagePipeline(renderDevice);
        damagePipeline.initialize(colorFormat, depthFormat());
        if (weatherPipeline != null) weatherPipeline.close();
        weatherPipeline = new VulkanWeatherPipeline(renderDevice);
        weatherPipeline.initialize(colorFormat, depthFormat());
        if (borderPipeline != null) borderPipeline.close();
        borderPipeline = new VulkanWorldBorderPipeline(renderDevice);
        borderPipeline.initialize(colorFormat, depthFormat());
        pipeline = new VulkanTerrainPipeline(renderDevice);
        pipeline.initialize(colorFormat, depthFormat());
        if (itemRenderer != null) itemRenderer.close();
        itemRenderer = new ItemFeatureRenderer(renderDevice, colorFormat, depthFormat());
        if (particlePipeline != null) particlePipeline.close();
        particlePipeline = new VulkanParticlePipeline(renderDevice);
        particlePipeline.initialize(colorFormat, depthFormat());
        if (guiRenderer != null) guiRenderer.close();
        guiRenderer = new VulkanGuiRenderer(renderDevice, colorFormat, depthFormat());
        if (panorama == null) panorama = new VulkanTitlePanorama(renderDevice);
        if (guiItemAtlas != null) guiItemAtlas.close();
        guiItemAtlas = new VulkanGuiItemAtlas(renderDevice, physicalDevice, colorFormat, depthFormat());
        if (guiEntityRenderer != null) guiEntityRenderer.close();
        guiEntityRenderer = new VulkanGuiEntityRenderer(renderDevice, colorFormat, depthFormat());
        if (atlas != null) {
            pipeline.setMipmapFilter(mipWeights);
            pipeline.bindTextures(atlas, lightmap);
        }
    }

    void setFrame(Frame frame, int[] itemLightmap) {
        this.frame = frame;
        this.itemLightmap = itemLightmap;
        drawCalls = 0;
        quads = 0;
        cutoutQuads = 0;
        translucentQuads = 0;
    }

    @Override
    public void releaseCompletedResources() {
        meshes.releaseRetired();
    }

    @Override
    public void prepareFrame() {
        itemRenderer.prepare(items, gui);
        if (gui.panorama != null) panorama.prepare(gui.panorama);
        guiRenderer.prepare(gui, guiItemAtlas, guiEntityRenderer, sourceWidth, sourceHeight);
        if (!particles.isEmpty()) particlePipeline.prepare(particles);
        if (border.vertices != null) borderPipeline.prepare(border);
        if (!weather.isEmpty()) weatherPipeline.prepare(weather);
        if (clouds.visible) cloudPipeline.prepare(clouds);
        Atlas snapshot = pendingAtlas;
        pendingAtlas = null;
        if (snapshot != null) {
            try (snapshot) {
                VulkanTexture replacement = VulkanTexture.createTerrainTexture(renderDevice, "Terrain atlas",
                        snapshot.width, snapshot.height, snapshot.levels, FilterMode.NEAREST);
                if (atlas != null) atlas.close();
                atlas = replacement;
                mipWeights = snapshot.mipWeights;
                pipeline.setMipmapFilter(mipWeights);
                pipeline.bindTextures(atlas, lightmap);
            }
        }
        int[] lighting = frame != null ? frame.lightmap : itemLightmap;
        if (lighting == null) lighting = particles.lightmap;
        if (lighting == null) lighting = weather.lightmap;
        if (lighting != null) lightUpdates.update("lightmap", 0, 0, 16, 16, new int[][]{lighting});
        if (frame != null && atlas != null) {
            pipeline.updateFrame(frame.fog);
        }
    }

    @Override
    public void recordMainTarget(MemoryStack stack, VulkanRenderTarget color, VulkanRenderTarget depth, Runnable clearTarget) {
        int width = color.view().getWidth(0);
        int height = color.view().getHeight(0);
        float scale = Math.min((float) width / sourceWidth, (float) height / sourceHeight);
        int viewWidth = Math.clamp(Math.round(sourceWidth * scale), 1, width);
        int viewHeight = Math.clamp(Math.round(sourceHeight * scale), 1, height);
        var view = new RenderArea((width - viewWidth) / 2, (height - viewHeight) / 2, viewWidth, viewHeight);

        var target = RenderPassDescriptor.builder(() -> "Main")
                .withColorAttachment(color.view()).withDepthAttachment(depth.view()).build();

        FrameGraphBuilder graph = new FrameGraphBuilder();
        ResourceHandle<RenderPassDescriptor> mainTarget = graph.importExternal("main", target);
        FramePass clear = graph.addPass("clear");
        ResourceHandle<RenderPassDescriptor> worldTarget = clear.readsAndWrites(mainTarget);
        clear.executes(clearTarget);
        if (upperSky != null || lowerSky != null || twilight != null || sun.visible || moon.visible || stars != null) {
            FramePass sky = graph.addPass("sky");
            worldTarget = sky.readsAndWrites(worldTarget);
            sky.executes(() -> drawSky(stack, color, depth, view));
        }
        FramePass main = graph.addPass("main");
        ResourceHandle<RenderPassDescriptor> mainOutput = main.readsAndWrites(worldTarget);
        main.executes(() -> {
            var encoder = renderDevice.createCommandEncoder();
            var pass = (VulkanRenderPass) encoder.createRenderPass(mainOutput.get());
            try {
                VkCommandBuffer commands = pass.commandBuffer();
                VulkanGraphics.viewport(stack, commands, view.x(), view.y(), viewWidth, viewHeight);
                drawMain(stack, pass, view);
            } finally {
                encoder.submitRenderPass();
            }
        });
        ResourceHandle<RenderPassDescriptor> hudTarget = mainOutput;
        if (atlas != null) {
            int handVertex = items.drops.vertexCount() + items.litParticles.vertexCount();
            int screenVertex = handVertex + items.firstPersonItems.vertexCount();
            int crosshairVertex = screenVertex + items.screenEffects.vertexCount();
            ResourceHandle<VulkanRenderTarget> filteredOutline = null;
            if (!items.entityOutlines.isEmpty()) {
                int outlineVertex = crosshairVertex + items.debugCrosshair.vertexCount();
                filteredOutline = entityOutlines.addPostChain(graph, stack, view, mainOutput, blendOutlineEdges,
                        (pass, area) -> itemRenderer.draw(pass, pipeline, quadIndices, atlas, lightmap,
                                items.entityOutlines, outlineVertex, area));
            }
            if (!items.firstPersonItems.isEmpty()) {
                FramePass hand = graph.addPass("item in hand");
                hudTarget = hand.readsAndWrites(hudTarget);
                hand.executes(() -> drawHudBatch(stack, color, depth, view, "Item in hand", OptionalDouble.of(1.0),
                        items.firstPersonItems, handVertex));
            }
            if (!items.screenEffects.isEmpty()) {
                FramePass screen = graph.addPass("screen effects");
                hudTarget = screen.readsAndWrites(hudTarget);
                OptionalDouble clearDepth = items.firstPersonItems.isEmpty() ? OptionalDouble.of(1.0) : OptionalDouble.empty();
                screen.executes(() -> drawHudBatch(stack, color, depth, view, "Screen effects", clearDepth,
                        items.screenEffects, screenVertex));
            }
            if (!items.debugCrosshair.isEmpty()) {
                FramePass crosshair = graph.addPass("3d crosshair");
                hudTarget = crosshair.readsAndWrites(hudTarget);
                OptionalDouble clearDepth = items.firstPersonItems.isEmpty() && items.screenEffects.isEmpty()
                        ? OptionalDouble.of(1.0) : OptionalDouble.empty();
                crosshair.executes(() -> drawHudBatch(stack, color, depth, view, "3d crosshair", clearDepth,
                        items.debugCrosshair, crosshairVertex));
            }
            if (filteredOutline != null) {
                hudTarget = entityOutlines.addComposite(graph, stack, view, hudTarget, color, filteredOutline);
            }
        }
        if (!gui.blits.isEmpty()) {
            var itemAtlases = guiItemAtlas.addPasses(graph, stack, itemRenderer, pipeline, quadIndices, atlas);
            var panoramaOutput = gui.panorama == null ? null : panorama.addPass(graph, stack, quadIndices, gui.panorama);
            FramePass guiPass = graph.addPass("GUI before blur");
            if (panoramaOutput != null) guiPass.reads(panoramaOutput);
            for (var itemAtlas : itemAtlases) guiPass.reads(itemAtlas);
            if (!guiEntityRenderer.isEmpty()) {
                guiPass.reads(guiEntityRenderer.addPass(graph, stack, itemRenderer, pipeline, quadIndices, atlas, lightmap));
            }
            var guiTarget = guiPass.readsAndWrites(hudTarget);
            guiPass.executes(() -> {
                var encoder = renderDevice.createCommandEncoder();
                var descriptor = guiTarget.get();
                if (!gui.inventoryEffects.isEmpty()) {
                    descriptor = new RenderPassDescriptor(descriptor.label(), descriptor.colorAttachments(),
                            new RenderPassDescriptor.Attachment<>(depth.view(), OptionalDouble.of(1.0)), descriptor.renderArea());
                }
                var pass = (VulkanRenderPass) encoder.createRenderPass(descriptor);
                try {
                    VulkanGraphics.viewport(stack, pass.commandBuffer(), view.x(), view.y(), view.width(), view.height());
                    guiRenderer.draw(gui, pass, quadIndices, atlas, guiItemAtlas, guiEntityRenderer, panorama, stack, view);
                } finally {
                    encoder.submitRenderPass();
                }
            });
        }
        graph.execute(GraphicsResourceAllocator.UNPOOLED);
    }

    private void drawSky(MemoryStack stack, VulkanRenderTarget color, VulkanRenderTarget depth, RenderArea view) {
        var encoder = renderDevice.createCommandEncoder();
        celestial.prepare(encoder, sun);
        celestial.prepare(encoder, moon);
        if (stars != null) skyPipeline.prepareStars(stars);
        var sky = RenderPassDescriptor.builder(() -> "Sky")
                .withColorAttachment(color.view()).withDepthAttachment(depth.view()).withRenderArea(view).build();
        var pass = (VulkanRenderPass) encoder.createRenderPass(sky);
        try {
            VkCommandBuffer commands = pass.commandBuffer();
            VulkanGraphics.viewport(stack, commands, view.x(), view.y(), view.width(), view.height());
            if (upperSky != null) skyPipeline.draw(pass, upperSky);
            if (twilight != null) skyPipeline.drawTwilight(pass, twilight);
            celestial.draw(pass, sun);
            celestial.draw(pass, moon);
            if (stars != null) skyPipeline.drawStars(pass, stars);
            if (lowerSky != null) skyPipeline.draw(pass, lowerSky);
        } finally {
            encoder.submitRenderPass();
        }
    }

    private void drawHudBatch(MemoryStack stack, VulkanRenderTarget color, VulkanRenderTarget depth, RenderArea view,
                              String name, OptionalDouble clearDepth, ItemFeatureRenderer.Batch batch, int firstVertex) {
        var descriptor = RenderPassDescriptor.builder(() -> name)
                .withColorAttachment(color.view()).withDepthAttachment(depth.view(), clearDepth).build();
        var encoder = renderDevice.createCommandEncoder();
        var pass = (VulkanRenderPass) encoder.createRenderPass(descriptor);
        try {
            VulkanGraphics.viewport(stack, pass.commandBuffer(), view.x(), view.y(), view.width(), view.height());
            itemRenderer.draw(pass, pipeline, quadIndices, atlas, lightmap, batch, firstVertex, view);
        } finally {
            encoder.submitRenderPass();
        }
    }

    private void drawMain(MemoryStack stack, VulkanRenderPass pass, RenderArea view) {
        if (clouds.visible && !clouds.afterTerrain) cloudPipeline.draw(stack, pass, quadIndices, clouds);
        drawTerrainAndWeather(stack, pass, view);
        if (clouds.visible && clouds.afterTerrain) cloudPipeline.draw(stack, pass, quadIndices, clouds);
    }

    private void drawTerrainAndWeather(MemoryStack stack, VulkanRenderPass pass, RenderArea view) {
        boolean terrain = frame != null && atlas != null;
        if (terrain && !frame.opaque.isEmpty()) {
            drawCalls = pipeline.drawOpaque(pass, quadIndices, frame.opaque, atlas, lightmap);
        }
        if (!items.drops.isEmpty() && atlas != null) {
            itemRenderer.draw(pass, pipeline, quadIndices, atlas, lightmap, items.drops, 0, view);
        }
        if (outline.bounds != null) outlinePipeline.draw(stack, pass, outline, view);
        if (damage.vertices != null && atlas != null) damagePipeline.draw(stack, pass, quadIndices, atlas, damage);
        if (!items.litParticles.isEmpty() && atlas != null) {
            itemRenderer.draw(pass, pipeline, quadIndices, atlas, lightmap, items.litParticles, items.drops.vertexCount(), view);
        }
        if (!particles.isEmpty()) particlePipeline.draw(stack, pass, pipeline, quadIndices, atlas, lightmap, particles);
        if (!weather.isEmpty()) weatherPipeline.draw(stack, pass, quadIndices, lightmap, weather);
        if (border.vertices != null) borderPipeline.draw(stack, pass, quadIndices, border);
        if (!terrain) return;
        if (!frame.translucent.isEmpty()) {
            drawCalls += pipeline.drawTranslucent(pass, quadIndices, frame.translucent, atlas, lightmap);
        }
        for (Draw draw : frame.opaque) {
            quads += draw.mesh.quads();
            if (draw.layer != 0) {
                cutoutQuads += draw.mesh.quads();
            }
        }
        for (Draw draw : frame.translucent) {
            translucentQuads += draw.mesh.quads();
        }
        quads += translucentQuads;
    }

    int drawCalls() {
        return drawCalls;
    }

    int quads() {
        return quads;
    }

    int cutoutQuads() {
        return cutoutQuads;
    }

    int translucentQuads() {
        return translucentQuads;
    }

    @Override
    public void close() {
        if (guiRenderer != null) guiRenderer.close();
        if (guiItemAtlas != null) guiItemAtlas.close();
        if (guiEntityRenderer != null) guiEntityRenderer.close();
        if (entityOutlines != null) entityOutlines.close();
        if (itemRenderer != null) itemRenderer.close();
        if (particlePipeline != null) particlePipeline.close();
        if (damagePipeline != null) damagePipeline.close();
        if (outlinePipeline != null) outlinePipeline.close();
        if (celestial != null) celestial.close();
        if (cloudPipeline != null) cloudPipeline.close();
        if (weatherPipeline != null) weatherPipeline.close();
        if (borderPipeline != null) borderPipeline.close();
        setAtlas(null);
        lightUpdates.close();
        atlasUpdates.close();
        if (skyPipeline != null) skyPipeline.close();
        if (lightmap != null) lightmap.close();
        if (pipeline != null) pipeline.close();
        if (atlas != null) atlas.close();
        if (meshes != null) meshes.close();
        if (panorama != null) panorama.close();
        if (quadIndices != null) quadIndices.close();
    }

    record Frame(int[] lightmap, Fog fog, List<Draw> opaque, List<Draw> translucent) {
    }

    record Fog(float red, float green, float blue, float mode, float start, float end, float density) {
    }

    record Draw(VulkanTerrainMeshes.Slice mesh, Matrix4fc transform, Vector4fc eyeZ, int layer, boolean mipmapped) {
    }

    record Atlas(int width, int height, ByteBuffer[] levels, float[] mipWeights) implements AutoCloseable {
        @Override
        public void close() {
            for (ByteBuffer level : levels) {
                memFree(level);
            }
        }
    }
}
