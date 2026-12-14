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
import java.util.EnumMap;
import java.util.List;

import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_fragment_shader;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_vertex_shader;

/** Prepares extracted GUI elements as textured quads for the main target. */
final class VulkanGuiRenderer implements AutoCloseable {
    private static final int STRIDE = 8 * Float.BYTES;
    private static final int QUAD_BYTES = 4 * STRIDE;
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

    enum Pipeline {
        VIGNETTE("Vignette", new BlendFunction(BlendFactor.ZERO, BlendFactor.ONE_MINUS_SRC_COLOR, BlendFactor.ONE, BlendFactor.ZERO)),
        TEXTURED("GUI textured", new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA, BlendFactor.ONE, BlendFactor.ZERO));

        final String label;
        final BlendFunction blend;

        Pipeline(String label, BlendFunction blend) {
            this.label = label;
            this.blend = blend;
        }

        int vertexOffset() {
            return ordinal() * QUAD_BYTES;
        }
    }

    static final class RenderState {
        // The vignette underlies the equipment overlay.
        final EnumMap<Pipeline, Blit> blits = new EnumMap<>(Pipeline.class);

        void clear() {
            blits.clear();
        }
    }

    private record Uploaded(VulkanTextureBindings.Image image, VulkanTexture texture) {}

    private final VulkanDevice device;
    private final EnumMap<Pipeline, BackendRenderPipeline> pipelines = new EnumMap<>(Pipeline.class);
    private final EnumMap<Pipeline, Uploaded> textures = new EnumMap<>(Pipeline.class);
    private final GpuBuffer vertices;
    private final GpuBufferSlice.MappedView mapped;

    VulkanGuiRenderer(VulkanDevice device, int colorFormat, int depthFormat) {
        this.device = device;
        try (var vertex = VulkanGraphics.spirvModule(VERTEX, ShaderType.VERTEX, shaderc_glsl_vertex_shader, "gui_blit.vert");
             var fragment = VulkanGraphics.spirvModule(FRAGMENT, ShaderType.FRAGMENT, shaderc_glsl_fragment_shader, "gui_blit.frag")) {
            for (Pipeline type : Pipeline.values()) {
                var pipeline = new CreateInfo(type.label, List.of(new CreateInfo.Shader("GUI blit", "main", vertex),
                        new CreateInfo.Shader("GUI blit", "main", fragment)),
                        List.of(new CreateInfo.VertexBuffer(0, STRIDE, 0)),
                        List.of(new CreateInfo.AttribBinding(0, 0, 0, GpuFormat.RG32_FLOAT),
                                new CreateInfo.AttribBinding(0, 1, 2 * Float.BYTES, GpuFormat.RG32_FLOAT),
                                new CreateInfo.AttribBinding(0, 2, 4 * Float.BYTES, GpuFormat.RGBA32_FLOAT)),
                        List.of(new BindGroupLayout.UniformDescription("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER)),
                        0, null, PolygonMode.FILL, false, List.of(new ColorTargetState(type.blend)), PrimitiveTopology.TRIANGLES);
                pipelines.put(type, RenderPearlPlatform.compilePipeline(device, pipeline, colorFormat, depthFormat));
            }
        }
        vertices = device.createBuffer(() -> "GUI vertices", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE,
                Pipeline.values().length * QUAD_BYTES);
        mapped = vertices.map(false, true);
    }

    void prepare(RenderState state) {
        var output = mapped.data().duplicate().order(ByteOrder.nativeOrder());
        for (var entry : state.blits.entrySet()) {
            Pipeline type = entry.getKey();
            Blit blit = entry.getValue();
            Uploaded uploaded = textures.get(type);
            if (uploaded == null || uploaded.image() != blit.image()) {
                var replacement = blit.image().uploadSampled(device, type.label);
                if (uploaded != null) uploaded.texture().close();
                textures.put(type, new Uploaded(blit.image(), replacement));
            }
            blit.buildVertices(output.position(type.vertexOffset()));
        }
    }

    void draw(RenderState state, VulkanRenderPass pass, VulkanGpuBuffer quadIndices) {
        pass.setIndexBuffer(quadIndices, IndexType.INT);
        for (Pipeline type : state.blits.keySet()) {
            pass.setPipeline(pipelines.get(type));
            pass.setUniform(0, textures.get(type).texture().renderPearlBinding());
            pass.setVertexBuffer(0, vertices.slice(type.vertexOffset(), QUAD_BYTES));
            pass.drawIndexed(6, 1, 0, 0, 0);
        }
    }

    @Override
    public void close() {
        for (Uploaded uploaded : textures.values()) uploaded.texture().close();
        mapped.close();
        vertices.close();
        for (BackendRenderPipeline pipeline : pipelines.values()) pipeline.close();
    }
}
