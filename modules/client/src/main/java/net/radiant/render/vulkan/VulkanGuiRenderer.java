package net.radiant.render.vulkan;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.*;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline.CreateInfo;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPass;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;

import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_fragment_shader;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_vertex_shader;

/** Prepares extracted GUI elements as textured quads for the main target. */
final class VulkanGuiRenderer implements AutoCloseable {
    private static final int STRIDE = 8 * Float.BYTES;
    private static final String VERTEX = """
            #version 450
            layout(location=0) in vec2 guiPosition;
            layout(location=1) in vec2 uv;
            layout(location=2) in vec4 tintAndCutoff;
            layout(location=0) out vec2 texCoord;
            layout(location=1) flat out vec4 colorAndCutoff;

            void main() {
                gl_Position = vec4(guiPosition.x * 2.0 - 1.0, 1.0 - guiPosition.y * 2.0, 0.0, 1.0);
                texCoord = uv;
                colorAndCutoff = tintAndCutoff;
            }
            """;
    private static final String FRAGMENT = """
            #version 450
            layout(set=0, binding=0) uniform sampler2D Sampler0;
            layout(location=0) in vec2 texCoord;
            layout(location=1) flat in vec4 colorAndCutoff;
            layout(location=0) out vec4 color;

            void main() {
                vec4 texel = texture(Sampler0, texCoord);
                if (texel.a <= colorAndCutoff.a) discard;
                color = vec4(texel.rgb * colorAndCutoff.rgb, texel.a);
            }
            """;

    record Blit(VulkanTextureBindings.Image image, float width, float height, float red, float greenBlue, float cutoff) {
        void buildVertices(ByteBuffer output) {
            // The shared indices use the legacy quad's top-left to bottom-right diagonal.
            vertex(output, 0, height, 0, 1);
            vertex(output, width, height, 1, 1);
            vertex(output, width, 0, 1, 0);
            vertex(output, 0, 0, 0, 0);
        }

        private void vertex(ByteBuffer output, float x, float y, float u, float v) {
            output.putFloat(x).putFloat(y).putFloat(u).putFloat(v)
                    .putFloat(red).putFloat(greenBlue).putFloat(greenBlue).putFloat(cutoff);
        }
    }

    static final class RenderState {
        Blit vignette;

        void clear() {
            vignette = null;
        }
    }

    private final VulkanDevice device;
    private final BackendRenderPipeline vignettePipeline;
    private final GpuBuffer vertices;
    private final GpuBufferSlice.MappedView mapped;
    private VulkanTexture texture;
    private VulkanTextureBindings.Image uploaded;

    VulkanGuiRenderer(VulkanDevice device, int colorFormat, int depthFormat) {
        this.device = device;
        var blend = new BlendFunction(BlendFactor.ZERO, BlendFactor.ONE_MINUS_SRC_COLOR, BlendFactor.ONE, BlendFactor.ZERO);
        try (var vertex = VulkanGraphics.spirvModule(VERTEX, ShaderType.VERTEX, shaderc_glsl_vertex_shader, "gui_blit.vert");
             var fragment = VulkanGraphics.spirvModule(FRAGMENT, ShaderType.FRAGMENT, shaderc_glsl_fragment_shader, "vignette.frag")) {
            var pipeline = new CreateInfo("Vignette", List.of(new CreateInfo.Shader("GUI blit", "main", vertex),
                    new CreateInfo.Shader("Vignette", "main", fragment)),
                    List.of(new CreateInfo.VertexBuffer(0, STRIDE, 0)),
                    List.of(new CreateInfo.AttribBinding(0, 0, 0, GpuFormat.RG32_FLOAT),
                            new CreateInfo.AttribBinding(0, 1, 2 * Float.BYTES, GpuFormat.RG32_FLOAT),
                            new CreateInfo.AttribBinding(0, 2, 4 * Float.BYTES, GpuFormat.RGBA32_FLOAT)),
                    List.of(new BindGroupLayout.UniformDescription("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER)),
                    0, null, PolygonMode.FILL, false, List.of(new ColorTargetState(blend)), PrimitiveTopology.TRIANGLES);
            vignettePipeline = RenderPearlPlatform.compilePipeline(device, pipeline, colorFormat, depthFormat);
        }
        vertices = device.createBuffer(() -> "GUI vertices", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE, 4 * STRIDE);
        mapped = vertices.map(false, true);
    }

    void prepare(RenderState state) {
        Blit blit = state.vignette;
        if (blit == null) return;

        if (uploaded != blit.image()) {
            var replacement = blit.image().uploadSampled(device, "Vignette");
            if (texture != null) texture.close();
            texture = replacement;
            uploaded = blit.image();
        }
        blit.buildVertices(mapped.data().duplicate().order(ByteOrder.nativeOrder()));
    }

    void draw(VulkanRenderPass pass, VulkanGpuBuffer quadIndices) {
        pass.setPipeline(vignettePipeline);
        pass.setUniform(0, texture.renderPearlBinding());
        pass.setVertexBuffer(0, vertices.slice());
        pass.setIndexBuffer(quadIndices, IndexType.INT);
        pass.drawIndexed(6, 1, 0, 0, 0);
    }

    @Override
    public void close() {
        if (texture != null) texture.close();
        mapped.close();
        vertices.close();
        vignettePipeline.close();
    }
}
