package net.radiant.render.vulkan;

import com.mojang.renderpearl.backend.vulkan.VulkanGpuTexture;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTextureView;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkRenderingAttachmentInfo;

import static org.lwjgl.vulkan.VK10.*;

record VulkanRenderTarget(VulkanGpuTexture texture, VulkanGpuTextureView view) implements AutoCloseable {
    long image() {
        return texture.vkImage();
    }

    VkRenderingAttachmentInfo attachment(VkRenderingAttachmentInfo info) {
        return info.sType$Default().imageView(view.vkImageView()).imageLayout(VK_IMAGE_LAYOUT_GENERAL)
                .loadOp(VK_ATTACHMENT_LOAD_OP_LOAD).storeOp(VK_ATTACHMENT_STORE_OP_STORE);
    }

    VkRenderingAttachmentInfo attachment(MemoryStack stack) {
        return attachment(VkRenderingAttachmentInfo.calloc(stack));
    }

    @Override
    public void close() {
        view.close();
        texture.close();
    }
}
