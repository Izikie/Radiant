package net.radiant.render.vulkan;

import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkCommandBuffer;

interface VulkanScene extends AutoCloseable {
    void initialize(VulkanDevice device, VkCommandBuffer commands);

    int depthFormat();

    void configureTarget(int colorFormat);

    default void releaseCompletedResources() {
    }

    void prepareFrame();

    default void recordUploads(MemoryStack stack, VkCommandBuffer commands) {
    }

    default void recordOffscreen(MemoryStack stack, VkCommandBuffer commands, int width, int height) {
    }

    void recordMainTarget(MemoryStack stack, VkCommandBuffer commands, VulkanRenderTarget color, VulkanRenderTarget depth, Runnable clearTarget);

    @Override
    void close();
}
