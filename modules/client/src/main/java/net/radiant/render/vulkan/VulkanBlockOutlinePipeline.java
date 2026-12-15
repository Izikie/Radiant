package net.radiant.render.vulkan;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass.RenderArea;
import com.mojang.renderpearl.api.pipeline.*;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline.CreateInfo;
import com.mojang.renderpearl.backend.api.RenderPassBackend;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import net.minecraft.util.math.AxisAlignedBB;
import org.lwjgl.system.MemoryStack;

import java.nio.FloatBuffer;
import java.util.List;

import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_fragment_shader;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_vertex_shader;

final class VulkanBlockOutlinePipeline implements AutoCloseable {
    private static final int POSITION_BYTES = 3 * Float.BYTES;
    private static final int UNIFORM_BYTES = VulkanFogState.BYTES + 4 * Float.BYTES;
    // Bottom loop, top loop, then verticals in RenderGlobal.drawSelectionBoundingBox order.
    private static final int[] EDGE_CORNERS = {0,1, 1,5, 5,4, 4,0, 2,3, 3,7, 7,6, 6,2, 0,2, 1,3, 5,7, 4,6};

    static final class State {
        AxisAlignedBB bounds;
        private final VulkanFogState fog = new VulkanFogState();

        void capture(AxisAlignedBB bounds) {
            this.bounds = bounds;
            fog.capture();
        }
    }

    private final VulkanDevice renderDevice;
    private final boolean wideLines;
    private final int stride;
    private BackendRenderPipeline pipeline;

    VulkanBlockOutlinePipeline(VulkanDevice renderDevice) {
        this.renderDevice = renderDevice;
        wideLines = renderDevice.vkDevice().getCapabilities().VK_EXT_line_rasterization;
        stride = wideLines ? POSITION_BYTES : 2 * POSITION_BYTES;
    }

    void initialize(int colorFormat, int depthFormat) {
        String header = VulkanFogState.shaderHeader(renderDevice.vkDevice(), "vec4 viewport;")
                .replace("layout(push_constant)", "layout(std140, set=0, binding=0)");
        String mode = "#define WIDE_LINES " + (wideLines ? "1\n" : "0\n");
        String vertex = header + mode + (wideLines ? "" : VulkanWideLines.VERTEX) + VERTEX;
        String fragment = header + mode + VulkanFogState.FRAGMENT_FOG + (wideLines ? "" : VulkanWideLines.FRAGMENT) + """
                layout(location=0) in float eyeZ;
                layout(location=0) out vec4 color;
                void main() {
                    #if WIDE_LINES
                    color = vec4(applyFog(vec3(0), eyeZ), 0.4);
                    #else
                    color = vec4(applyFog(vec3(0), wideLineEyeZ()), 0.4);
                    #endif
                }
                """;
        try (var vertexModule = VulkanGraphics.spirvModule(vertex,
                     ShaderType.VERTEX, shaderc_glsl_vertex_shader, "block_outline.vert");
             var fragmentModule = VulkanGraphics.spirvModule(fragment,
                     ShaderType.FRAGMENT, shaderc_glsl_fragment_shader, "block_outline.frag")) {
            var shaders = List.of(new CreateInfo.Shader("Block outline vertex", "main", vertexModule),
                    new CreateInfo.Shader("Block outline fragment", "main", fragmentModule));
            var position = new CreateInfo.AttribBinding(0, 0, 0, GpuFormat.RGB32_FLOAT);
            var attributes = wideLines ? List.of(position)
                    : List.of(position, new CreateInfo.AttribBinding(0, 1, POSITION_BYTES, GpuFormat.RGB32_FLOAT));
            var uniforms = List.of(new BindGroupLayout.UniformDescription("BlockOutlineDraw", UniformType.UNIFORM_BUFFER));
            var blend = new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA, BlendFactor.ONE, BlendFactor.ZERO);
            var depth = new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false);
            var state = new CreateInfo("Block selection outline", shaders, List.of(new CreateInfo.VertexBuffer(0, stride, 0)),
                    attributes, uniforms, 0, depth, PolygonMode.FILL, false, List.of(new ColorTargetState(blend)),
                    wideLines ? PrimitiveTopology.DEBUG_LINES : PrimitiveTopology.TRIANGLES);
            pipeline = RenderPearlPlatform.compilePipeline(renderDevice, state, colorFormat, depthFormat, 2);
        }
    }

    private static final String VERTEX = """
            layout(location=0) in vec3 position;
            #if !WIDE_LINES
            layout(location=1) in vec3 otherEndpoint;
            #endif
            layout(location=0) out float eyeZ;
            void main() {
                vec4 p = vec4(position, 1);
                eyeZ = dot(draw.eyeZ, p);
                vec4 clip = draw.transform * p;
                #if !WIDE_LINES
                vec4 other = vec4(otherEndpoint, 1);
                clip = expandWideLine(clip, draw.transform * other, clip, draw.viewport, eyeZ, dot(draw.eyeZ, other));
                #endif
                #if !OPENGL_CLIP_DEPTH
                clip.z = (clip.z + clip.w) * 0.5;
                #endif
                gl_Position = clip;
            }
            """;

    void draw(MemoryStack stack, RenderPassBackend pass, State outline, RenderArea view) {
        var memory = renderDevice.createCommandEncoder().transientMemory();
        int alignment = renderDevice.getDeviceInfo().limits().minUniformOffsetAlignment();
        int verticesPerEdge = wideLines ? 2 : VulkanWideLines.VERTICES_PER_SEGMENT;
        int vertexCount = EDGE_CORNERS.length / 2 * verticesPerEdge;
        try (var vertices = memory.allocateGpuMapped(vertexCount * stride, Float.BYTES, GpuBuffer.USAGE_VERTEX);
             var uniform = memory.allocateGpuMapped(UNIFORM_BYTES, alignment, GpuBuffer.USAGE_UNIFORM)) {
            FloatBuffer positions = vertices.data().asFloatBuffer();
            for (int i = 0; i < EDGE_CORNERS.length; i += 2) {
                int start = EDGE_CORNERS[i];
                int end = EDGE_CORNERS[i + 1];
                if (wideLines) {
                    putCorner(positions, outline.bounds, start);
                    putCorner(positions, outline.bounds, end);
                } else {
                    for (int vertex = 0; vertex < verticesPerEdge; vertex++) {
                        putCorner(positions, outline.bounds, start);
                        putCorner(positions, outline.bounds, end);
                    }
                }
            }
            uniform.data().put(0, outline.fog.constants(stack), 0, VulkanFogState.BYTES);
            VulkanWideLines.writeViewport(uniform.data(), VulkanFogState.BYTES, view);
            pass.setPipeline(pipeline);
            pass.setUniform(0, uniform.slice());
            pass.setVertexBuffer(0, vertices.slice());
            pass.draw(vertexCount, 1, 0, 0);
        }
    }

    private static void putCorner(FloatBuffer positions, AxisAlignedBB box, int corner) {
        positions.put((float) ((corner & 1) == 0 ? box.minX : box.maxX))
                .put((float) ((corner & 2) == 0 ? box.minY : box.maxY))
                .put((float) ((corner & 4) == 0 ? box.minZ : box.maxZ));
    }

    @Override
    public void close() {
        if (pipeline != null) pipeline.close();
    }
}
