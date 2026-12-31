package net.radiant.render.vulkan;

import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.resource.ResourceHandle;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass.RenderArea;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.pipeline.*;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline.CreateInfo;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPass;
import com.mojang.renderpearl.frontend.shaders.SPIRVModule;
import com.mojang.renderpearl.util.TextureViewAndSampler;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4fc;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkImageBlit;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_fragment_shader;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_vertex_shader;
import static org.lwjgl.vulkan.VK10.*;

/** Draws the extracted title cubemap before GUI composition. */
final class VulkanTitlePanorama implements AutoCloseable {
    private static final int SIZE = 256;
    private static final int FACE_COUNT = 6;
    private static final int STRIDE = 7 * Float.BYTES;
    private static final int QUAD_BYTES = 4 * STRIDE;
    private static final String VERTEX = """
            #version 450
            layout(location=0) in vec4 position;
            layout(location=1) in vec2 uv;
            layout(location=2) in float opacity;
            layout(location=0) out vec2 texCoord;
            layout(location=1) flat out float alpha;
            void main() {
                gl_Position = position;
                texCoord = uv;
                alpha = opacity;
            }
            """;
    private static final String FRAGMENT = """
            #version 450
            layout(set=0, binding=0) uniform sampler2D Sampler0;
            layout(location=0) in vec2 texCoord;
            layout(location=1) flat in float alpha;
            layout(location=0) out vec4 color;
            void main() {
                color = texture(Sampler0, texCoord);
                color.a *= alpha;
            }
            """;

    record Face(int index, int opacity, Matrix4fc modelView) {}

    static final class RenderState {
        final Matrix4fc projection;
        final int framebufferHeight;
        final Vector4fc clearColor;
        final List<Face> faces = new ArrayList<>();
        final VulkanTextureBindings.Image[] images = new VulkanTextureBindings.Image[FACE_COUNT];
        int blurTaps;
        int blurPasses;
        float blurRight;
        float blurBottom;
        VulkanGuiRenderer.Blit crop;

        RenderState(Matrix4fc projection, int framebufferHeight, Vector4fc clearColor) {
            this.projection = projection;
            this.framebufferHeight = framebufferHeight;
            this.clearColor = clearColor;
        }
    }

    private final VulkanDevice device;
    private final boolean openGlClipDepth;
    private final VulkanTextureBindings.Image[] uploaded = new VulkanTextureBindings.Image[FACE_COUNT];
    private final VulkanTexture[] textures = new VulkanTexture[FACE_COUNT];
    private BackendRenderPipeline colorPipeline;
    private BackendRenderPipeline firstSamplePipeline;
    private VulkanRenderTarget cube;
    private int cubeHeight;
    private VulkanRenderTarget snapshot;
    private GpuSampler sampler;
    private GpuBuffer vertices;
    private GpuBufferSlice.MappedView mapped;

    VulkanTitlePanorama(VulkanDevice device) {
        this.device = device;
        openGlClipDepth = device.vkDevice().getCapabilities().VK_EXT_depth_clip_control;
    }

    void prepare(RenderState state) {
        if (colorPipeline == null) initialize();
        int height = Math.max(SIZE, state.framebufferHeight);
        if (cubeHeight != height) {
            if (cube != null) cube.close();
            cube = RenderPearlPlatform.createTarget(device, "Panorama cubemap", VK_FORMAT_R8G8B8A8_UNORM,
                    VK_FORMAT_R8G8B8A8_UNORM, GpuFormat.RGBA8_UNORM, SIZE, height,
                    GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_COPY_SRC);
            cubeHeight = height;
        }
        for (int i = 0; i < FACE_COUNT; i++) {
            if (uploaded[i] == state.images[i]) continue;
            if (textures[i] != null) textures[i].close();
            uploaded[i] = state.images[i];
            textures[i] = uploaded[i] == null ? null : uploaded[i].uploadSampled(device, "Panorama face " + i);
        }

        long bytes = (state.faces.size() + (long) Math.max(0, state.blurTaps)) * QUAD_BYTES;
        if (vertices == null || vertices.size() < bytes) {
            if (mapped != null) mapped.close();
            if (vertices != null) vertices.close();
            vertices = device.createBuffer(() -> "Panorama vertices", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE,
                    Math.max(QUAD_BYTES, bytes));
            mapped = vertices.map(false, true);
        }
        var output = mapped.data().duplicate().order(ByteOrder.nativeOrder());
        var transform = new Matrix4f();
        for (Face face : state.faces) {
            state.projection.mul(face.modelView(), transform);
            cubeVertex(output, transform, face, -1, -1, 0, 0);
            cubeVertex(output, transform, face, 1, -1, 1, 0);
            cubeVertex(output, transform, face, 1, 1, 1, 1);
            cubeVertex(output, transform, face, -1, 1, 0, 1);
        }
        float right = state.blurRight;
        float bottom = state.blurBottom;
        for (int tap = 0; tap < state.blurTaps; tap++) {
            float offset = (tap - 1) / (float) SIZE;
            float opacity = (255 / (tap + 1)) / 255.0F;
            vertex(output, right, bottom, 0, 1, offset, 1, opacity);
            vertex(output, right, 1, 0, 1, 1 + offset, 1, opacity);
            vertex(output, -1, 1, 0, 1, 1 + offset, 0, opacity);
            vertex(output, -1, bottom, 0, 1, offset, 0, opacity);
        }
    }

    private void cubeVertex(ByteBuffer output, Matrix4fc transform, Face face, float x, float y, float u, float v) {
        float clipX = (x * transform.m00() + y * transform.m10()) + transform.m20() + transform.m30();
        float clipY = (x * transform.m01() + y * transform.m11()) + transform.m21() + transform.m31();
        float clipZ = (x * transform.m02() + y * transform.m12()) + transform.m22() + transform.m32();
        float clipW = (x * transform.m03() + y * transform.m13()) + transform.m23() + transform.m33();
        float depth = openGlClipDepth ? clipZ : (clipZ + clipW) * 0.5F;
        vertex(output, clipX, clipY, depth, clipW, u, v, face.opacity() / 255.0F);
    }

    private static void vertex(ByteBuffer output, float x, float y, float z, float w, float u, float v, float opacity) {
        output.putFloat(x).putFloat(y).putFloat(z).putFloat(w).putFloat(u).putFloat(v).putFloat(opacity);
    }

    ResourceHandle<VulkanRenderTarget> addPass(FrameGraphBuilder graph, MemoryStack stack, VulkanGpuBuffer indices,
                                               RenderState state) {
        var output = graph.importExternal("Panorama blur snapshot", snapshot);
        var pass = graph.addPass("Title panorama");
        var rendered = pass.readsAndWrites(output);
        pass.executes(() -> render(stack, indices, state));
        return rendered;
    }

    private void render(MemoryStack stack, VulkanGpuBuffer indices, RenderState state) {
        var area = new RenderArea(0, cubeHeight - SIZE, SIZE, SIZE);
        var encoder = device.createCommandEncoder();
        var descriptor = RenderPassDescriptor.builder(() -> "Panorama cubemap")
                .withColorAttachment(cube.view(), Optional.of(state.clearColor)).withRenderArea(area).build();
        var pass = (VulkanRenderPass) encoder.createRenderPass(descriptor);
        try {
            beginDraw(stack, pass, indices, area);
            pass.setPipeline(firstSamplePipeline);
            for (int i = 0; i < state.faces.size(); i++) {
                if (i == FACE_COUNT) pass.setPipeline(colorPipeline);
                draw(pass, i, textures[state.faces.get(i).index()].renderPearlBinding());
            }
        } finally {
            encoder.submitRenderPass();
        }

        // Legacy blur samples an immutable copy for each group of taps. The crop samples the final copy.
        var blur = RenderPassDescriptor.builder(() -> "Panorama blur")
                .withColorAttachment(cube.view()).withRenderArea(area).build();
        for (int iteration = 0; iteration < state.blurPasses; iteration++) {
            copySnapshot(stack, encoder, area);
            if (iteration == state.blurPasses - 1 || state.blurTaps <= 0) continue;
            pass = (VulkanRenderPass) encoder.createRenderPass(blur);
            try {
                beginDraw(stack, pass, indices, area);
                pass.setPipeline(colorPipeline);
                var source = binding();
                for (int tap = 0; tap < state.blurTaps; tap++) draw(pass, state.faces.size() + tap, source);
            } finally {
                encoder.submitRenderPass();
            }
        }
    }

    private void copySnapshot(MemoryStack stack, VulkanCommandEncoder encoder, RenderArea area) {
        // glCopyTexSubImage2D puts the bottom framebuffer row at texture row zero.
        var commands = encoder.allocateAndBeginTransientCommandBuffer();
        VulkanCommandEncoder.memoryBarrier(commands, stack);
        var blit = VkImageBlit.calloc(1, stack);
        blit.srcSubresource().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).layerCount(1);
        blit.dstSubresource().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).layerCount(1);
        blit.srcOffsets(0).set(0, cubeHeight, 0);
        blit.srcOffsets(1).set(SIZE, area.y(), 1);
        blit.dstOffsets(1).set(SIZE, SIZE, 1);
        vkCmdBlitImage(commands, cube.image(), VK_IMAGE_LAYOUT_GENERAL,
                snapshot.image(), VK_IMAGE_LAYOUT_GENERAL, blit, VK_FILTER_NEAREST);
        VulkanCommandEncoder.memoryBarrier(commands, stack);
        VulkanPresenter.check(vkEndCommandBuffer(commands), "end panorama snapshot copy");
        encoder.execute(commands);
    }

    private void beginDraw(MemoryStack stack, VulkanRenderPass pass, VulkanGpuBuffer indices, RenderArea area) {
        // OpenGL places its lower-left viewport at the bottom of the default framebuffer.
        // The absolute window coordinates affect clipping and perspective interpolation precision.
        VulkanGraphics.viewport(stack, pass.commandBuffer(), 0, cubeHeight, SIZE, -SIZE, area);
        pass.setIndexBuffer(indices, IndexType.INT);
    }

    private void draw(VulkanRenderPass pass, int quad, TextureViewAndSampler source) {
        pass.setUniform(0, source);
        pass.setVertexBuffer(0, vertices.slice((long) quad * QUAD_BYTES, QUAD_BYTES));
        pass.drawIndexed(6, 1, 0, 0, 0);
    }

    TextureViewAndSampler binding() {
        return new TextureViewAndSampler(snapshot.view(), sampler);
    }

    private void initialize() {
        snapshot = RenderPearlPlatform.createTarget(device, "Panorama blur snapshot", VK_FORMAT_R8G8B8A8_UNORM,
                VK_FORMAT_R8G8B8A8_UNORM, GpuFormat.RGBA8_UNORM, SIZE, SIZE,
                GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST);
        sampler = device.createSampler(AddressMode.REPEAT, AddressMode.REPEAT,
                FilterMode.LINEAR, FilterMode.LINEAR, 1, OptionalDouble.empty());
        try (var vertex = VulkanGraphics.spirvModule(VERTEX, ShaderType.VERTEX, shaderc_glsl_vertex_shader, "panorama.vert");
             var fragment = VulkanGraphics.spirvModule(FRAGMENT, ShaderType.FRAGMENT, shaderc_glsl_fragment_shader, "panorama.frag")) {
            colorPipeline = compilePipeline(vertex, fragment, ColorTargetState.WRITE_COLOR);
            firstSamplePipeline = compilePipeline(vertex, fragment, ColorTargetState.WRITE_ALL);
        }
    }

    private BackendRenderPipeline compilePipeline(SPIRVModule vertex, SPIRVModule fragment, int writeMask) {
        var blend = new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA, BlendFactor.ONE, BlendFactor.ZERO);
        var target = new ColorTargetState(Optional.of(blend), GpuFormat.RGBA8_UNORM, writeMask);
        var info = new CreateInfo("Title panorama",
                List.of(new CreateInfo.Shader("Panorama", "main", vertex), new CreateInfo.Shader("Panorama", "main", fragment)),
                List.of(new CreateInfo.VertexBuffer(0, STRIDE, 0)),
                List.of(new CreateInfo.AttribBinding(0, 0, 0, GpuFormat.RGBA32_FLOAT),
                        new CreateInfo.AttribBinding(0, 1, 4 * Float.BYTES, GpuFormat.RG32_FLOAT),
                        new CreateInfo.AttribBinding(0, 2, 6 * Float.BYTES, GpuFormat.R32_FLOAT)),
                List.of(new BindGroupLayout.UniformDescription("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER)),
                0, null, PolygonMode.FILL, false, List.of(target), PrimitiveTopology.TRIANGLES);
        return RenderPearlPlatform.compilePipeline(device, info, VK_FORMAT_R8G8B8A8_UNORM, 0);
    }

    @Override
    public void close() {
        for (var texture : textures) if (texture != null) texture.close();
        if (mapped != null) mapped.close();
        if (vertices != null) vertices.close();
        if (firstSamplePipeline != null) firstSamplePipeline.close();
        if (colorPipeline != null) colorPipeline.close();
        if (sampler != null) sampler.close();
        if (snapshot != null) snapshot.close();
        if (cube != null) cube.close();
    }
}
