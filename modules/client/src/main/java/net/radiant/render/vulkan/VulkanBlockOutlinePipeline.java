package net.radiant.render.vulkan;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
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
        String header = VulkanFogState.shaderHeader(renderDevice.vkDevice(), "vec2 viewport;")
                .replace("layout(push_constant)", "layout(std140, set=0, binding=0)");
        String vertex = header + "#define WIDE_LINES " + (wideLines ? "1\n" : "0\n") + VERTEX;
        String fragment = header + VulkanFogState.FRAGMENT_FOG + """
                layout(location=0) in float eyeZ;
                layout(location=0) out vec4 color;
                void main() {
                    color = vec4(applyFog(vec3(0), eyeZ), 0.4);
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
                    PrimitiveTopology.DEBUG_LINES);
            pipeline = RenderPearlPlatform.compilePipeline(renderDevice, state, colorFormat, depthFormat, 2);
        }
    }

    // A two-pixel aliased line repeats the center line along its minor window axis.
    static final String WIDE_LINE_OFFSET = """
            vec4 offsetWideLine(vec4 clip, vec4 other, vec2 viewport) {
                vec2 delta = abs((clip.xy * other.w - other.xy * clip.w) * viewport);
                vec2 axis = delta.x >= delta.y ? vec2(0,1) : vec2(1,0);
                clip.xy += axis * ((gl_VertexIndex & 2) == 0 ? -1.0 : 1.0) * clip.w / viewport;
                return clip;
            }
            """;

    private static final String VERTEX = "#if !WIDE_LINES\n" + WIDE_LINE_OFFSET + "#endif\n" + """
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
                clip = offsetWideLine(clip, draw.transform * vec4(otherEndpoint, 1), draw.viewport);
                #endif
                #if !OPENGL_CLIP_DEPTH
                clip.z = (clip.z + clip.w) * 0.5;
                #endif
                gl_Position = clip;
            }
            """;

    void draw(MemoryStack stack, RenderPassBackend pass, State outline, int width, int height) {
        var memory = renderDevice.createCommandEncoder().transientMemory();
        int alignment = renderDevice.getDeviceInfo().limits().minUniformOffsetAlignment();
        int copies = wideLines ? 1 : 2;
        int vertexCount = EDGE_CORNERS.length * copies;
        try (var vertices = memory.allocateGpuMapped(vertexCount * stride, Float.BYTES, GpuBuffer.USAGE_VERTEX);
             var uniform = memory.allocateGpuMapped(UNIFORM_BYTES, alignment, GpuBuffer.USAGE_UNIFORM)) {
            FloatBuffer positions = vertices.data().asFloatBuffer();
            for (int i = 0; i < EDGE_CORNERS.length; i += 2) {
                int start = EDGE_CORNERS[i];
                int end = EDGE_CORNERS[i + 1];
                for (int copy = 0; copy < copies; copy++) {
                    putCorner(positions, outline.bounds, start);
                    if (!wideLines) putCorner(positions, outline.bounds, end);
                    putCorner(positions, outline.bounds, end);
                    if (!wideLines) putCorner(positions, outline.bounds, start);
                }
            }
            uniform.data().put(0, outline.fog.constants(stack), 0, VulkanFogState.BYTES)
                    .putFloat(VulkanFogState.BYTES, width).putFloat(VulkanFogState.BYTES + Float.BYTES, height);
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
