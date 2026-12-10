package net.radiant.render.vulkan;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.*;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline.CreateInfo;
import com.mojang.renderpearl.backend.api.RenderPassBackend;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import org.lwjgl.system.MemoryStack;

import java.util.List;

import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_fragment_shader;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_vertex_shader;

final class VulkanBlockDamagePipeline implements AutoCloseable {
    private static final int STRIDE = VulkanTerrainMeshes.STRIDE;
    private static final int QUAD_WORDS = 4 * STRIDE / Integer.BYTES;

    static final class State {
        int[] vertices;
        private final VulkanFogState fog = new VulkanFogState();

        void capture(int[] vertices) {
            this.vertices = vertices;
            fog.capture();
        }
    }

    private final VulkanDevice renderDevice;
    private BackendRenderPipeline pipeline;

    VulkanBlockDamagePipeline(VulkanDevice renderDevice) {
        this.renderDevice = renderDevice;
    }

    void initialize(int colorFormat, int depthFormat) {
        String header = VulkanFogState.shaderHeader(renderDevice.vkDevice())
                .replace("layout(push_constant)", "layout(std140, set=0, binding=1)");
        boolean emulateD24 = VulkanGraphics.emulateD24Bias(depthFormat);
        String depthOffset = emulateD24 ? "gl_FragDepth = clamp(gl_FragCoord.z - 40.0 / 16777215.0, 0.0, 1.0);" : "";
        String vertex = header + """
                layout(location=0) in vec3 position;
                layout(location=1) in vec4 blockColor;
                layout(location=2) in vec2 texCoord;
                layout(location=0) out vec2 uv;
                layout(location=1) out float eyeZ;
                layout(location=2) out vec4 tint;
                void main() {
                    vec4 p = vec4(position, 1);
                    uv = texCoord;
                    eyeZ = dot(draw.eyeZ, p);
                    tint = blockColor;
                    vec4 clip = draw.transform * p;
                    #if !OPENGL_CLIP_DEPTH
                    clip.z = (clip.z + clip.w) * 0.5;
                    #endif
                    gl_Position = clip;
                }
                """;
        String fragment = header + VulkanFogState.FRAGMENT_FOG + """
                layout(set=0,binding=0) uniform sampler2D atlas;
                layout(location=0) in vec2 uv;
                layout(location=1) in float eyeZ;
                layout(location=2) in vec4 tint;
                layout(location=0) out vec4 color;
                void main() {
                    // EntityRenderer disables the lightmap and atlas mipmapping for this pass.
                    color = textureLod(atlas, uv, 0.0) * tint;
                    if (color.a <= draw.fogColorAndAlphaRef.a) discard;
                    color.rgb = applyFog(color.rgb, eyeZ);
                    %s
                }
                """.formatted(depthOffset);
        try (var vertexModule = VulkanGraphics.spirvModule(vertex,
                     ShaderType.VERTEX, shaderc_glsl_vertex_shader, "block_damage.vert");
             var fragmentModule = VulkanGraphics.spirvModule(fragment,
                     ShaderType.FRAGMENT, shaderc_glsl_fragment_shader, "block_damage.frag")) {
            var shaders = List.of(new CreateInfo.Shader("Block damage vertex", "main", vertexModule),
                    new CreateInfo.Shader("Block damage fragment", "main", fragmentModule));
            var attributes = List.of(new CreateInfo.AttribBinding(0, 0, 0, GpuFormat.RGB32_FLOAT),
                    new CreateInfo.AttribBinding(0, 1, 12, GpuFormat.RGBA8_UNORM),
                    new CreateInfo.AttribBinding(0, 2, 16, GpuFormat.RG32_FLOAT));
            var uniforms = List.of(new BindGroupLayout.UniformDescription("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER),
                    new BindGroupLayout.UniformDescription("BlockDamageDraw", UniformType.UNIFORM_BUFFER));
            var blend = new BlendFunction(BlendFactor.DST_COLOR, BlendFactor.SRC_COLOR, BlendFactor.ONE, BlendFactor.ZERO);
            var depth = new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, true, -1, emulateD24 ? 0 : -10);
            var state = new CreateInfo("Block damage", shaders, List.of(new CreateInfo.VertexBuffer(0, STRIDE, 0)),
                    attributes, uniforms, 0, depth, PolygonMode.FILL, true, List.of(new ColorTargetState(blend)),
                    PrimitiveTopology.QUADS);
            pipeline = RenderPearlPlatform.compilePipeline(renderDevice, state, colorFormat, depthFormat);
        }
    }

    void draw(MemoryStack stack, RenderPassBackend pass, GpuBuffer indices, VulkanTexture atlas, State damage) {
        var memory = renderDevice.createCommandEncoder().transientMemory();
        int alignment = renderDevice.getDeviceInfo().limits().minUniformOffsetAlignment();
        int bytes = Math.multiplyExact(damage.vertices.length, Integer.BYTES);
        try (var vertices = memory.allocateGpuMapped(bytes, Float.BYTES, GpuBuffer.USAGE_VERTEX);
             var uniform = memory.allocateGpuMapped(VulkanFogState.BYTES, alignment, GpuBuffer.USAGE_UNIFORM)) {
            vertices.data().asIntBuffer().put(damage.vertices);
            uniform.data().put(damage.fog.constants(stack));
            pass.setPipeline(pipeline);
            pass.setUniform(0, atlas.renderPearlBinding());
            pass.setUniform(1, uniform.slice());
            pass.setVertexBuffer(0, vertices.slice());
            pass.setIndexBuffer(indices, IndexType.INT);
            int quads = damage.vertices.length / QUAD_WORDS;
            for (int first = 0; first < quads; first += VulkanQuadIndices.CAPACITY) {
                int count = Math.min(quads - first, VulkanQuadIndices.CAPACITY);
                pass.drawIndexed(count * 6, 1, 0, first * 4, 0);
            }
        }
    }

    @Override
    public void close() {
        if (pipeline != null) pipeline.close();
    }
}
