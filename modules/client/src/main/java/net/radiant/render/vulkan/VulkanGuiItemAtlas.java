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
import org.lwjgl.vulkan.VkPhysicalDevice;
import org.lwjgl.vulkan.VkPhysicalDeviceProperties;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

import static org.lwjgl.vulkan.VK10.VK_FORMAT_R32G32B32A32_SFLOAT;
import static org.lwjgl.vulkan.VK10.vkGetPhysicalDeviceProperties;

/** Renders extracted item models into screen-aligned slots for GUI composition. */
final class VulkanGuiItemAtlas implements AutoCloseable {
    static final int STRAIGHT_COLOR_FORMAT = VK_FORMAT_R32G32B32A32_SFLOAT;
    private static final int MINIMUM_SIZE = 512;
    private static final int COLUMNS = 3;

    private record Slot(VulkanGuiRenderer.Item item, RenderArea screen, RenderArea atlas,
                        boolean straightAlpha, boolean glintOverBackground) {}

    private final VulkanDevice device;
    private final int colorFormat, depthFormat;
    private final int subpixelScale;
    private final List<Slot> slots = new ArrayList<>();
    private VulkanTexture whiteLightmap;
    private GpuSampler sampler;
    private VulkanRenderTarget color, straightColor, depth;
    private int width, height;

    VulkanGuiItemAtlas(VulkanDevice device, VkPhysicalDevice physicalDevice, int colorFormat, int depthFormat) {
        this.device = device;
        this.colorFormat = colorFormat;
        this.depthFormat = depthFormat;
        try (var stack = MemoryStack.stackPush()) {
            var properties = VkPhysicalDeviceProperties.malloc(stack);
            vkGetPhysicalDeviceProperties(physicalDevice, properties);
            subpixelScale = 1 << properties.limits().subPixelPrecisionBits();
        }
    }

    void prepare(VulkanGuiRenderer.RenderState state, int width, int height) {
        this.width = width;
        this.height = height;
        slots.clear();
        int x = 0, y = 0, rowHeight = 0, requiredWidth = 0;
        for (var item : state.items) {
            var bounds = item.model().screenBounds(width, height);
            if (bounds.width() == 0 || bounds.height() == 0) continue;
            if (!slots.isEmpty() && slots.size() % COLUMNS == 0) {
                x = 0;
                y += rowHeight;
                rowHeight = 0;
            }
            var area = new RenderArea(x, y, bounds.width(), bounds.height());
            // Disjoint visible quads can defer their blend with the background until the atlas blit.
            boolean glintOverBackground = item.layer() == state.clippedScreenContent && item.model().hasItemGlint();
            slots.add(new Slot(item, bounds, area, item.model().hasDisjointGuiQuads(width, height, subpixelScale),
                    glintOverBackground));
            x += bounds.width();
            requiredWidth = Math.max(requiredWidth, x);
            rowHeight = Math.max(rowHeight, bounds.height());
        }
        if (slots.isEmpty()) return;
        ensureTargets(requiredWidth, y + rowHeight);
        float atlasWidth = color.view().getWidth(0);
        float atlasHeight = color.view().getHeight(0);
        // Inserting from the end preserves the sprite indices recorded during extraction.
        for (int index = slots.size() - 1; index >= 0; index--) {
            Slot slot = slots.get(index);
            RenderArea screen = slot.screen;
            RenderArea area = slot.atlas;
            var layer = slot.item.layer();
            var pipeline = slot.straightAlpha ? VulkanGuiRenderer.Pipeline.ITEM_ATLAS_STRAIGHT : VulkanGuiRenderer.Pipeline.ITEM_ATLAS;
            if (!state.inventoryEffects.isEmpty()
                    && (layer == state.carriedItem || layer == state.screenContent || layer == state.screenBackground)) {
                pipeline = slot.straightAlpha ? VulkanGuiRenderer.Pipeline.ITEM_ATLAS_STRAIGHT_DEPTH
                        : VulkanGuiRenderer.Pipeline.ITEM_ATLAS_DEPTH;
            }
            layer.add(slot.item.insertionIndex(), new VulkanGuiRenderer.Blit(pipeline, null,
                    (float) screen.x() / width, (float) (height - screen.y() - screen.height()) / height,
                    (float) (screen.x() + screen.width()) / width, (float) (height - screen.y()) / height,
                    area.x() / atlasWidth, (area.y() + area.height()) / atlasHeight,
                    (area.x() + area.width()) / atlasWidth, area.y() / atlasHeight,
                    1, 1, 1, 1, slot.glintOverBackground ? -1 : 0));
        }
    }

    TextureViewAndSampler binding(boolean straightAlpha) {
        return new TextureViewAndSampler((straightAlpha ? straightColor : color).view(), sampler);
    }

    List<ResourceHandle<RenderPassDescriptor>> addPasses(FrameGraphBuilder graph, MemoryStack stack,
                                                        ItemFeatureRenderer items, VulkanTerrainPipeline terrain,
                                                        VulkanGpuBuffer indices, VulkanTexture blockAtlas) {
        var outputs = new ArrayList<ResourceHandle<RenderPassDescriptor>>(2);
        if (slots.stream().anyMatch(slot -> !slot.straightAlpha)) {
            outputs.add(addPass(graph, stack, items, terrain, indices, blockAtlas, false));
        }
        if (slots.stream().anyMatch(Slot::straightAlpha)) {
            outputs.add(addPass(graph, stack, items, terrain, indices, blockAtlas, true));
        }
        return outputs;
    }

    private ResourceHandle<RenderPassDescriptor> addPass(FrameGraphBuilder graph, MemoryStack stack,
                                                          ItemFeatureRenderer items, VulkanTerrainPipeline terrain,
                                                          VulkanGpuBuffer indices, VulkanTexture blockAtlas,
                                                          boolean straightAlpha) {
        String name = straightAlpha ? "Straight-alpha GUI item atlas" : "GUI item atlas";
        var target = RenderPassDescriptor.builder(() -> name)
                .withColorAttachment((straightAlpha ? straightColor : color).view(), Optional.of(new Vector4f(0)))
                .withDepthAttachment(depth.view(), OptionalDouble.of(1)).build();
        var framePass = graph.addPass(name);
        var output = framePass.readsAndWrites(graph.importExternal(name, target));
        framePass.executes(() -> {
            var encoder = device.createCommandEncoder();
            var pass = (VulkanRenderPass) encoder.createRenderPass(output.get());
            try {
                for (Slot slot : slots) {
                    if (slot.straightAlpha != straightAlpha) continue;
                    try (var slotStack = stack.push()) {
                        // Preserve the source viewport and translate it by whole pixels into the slot.
                        VulkanGraphics.viewport(slotStack, pass.commandBuffer(), slot.atlas.x() - slot.screen.x(),
                                slot.atlas.y() - slot.screen.y(), width, height, slot.atlas);
                        items.drawGuiItem(pass, terrain, indices, blockAtlas, whiteLightmap,
                                slot.item.model(), slot.atlas, straightAlpha, slot.glintOverBackground);
                    }
                }
            } finally {
                encoder.submitRenderPass();
            }
        });
        return output;
    }

    private void ensureTargets(int width, int height) {
        if (color != null && color.view().getWidth(0) >= width && color.view().getHeight(0) >= height) return;
        if (color != null) {
            width = Math.max(width, color.view().getWidth(0));
            height = Math.max(height, color.view().getHeight(0));
            color.close();
            straightColor.close();
            depth.close();
            color = straightColor = depth = null;
        }
        if (sampler == null) {
            sampler = device.createSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
                    FilterMode.NEAREST, FilterMode.NEAREST, 1, OptionalDouble.empty());
            try (var stack = MemoryStack.stackPush()) {
                whiteLightmap = VulkanTexture.createTerrainTexture(device, "GUI item lightmap", 1, 1,
                        new ByteBuffer[]{stack.malloc(4).putInt(0, -1)}, FilterMode.NEAREST);
            }
        }
        width = Math.max(MINIMUM_SIZE, width);
        height = Math.max(MINIMUM_SIZE, height);
        color = RenderPearlPlatform.createTarget(device, "GUI item atlas", colorFormat, colorFormat, GpuFormat.RGBA8_UNORM,
                width, height, GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING);
        // Keep the unblended fragment color at shader precision until it reaches the GUI target.
        straightColor = RenderPearlPlatform.createTarget(device, "Straight-alpha GUI item atlas", STRAIGHT_COLOR_FORMAT,
                STRAIGHT_COLOR_FORMAT, GpuFormat.RGBA32_FLOAT,
                width, height, GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING);
        depth = RenderPearlPlatform.createTarget(device, "GUI item atlas depth", depthFormat, depthFormat, GpuFormat.D32_FLOAT,
                width, height, GpuTexture.USAGE_RENDER_ATTACHMENT);
    }

    @Override
    public void close() {
        if (depth != null) depth.close();
        if (color != null) color.close();
        if (straightColor != null) straightColor.close();
        if (whiteLightmap != null) whiteLightmap.close();
        if (sampler != null) sampler.close();
    }
}
