package net.radiant.render.vulkan;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkPhysicalDevice;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

import static org.lwjgl.system.MemoryUtil.memAlloc;
import static org.lwjgl.system.MemoryUtil.memFree;
import static org.lwjgl.vulkan.VK10.VK_BUFFER_USAGE_INDEX_BUFFER_BIT;

final class VulkanQuadIndices {
    static final int CAPACITY = 16_384;

    private VulkanQuadIndices() {}

    static VulkanBuffer create(VkPhysicalDevice physicalDevice, VkDevice device) {
        VulkanBuffer indices = VulkanBuffer.mapped(physicalDevice, device, CAPACITY * 6 * Integer.BYTES, VK_BUFFER_USAGE_INDEX_BUFFER_BIT);
        write(indices.data().asIntBuffer(), CAPACITY);
        return indices;
    }

    static GpuBuffer create(VulkanDevice device, int quads) {
        ByteBuffer data = memAlloc(quads * 6 * Integer.BYTES);
        try {
            write(data.asIntBuffer(), quads);
            return device.createBuffer(() -> "OpenGL quad indices", GpuBuffer.USAGE_INDEX, data);
        } finally {
            memFree(data);
        }
    }

    private static void write(IntBuffer indexData, int quads) {
        for (int quad = 0; quad < quads; quad++) {
            int base = quad * 4;
            // Match the OpenGL reference diagonal so smooth lighting interpolates across the same triangles.
            indexData.put(base).put(base + 1).put(base + 3);
            indexData.put(base + 1).put(base + 2).put(base + 3);
        }
    }
}
