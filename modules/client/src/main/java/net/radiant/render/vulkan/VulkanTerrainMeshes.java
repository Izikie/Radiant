package net.radiant.render.vulkan;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

final class VulkanTerrainMeshes implements AutoCloseable {
    static final int STRIDE = 28;
    private static final int PAGE_SIZE = 8 * 1024 * 1024;

    private final VulkanDevice device;
    private final List<Page> pages = new ArrayList<>();
    private final List<Slice> retired = new ArrayList<>();
    private final List<Slice> awaitingFence = new ArrayList<>();

    VulkanTerrainMeshes(VulkanDevice device) {
        this.device = device;
    }

    Slice upload(ByteBuffer vertices) {
        int size = vertices.remaining();
        for (Page page : pages) {
            int offset = page.allocate(size);
            if (offset >= 0) {
                page.mapping.data().put(offset, vertices, vertices.position(), size);
                return new Slice(page, offset, size);
            }
        }
        int capacity = Math.max(PAGE_SIZE, size);
        Page page = new Page(device.createBuffer(() -> "Terrain mesh page",
                GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE, capacity), capacity);
        pages.add(page);
        int offset = page.allocate(size);
        page.mapping.data().put(offset, vertices, vertices.position(), size);
        return new Slice(page, offset, size);
    }

    void retire(Slice slice) {
        retired.add(slice);
    }

    void releaseRetired() {
        // Keep slices alive through the fence for the last frame that could have extracted them.
        for (Slice slice : awaitingFence) {
            slice.page.release(slice.offset, slice.size);
        }
        awaitingFence.clear();
        awaitingFence.addAll(retired);
        retired.clear();
    }

    @Override
    public void close() {
        for (Page page : pages) {
            page.mapping.close();
            page.buffer.close();
        }
        pages.clear();
        retired.clear();
        awaitingFence.clear();
    }

    record Slice(Page page, int offset, int size) {
        long buffer() {
            return page.buffer.vkBuffer();
        }

        GpuBufferSlice vertices() {
            return page.buffer.slice(offset, size);
        }

        int quads() {
            return size / (STRIDE * 4);
        }
    }

    private static final class Page {
        private final VulkanGpuBuffer buffer;
        private final GpuBufferSlice.MappedView mapping;
        private final TreeMap<Integer, Integer> free = new TreeMap<>();

        private Page(VulkanGpuBuffer buffer, int capacity) {
            this.buffer = buffer;
            try {
                mapping = buffer.map(false, true);
            } catch (RuntimeException | Error e) {
                buffer.close();
                throw e;
            }
            free.put(0, capacity);
        }

        private int allocate(int size) {
            var ranges = free.entrySet().iterator();
            while (ranges.hasNext()) {
                Map.Entry<Integer, Integer> range = ranges.next();
                int offset = range.getKey();
                int available = range.getValue();
                if (available >= size) {
                    ranges.remove();
                    if (available > size) {
                        free.put(offset + size, available - size);
                    }
                    return offset;
                }
            }
            return -1;
        }

        private void release(int offset, int size) {
            Map.Entry<Integer, Integer> previous = free.lowerEntry(offset);
            if (previous != null && previous.getKey() + previous.getValue() == offset) {
                offset = previous.getKey();
                size += previous.getValue();
                free.remove(previous.getKey());
            }
            Integer nextSize = free.remove(offset + size);
            free.put(offset, size + (nextSize == null ? 0 : nextSize));
        }
    }
}
