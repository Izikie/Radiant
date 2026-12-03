package net.radiant.render.vulkan;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuSampler;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTexture;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTextureView;
import com.mojang.renderpearl.util.TextureViewAndSampler;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;

import java.nio.ByteBuffer;
import java.nio.LongBuffer;
import java.util.OptionalDouble;

import static org.lwjgl.vulkan.VK10.*;

final class VulkanTexture implements AutoCloseable {
    private final VkDevice device;
    private long image;
    private long imageMemory;
    private long view;
    private long sampler;
    private int mipLevels;
    private VulkanGpuTexture renderPearlImage;
    private VulkanGpuTextureView renderPearlView;
    private VulkanGpuSampler renderPearlSampler;

    VulkanTexture(VkDevice device) {
        this.device = device;
    }

    static VulkanTexture createTerrainTexture(VulkanDevice device, String name, int width, int height,
                                              ByteBuffer[] levels, FilterMode filter) {
        return createSampled(device, name, width, height, levels, filter, AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE);
    }

    static VulkanTexture createSampled(VulkanDevice device, String name, int width, int height, ByteBuffer[] levels,
                                       FilterMode filter, AddressMode wrapU, AddressMode wrapV) {
        VulkanTexture texture = new VulkanTexture(device.vkDevice());
        try {
            texture.mipLevels = levels.length;
            texture.renderPearlImage = (VulkanGpuTexture) device.createTexture(name,
                    GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM,
                    width, height, 1, levels.length);
            texture.renderPearlView = (VulkanGpuTextureView) device.createTextureView(texture.renderPearlImage, 0, levels.length);
            texture.renderPearlSampler = (VulkanGpuSampler) device.createSampler(
                    wrapU, wrapV, filter, filter, 1, OptionalDouble.of(levels.length - 1));
            texture.image = texture.renderPearlImage.vkImage();
            texture.view = texture.renderPearlView.vkImageView();
            texture.sampler = texture.renderPearlSampler.vkSampler();
            var encoder = device.createCommandEncoder();
            for (int level = 0; level < levels.length; level++) {
                encoder.writeToTexture(texture.renderPearlImage, levels[level], level, 0, 0, 0,
                        Math.max(1, width >> level), Math.max(1, height >> level));
            }
            return texture;
        } catch (RuntimeException | Error e) {
            texture.close();
            throw e;
        }
    }

    void initialize(VkPhysicalDevice physicalDevice, VkQueue queue, VkCommandBuffer commands,
                    int width, int height, ByteBuffer[] levels, int filter) {
        initialize(physicalDevice, queue, commands, width, height, levels, filter, VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE, VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE);
    }

    void initialize(VkPhysicalDevice physicalDevice, VkQueue queue, VkCommandBuffer commands,
                    int width, int height, ByteBuffer[] levels, int filter, int wrapU, int wrapV) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            mipLevels = levels.length;
            int format = VK_FORMAT_R8G8B8A8_UNORM;
            LongBuffer handle = stack.mallocLong(1);
            VkImageCreateInfo imageInfo = VkImageCreateInfo.calloc(stack).sType$Default()
                    .imageType(VK_IMAGE_TYPE_2D).format(format).mipLevels(levels.length).arrayLayers(1)
                    .samples(VK_SAMPLE_COUNT_1_BIT).tiling(VK_IMAGE_TILING_OPTIMAL)
                    .usage(VK_IMAGE_USAGE_TRANSFER_DST_BIT | VK_IMAGE_USAGE_SAMPLED_BIT)
                    .sharingMode(VK_SHARING_MODE_EXCLUSIVE).initialLayout(VK_IMAGE_LAYOUT_UNDEFINED);
            imageInfo.extent().set(width, height, 1);
            VulkanPresenter.check(vkCreateImage(device, imageInfo, null, handle), "create texture image");
            image = handle.get(0);
            VkMemoryRequirements requirements = VkMemoryRequirements.malloc(stack);
            vkGetImageMemoryRequirements(device, image, requirements);
            imageMemory = VulkanMemory.allocate(stack, physicalDevice, device, requirements, VK_MEMORY_PROPERTY_DEVICE_LOCAL_BIT);
            VulkanPresenter.check(vkBindImageMemory(device, image, imageMemory, 0), "bind texture memory");
            upload(stack, physicalDevice, queue, commands, width, height, levels);
            view = VulkanMemory.createImageView(stack, device, image, format, VK_IMAGE_ASPECT_COLOR_BIT, levels.length);
            VkSamplerCreateInfo samplerInfo = VkSamplerCreateInfo.calloc(stack).sType$Default()
                    .magFilter(filter).minFilter(filter).mipmapMode(VK_SAMPLER_MIPMAP_MODE_LINEAR)
                    .addressModeU(wrapU)
                    .addressModeV(wrapV)
                    .addressModeW(VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE)
                    .maxLod(levels.length - 1);
            VulkanPresenter.check(vkCreateSampler(device, samplerInfo, null, handle), "create texture sampler");
            sampler = handle.get(0);
        }
    }

    private void upload(MemoryStack stack, VkPhysicalDevice physicalDevice, VkQueue queue, VkCommandBuffer commands,
                        int width, int height, ByteBuffer[] levels) {
        int bytes = 0;
        for (ByteBuffer level : levels) {
            bytes = Math.addExact(bytes, level.remaining());
        }
        try (VulkanBuffer staging = VulkanBuffer.mapped(physicalDevice, device, bytes, VK_BUFFER_USAGE_TRANSFER_SRC_BIT)) {
            ByteBuffer pixels = staging.data();
            for (ByteBuffer level : levels) {
                pixels.put(level.duplicate());
            }

            VkCommandBufferBeginInfo begin = VkCommandBufferBeginInfo.calloc(stack).sType$Default()
                    .flags(VK_COMMAND_BUFFER_USAGE_ONE_TIME_SUBMIT_BIT);
            VulkanPresenter.check(vkResetCommandBuffer(commands, 0), "reset texture upload commands");
            VulkanPresenter.check(vkBeginCommandBuffer(commands, begin), "begin texture upload");
            VkBufferImageCopy.Buffer copy = VkBufferImageCopy.calloc(levels.length, stack);
            long offset = 0;
            for (int i = 0; i < levels.length; i++) {
                VkBufferImageCopy region = copy.get(i).bufferOffset(offset);
                region.imageSubresource().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).mipLevel(i).layerCount(1);
                region.imageExtent().set(Math.max(1, width >> i), Math.max(1, height >> i), 1);
                offset += levels[i].remaining();
            }
            recordCopies(stack, commands, staging.handle(), copy, true);
            VulkanPresenter.check(vkEndCommandBuffer(commands), "end texture upload");
            VkSubmitInfo submit = VkSubmitInfo.calloc(stack).sType$Default().pCommandBuffers(stack.pointers(commands));
            VulkanPresenter.check(vkQueueSubmit(queue, submit, 0), "submit texture upload");
            VulkanPresenter.check(vkQueueWaitIdle(queue), "finish texture upload");
        }
    }

    void recordCopies(MemoryStack stack, VkCommandBuffer commands, long staging, VkBufferImageCopy.Buffer copies, boolean initial) {
        int sampledLayout = sampledLayout();
        VkImageMemoryBarrier.Buffer barrier = VkImageMemoryBarrier.calloc(1, stack);
        VkImageMemoryBarrier transition = barrier.get(0).sType$Default().image(image)
                .srcQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).dstQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED)
                .oldLayout(initial ? VK_IMAGE_LAYOUT_UNDEFINED : sampledLayout)
                .newLayout(VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL)
                .srcAccessMask(initial ? 0 : VK_ACCESS_SHADER_READ_BIT)
                .dstAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT);
        transition.subresourceRange().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).levelCount(mipLevels).layerCount(1);
        int previousStage = initial ? VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT : VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT;
        vkCmdPipelineBarrier(commands, previousStage, VK_PIPELINE_STAGE_TRANSFER_BIT, 0, null, null, barrier);
        vkCmdCopyBufferToImage(commands, staging, image, VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, copies);
        transition.oldLayout(VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL).newLayout(sampledLayout)
                .srcAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT).dstAccessMask(VK_ACCESS_SHADER_READ_BIT);
        vkCmdPipelineBarrier(commands, VK_PIPELINE_STAGE_TRANSFER_BIT, VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT, 0, null, null, barrier);
    }

    int mipLevels() {
        return mipLevels;
    }

    long view() {
        return view;
    }

    long sampler() {
        return sampler;
    }

    int sampledLayout() {
        return renderPearlImage == null ? VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL : VK_IMAGE_LAYOUT_GENERAL;
    }

    TextureViewAndSampler renderPearlBinding() {
        return new TextureViewAndSampler(renderPearlView, renderPearlSampler);
    }

    @Override
    public void close() {
        if (renderPearlImage != null) {
            if (renderPearlSampler != null) renderPearlSampler.close();
            if (renderPearlView != null) renderPearlView.close();
            renderPearlImage.close();
            return;
        }
        if (sampler != 0) vkDestroySampler(device, sampler, null);
        if (view != 0) vkDestroyImageView(device, view, null);
        if (image != 0) vkDestroyImage(device, image, null);
        if (imageMemory != 0) vkFreeMemory(device, imageMemory, null);
    }
}
