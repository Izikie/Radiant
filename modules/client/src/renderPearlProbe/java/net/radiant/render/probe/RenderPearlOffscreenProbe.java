package net.radiant.render.probe;

import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.NativeLibrariesBootstrap;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.GpuFence;
import com.mojang.renderpearl.api.device.GpuDebugOptions;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanBackend;
import net.minecraft.SharedConstants;
import org.joml.Vector4f;
import org.lwjgl.sdl.SDLError;
import org.lwjgl.sdl.SDLInit;

import java.nio.ByteOrder;
import java.util.concurrent.TimeUnit;

public final class RenderPearlOffscreenProbe {
    private static final int WIDTH = 8;
    private static final int HEIGHT = 4;
    private static final int ATTACHMENT_BYTES = WIDTH * HEIGHT * 4;

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        NativeLibrariesBootstrap.loadLibraries();
        VulkanBackend backend = new VulkanBackend();
        try {
            if (!SDLInit.SDL_Init(SDLInit.SDL_INIT_VIDEO)) {
                throw new IllegalStateException("Could not initialize SDL video: " + SDLError.SDL_GetError());
            }
            backend.loadLibrary();
            RenderSystem.initRenderThread();
            GpuDevice device = backend.createDevice(new GpuDebugOptions(1, false, true, true));
            try {
                RenderSystem.initRenderer(device);
                verifyTarget(device);
            } finally {
                RenderSystem.shutdownRenderer();
            }
        } finally {
            backend.unloadLibrary();
            SDLInit.SDL_Quit();
        }
        System.out.println("RenderPearl offscreen PASS: 3 submissions, 96 exact RGBA8 pixels and 96 exact D32 depth samples");
    }

    private static void verifyTarget(GpuDevice device) {
        TextureTarget target = new TextureTarget("Offscreen probe", WIDTH, HEIGHT, GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT);
        try (GpuBuffer readback = device.createBuffer(() -> "Offscreen readback",
                GpuBuffer.USAGE_COPY_DST | GpuBuffer.USAGE_MAP_READ, 2L * ATTACHMENT_BYTES)) {
            // Change both attachments across submissions, including command pool reuse.
            verifyClear(device, target, readback, 25, 100, 175, 255, 0.25f);
            verifyClear(device, target, readback, 200, 10, 70, 128, 0.75f);
            verifyClear(device, target, readback, 0, 255, 40, 0, 0.0f);
        } finally {
            target.destroyBuffers();
        }
    }

    private static void verifyClear(GpuDevice device, TextureTarget target, GpuBuffer readback,
                                    int red, int green, int blue, int alpha, float depth) {
        CommandEncoder encoder = device.createCommandEncoder();
        Vector4f color = new Vector4f(red / 255.0f, green / 255.0f, blue / 255.0f, alpha / 255.0f);
        FrameGraphBuilder graph = new FrameGraphBuilder();
        var mainTarget = graph.importExternal("main", target);
        var clear = graph.addPass("clear");
        var cleared = clear.readsAndWrites(mainTarget);
        clear.executes(() -> encoder.clearColorAndDepthTextures(cleared.get().getColorTexture(), color,
                cleared.get().getDepthTexture(), depth));

        var copy = graph.addPass("readback");
        copy.reads(cleared);
        copy.disableCulling();
        copy.executes(() -> {
            encoder.copyTextureToBuffer(cleared.get().getColorTexture(), readback, 0, () -> {}, 0);
            encoder.copyTextureToBuffer(cleared.get().getDepthTexture(), readback, ATTACHMENT_BYTES, () -> {}, 0);
        });
        graph.execute(GraphicsResourceAllocator.UNPOOLED);

        try (GpuFence fence = encoder.createFence()) {
            encoder.submit();
            if (!fence.awaitCompletion(TimeUnit.SECONDS.toNanos(5))) {
                throw new IllegalStateException("RenderPearl offscreen submission timed out");
            }
        }
        int expectedColor = (red << 24) | (green << 16) | (blue << 8) | alpha;
        try (var mapped = readback.map(true, false)) {
            var colorBytes = mapped.data().duplicate().order(ByteOrder.BIG_ENDIAN);
            var depthBytes = mapped.data().duplicate().order(ByteOrder.nativeOrder());
            for (int offset = 0; offset < ATTACHMENT_BYTES; offset += 4) {
                int actualColor = colorBytes.getInt(offset);
                float actualDepth = depthBytes.getFloat(ATTACHMENT_BYTES + offset);
                if (actualColor != expectedColor || actualDepth != depth) {
                    throw new IllegalStateException("Offscreen pixel %d: expected RGBA %08x and depth %s, got %08x and %s"
                            .formatted(offset / 4, expectedColor, depth, actualColor, actualDepth));
                }
            }
        }
    }
}
