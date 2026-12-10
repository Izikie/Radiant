package net.radiant.render.vulkan;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.*;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline.CreateInfo;
import com.mojang.renderpearl.backend.api.RenderPassBackend;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.List;

import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_fragment_shader;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_vertex_shader;
import static org.lwjgl.vulkan.VK10.VK_FILTER_LINEAR;
import static org.lwjgl.vulkan.VK10.VK_SAMPLER_ADDRESS_MODE_REPEAT;

final class VulkanWorldBorderPipeline implements AutoCloseable {
    private static final int STRIDE = 5 * Float.BYTES;
    private static final int QUAD_WORDS = 4 * STRIDE / Integer.BYTES;
    private static final int UNIFORM_BYTES = VulkanFogState.BYTES + 4 * Float.BYTES;

    static final class State {
        int[] vertices;
        private final VulkanFogState draw = new VulkanFogState();
        private final Vector4f tint = new Vector4f();
        private int textureId = -1;
        private VulkanTextureBindings.Image image;

        void invalidateTexture() {
            textureId = -1;
        }

        void capture(int[] vertices) {
            this.vertices = vertices;
            draw.capture();
            try (MemoryStack stack = MemoryStack.stackPush()) {
                var color = stack.mallocFloat(4);
                glGetFloatv(GL_CURRENT_COLOR, color);
                tint.set(color);
            }
            int id = glGetInteger(GL_TEXTURE_BINDING_2D);
            if (textureId != id) {
                image = VulkanTextureBindings.Image.capture();
                textureId = id;
            }
        }
    }

    private final VulkanDevice renderDevice;
    private VulkanTexture texture;
    private VulkanTextureBindings.Image uploaded;
    private BackendRenderPipeline pipeline;

    VulkanWorldBorderPipeline(VulkanDevice renderDevice) {
        this.renderDevice = renderDevice;
    }

    void initialize(int colorFormat, int depthFormat) {
        String header = VulkanFogState.shaderHeader(renderDevice.vkDevice(), "vec4 tint;")
                .replace("layout(push_constant)", "layout(std140, set=0, binding=1)");
        boolean emulateD24 = VulkanGraphics.emulateD24Bias(depthFormat);
        String depthOffset = emulateD24 ? "gl_FragDepth = clamp(gl_FragCoord.z - 12.0 / 16777215.0, 0.0, 1.0);" : "";
        String vertex = header + """
                layout(location=0) in vec3 position;
                layout(location=1) in vec2 texCoord;
                layout(location=0) out vec2 uv;
                layout(location=1) out float eyeZ;
                void main() {
                    uv = texCoord;
                    vec4 p = vec4(position, 1);
                    eyeZ = dot(draw.eyeZ, p);
                    vec4 clip = draw.transform * p;
                    #if !OPENGL_CLIP_DEPTH
                    clip.z = (clip.z + clip.w) * 0.5;
                    #endif
                    gl_Position = clip;
                }
                """;
        String fragment = header + VulkanFogState.FRAGMENT_FOG + """
                layout(set=0,binding=0) uniform sampler2D forcefield;
                layout(location=0) in vec2 uv;
                layout(location=1) in float eyeZ;
                layout(location=0) out vec4 color;
                void main() {
                    color = texture(forcefield, uv) * clamp(draw.tint, 0.0, 1.0);
                    if (color.a <= draw.fogColorAndAlphaRef.a) discard;
                    color.rgb = applyFog(color.rgb, eyeZ);
                    %s
                }
                """.formatted(depthOffset);
        try (var vertexModule = VulkanGraphics.spirvModule(vertex,
                     ShaderType.VERTEX, shaderc_glsl_vertex_shader, "world_border.vert");
             var fragmentModule = VulkanGraphics.spirvModule(fragment,
                     ShaderType.FRAGMENT, shaderc_glsl_fragment_shader, "world_border.frag")) {
            var shaders = List.of(new CreateInfo.Shader("World border vertex", "main", vertexModule),
                    new CreateInfo.Shader("World border fragment", "main", fragmentModule));
            var attributes = List.of(new CreateInfo.AttribBinding(0, 0, 0, GpuFormat.RGB32_FLOAT),
                    new CreateInfo.AttribBinding(0, 1, 3 * Float.BYTES, GpuFormat.RG32_FLOAT));
            var uniforms = List.of(new BindGroupLayout.UniformDescription("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER),
                    new BindGroupLayout.UniformDescription("WorldBorderDraw", UniformType.UNIFORM_BUFFER));
            var blend = new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE, BlendFactor.ONE, BlendFactor.ZERO);
            var depth = new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false, -3, emulateD24 ? 0 : -3);
            var state = new CreateInfo("World border", shaders, List.of(new CreateInfo.VertexBuffer(0, STRIDE, 0)),
                    attributes, uniforms, 0, depth, PolygonMode.FILL, false, List.of(new ColorTargetState(blend)),
                    PrimitiveTopology.QUADS);
            pipeline = RenderPearlPlatform.compilePipeline(renderDevice, state, colorFormat, depthFormat);
        }
    }

    void prepare(State border) {
        var image = border.image;
        if (image == uploaded) return;
        var replacement = VulkanTexture.createSampled(renderDevice, "Forcefield", image.width(), image.height(),
                new ByteBuffer[]{image.pixels().duplicate()},
                image.filter() == VK_FILTER_LINEAR ? FilterMode.LINEAR : FilterMode.NEAREST,
                addressMode(image.wrapU()), addressMode(image.wrapV()));
        if (texture != null) texture.close();
        texture = replacement;
        uploaded = image;
    }

    private static AddressMode addressMode(int wrap) {
        return wrap == VK_SAMPLER_ADDRESS_MODE_REPEAT ? AddressMode.REPEAT : AddressMode.CLAMP_TO_EDGE;
    }

    void draw(MemoryStack stack, RenderPassBackend pass, GpuBuffer indices, State border) {
        var memory = renderDevice.createCommandEncoder().transientMemory();
        int alignment = renderDevice.getDeviceInfo().limits().minUniformOffsetAlignment();
        int bytes = border.vertices.length * Integer.BYTES;
        try (var vertices = memory.allocateGpuMapped(bytes, Float.BYTES, GpuBuffer.USAGE_VERTEX);
             var uniform = memory.allocateGpuMapped(UNIFORM_BYTES, alignment, GpuBuffer.USAGE_UNIFORM)) {
            vertices.data().asIntBuffer().put(border.vertices);
            uniform.data().put(0, border.draw.constants(stack), 0, VulkanFogState.BYTES);
            border.tint.get(VulkanFogState.BYTES, uniform.data());
            pass.setPipeline(pipeline);
            pass.setUniform(0, texture.renderPearlBinding());
            pass.setUniform(1, uniform.slice());
            pass.setVertexBuffer(0, vertices.slice());
            pass.setIndexBuffer(indices, IndexType.INT);
            int quads = border.vertices.length / QUAD_WORDS;
            for (int first = 0; first < quads; first += VulkanQuadIndices.CAPACITY) {
                int count = Math.min(quads - first, VulkanQuadIndices.CAPACITY);
                pass.drawIndexed(count * 6, 1, 0, first * 4, 0);
            }
        }
    }

    @Override
    public void close() {
        if (pipeline != null) pipeline.close();
        if (texture != null) texture.close();
    }
}
