package net.radiant.render.vulkan;

import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.resource.ResourceHandle;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.RenderPass.RenderArea;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPass;
import com.mojang.renderpearl.util.TextureViewAndSampler;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;

import java.util.Optional;
import java.util.OptionalDouble;

final class VulkanGuiEntityRenderer implements AutoCloseable {
    private final VulkanDevice device;
    private final int colorFormat, depthFormat;
    private VulkanRenderTarget color, depth;
    private GpuSampler sampler;
    private ItemFeatureRenderer.Batch model;
    private RenderArea bounds;
    private RenderArea viewport;
    private boolean book;

    VulkanGuiEntityRenderer(VulkanDevice device, int colorFormat, int depthFormat) {
        this.device = device;
        this.colorFormat = colorFormat;
        this.depthFormat = depthFormat;
    }

    void prepare(VulkanGuiRenderer.RenderState state, int width, int height) {
        model = state.entity;
        bounds = null;
        if (model == null) return;
        // The legacy preview can extend past its backdrop, including held items and armor.
        book = state.entityViewport != null;
        viewport = book ? state.entityViewport : new RenderArea(0, 0, width, height);
        var screen = model.screenBounds(viewport, width, height);
        if (screen.width() == 0 || screen.height() == 0) return;
        bounds = screen;
        ensureTargets(screen.width(), screen.height());

        float u = (float) screen.width() / color.view().getWidth(0);
        float v = (float) screen.height() / color.view().getHeight(0);
        float left = (float) screen.x() / width;
        float top = (float) (height - screen.y() - screen.height()) / height;
        float right = (float) (screen.x() + screen.width()) / width;
        float bottom = (float) (height - screen.y()) / height;
        int index = state.entityBlitIndex < 0 ? state.entityLayer.size() : state.entityBlitIndex;
        state.entityLayer.add(index, new VulkanGuiRenderer.Blit(VulkanGuiRenderer.Pipeline.PICTURE_IN_PICTURE, null,
                left, top, right, bottom, 0, book ? 0 : v, u, book ? v : 0, 1, 1, 1, 1, 0));
        if (book) {
            // The legacy title tests at GUI depth against the perspective book.
            state.screenLabels.add(new VulkanGuiRenderer.Blit(VulkanGuiRenderer.Pipeline.PICTURE_IN_PICTURE_FOREGROUND,
                    null, left, top, right, bottom, 0, 0, u, v, 1, 1, 1, 1, 0));
        }
    }

    boolean isEmpty() {
        return bounds == null;
    }

    TextureViewAndSampler binding() {
        return new TextureViewAndSampler(color.view(), sampler);
    }

    TextureViewAndSampler depthBinding() {
        return new TextureViewAndSampler(depth.view(), sampler);
    }

    ResourceHandle<RenderPassDescriptor> addPass(FrameGraphBuilder graph, MemoryStack stack,
                                                 ItemFeatureRenderer items, VulkanTerrainPipeline terrain,
                                                 VulkanGpuBuffer indices, VulkanTexture atlas, VulkanTexture lightmap) {
        var target = RenderPassDescriptor.builder(() -> "GUI entity picture in picture")
                .withColorAttachment(color.view(), Optional.of(new Vector4f(0)))
                .withDepthAttachment(depth.view(), OptionalDouble.of(1)).build();
        var framePass = graph.addPass("GUI entity picture in picture");
        var output = framePass.readsAndWrites(graph.importExternal("GUI entity picture in picture", target));
        framePass.executes(() -> {
            var encoder = device.createCommandEncoder();
            var pass = (VulkanRenderPass) encoder.createRenderPass(output.get());
            try {
                var area = new RenderArea(0, 0, bounds.width(), bounds.height());
                int viewportY = viewport.y() - bounds.y();
                VulkanGraphics.viewport(stack, pass.commandBuffer(), viewport.x() - bounds.x(),
                        book ? bounds.height() - viewportY : viewportY,
                        viewport.width(), book ? -viewport.height() : viewport.height(), area);
                items.drawGuiEntity(pass, terrain, indices, atlas, lightmap, model, area);
            } finally {
                encoder.submitRenderPass();
            }
        });
        return output;
    }

    private void ensureTargets(int width, int height) {
        if (color != null) {
            int currentWidth = color.view().getWidth(0);
            int currentHeight = color.view().getHeight(0);
            if (currentWidth >= width && currentHeight >= height) return;
            width = Math.max(width, currentWidth);
            height = Math.max(height, currentHeight);
            color.close();
            depth.close();
        }
        if (sampler == null) {
            sampler = device.createSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
                    FilterMode.NEAREST, FilterMode.NEAREST, 1, OptionalDouble.empty());
        }
        color = RenderPearlPlatform.createTarget(device, "GUI entity color", colorFormat, colorFormat, GpuFormat.RGBA8_UNORM,
                width, height, GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING);
        depth = RenderPearlPlatform.createTarget(device, "GUI entity depth", depthFormat, depthFormat, GpuFormat.D32_FLOAT,
                width, height, GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING);
    }

    @Override
    public void close() {
        if (depth != null) depth.close();
        if (color != null) color.close();
        if (sampler != null) sampler.close();
    }
}
