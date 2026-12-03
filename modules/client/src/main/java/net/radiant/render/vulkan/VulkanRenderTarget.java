package net.radiant.render.vulkan;

import com.mojang.renderpearl.backend.vulkan.VulkanGpuTexture;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTextureView;

record VulkanRenderTarget(VulkanGpuTexture texture, VulkanGpuTextureView view) implements AutoCloseable {
    long image() {
        return texture.vkImage();
    }

    @Override
    public void close() {
        view.close();
        texture.close();
    }
}
