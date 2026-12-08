package net.radiant.render.vulkan;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

import static org.lwjgl.system.MemoryUtil.memAlloc;
import static org.lwjgl.system.MemoryUtil.memFree;

final class VulkanQuadIndices {
    static final int CAPACITY = 16_384;

    private VulkanQuadIndices() {}

    static VulkanGpuBuffer create(VulkanDevice device, int quads) {
        return create(device, quads, false);
    }

    static VulkanGpuBuffer create(VulkanDevice device, int quads, boolean reverseWinding) {
        ByteBuffer data = memAlloc(quads * 6 * Integer.BYTES);
        try {
            write(data.asIntBuffer(), quads, reverseWinding);
            String name = reverseWinding ? "OpenGL quad indices with reversed winding" : "OpenGL quad indices";
            return (VulkanGpuBuffer) device.createBuffer(() -> name, GpuBuffer.USAGE_INDEX, data);
        } finally {
            memFree(data);
        }
    }

    private static void write(IntBuffer indexData, int quads, boolean reverseWinding) {
        for (int quad = 0; quad < quads; quad++) {
            int base = quad * 4;
            // Match the OpenGL reference diagonal so smooth lighting interpolates across the same triangles.
            if (reverseWinding) {
                // Keep the provoking vertex while mapping OpenGL front culling to RenderPearl back culling.
                indexData.put(base).put(base + 3).put(base + 1);
                indexData.put(base + 1).put(base + 3).put(base + 2);
            } else {
                indexData.put(base).put(base + 1).put(base + 3);
                indexData.put(base + 1).put(base + 2).put(base + 3);
            }
        }
    }
}
