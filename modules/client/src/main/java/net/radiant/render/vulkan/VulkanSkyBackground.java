package net.radiant.render.vulkan;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.*;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline.CreateInfo;
import com.mojang.renderpearl.backend.api.RenderPassBackend;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.frontend.shaders.SPIRVModule;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.List;

import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.system.MemoryUtil.memAlloc;
import static org.lwjgl.system.MemoryUtil.memFree;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_fragment_shader;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_vertex_shader;

final class VulkanSkyBackground implements AutoCloseable {
    record State(Matrix4f transform, Vector4f eyeZ, Vector3f color, int cells,
                 Vector3f fogColor, float planeY, Vector4f fog) {}

    static State capture(boolean upper, int radius) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer matrix = stack.mallocFloat(16);
            glGetFloatv(GL_MODELVIEW_MATRIX, matrix);
            Vector4f eyeZ = new Vector4f(matrix.get(2), matrix.get(6), matrix.get(10), matrix.get(14));
            Matrix4f transform = projectionModelView(matrix);
            FloatBuffer fogColor = stack.mallocFloat(4);
            glGetFloatv(GL_FOG_COLOR, fogColor);
            int cells = 2 * radius + 1;
            FloatBuffer color = stack.mallocFloat(4);
            glGetFloatv(GL_CURRENT_COLOR, color);
            Vector4f fog = new Vector4f(glGetInteger(GL_FOG_MODE), glGetFloat(GL_FOG_START),
                    glGetFloat(GL_FOG_END), glGetFloat(GL_FOG_DENSITY));
            return new State(transform, eyeZ, new Vector3f(color), cells,
                    new Vector3f(fogColor), upper ? 16 : -16, fog);
        }
    }

    static Matrix4f projectionModelView(FloatBuffer matrix) {
        int previousMode = glGetInteger(GL_MATRIX_MODE);
        glMatrixMode(GL_PROJECTION);
        glPushMatrix();
        try {
            glMultMatrixf(matrix);
            glGetFloatv(GL_PROJECTION_MATRIX, matrix);
        } finally {
            glPopMatrix();
            glMatrixMode(previousMode);
        }
        return new Matrix4f().set(matrix);
    }

    record Stars(Matrix4f transform, float brightness, byte[] positions) {}

    static Stars captureStars(byte[] positions, float brightness) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer modelView = stack.mallocFloat(16);
            glGetFloatv(GL_MODELVIEW_MATRIX, modelView);
            return new Stars(projectionModelView(modelView), brightness, positions);
        }
    }

    private static final int FAN_VERTICES = 18;
    private static final int POSITION_COLOR_STRIDE = 16;
    record Twilight(Matrix4f transform, byte[] vertices) {}

    static Twilight captureTwilight(ByteBuffer vertices) {
        byte[] fan = new byte[FAN_VERTICES * POSITION_COLOR_STRIDE];
        vertices.get(0, fan);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer modelView = stack.mallocFloat(16);
            glGetFloatv(GL_MODELVIEW_MATRIX, modelView);
            return new Twilight(projectionModelView(modelView), fan);
        }
    }

    private static final String CONSTANTS = """
            layout(std140, set=0, binding=0) uniform Sky {
                mat4 transform;
                vec4 eyeZ;
                vec3 color;
                int cells;
                vec3 fogColor;
                float planeY;
                vec4 fog;
            } sky;
            """;
    private static final String VERTEX = """
            layout(location=0) in ivec2 cellCorner;
            layout(location=0) out float eyeZ;
            void main() {
                int cells = sky.cells;
                ivec2 cell = ivec2(gl_InstanceIndex / cells, gl_InstanceIndex % cells) - cells / 2;
                ivec2 corner = cellCorner;
                if (sky.planeY < 0) corner.x = 1 - corner.x;
                vec2 xz = vec2(cell + corner) * 64.0;
                vec4 position = vec4(xz.x, sky.planeY, xz.y, 1);
                eyeZ = dot(sky.eyeZ, position);
                vec4 clip = sky.transform * position;
                #if !OPENGL_CLIP_DEPTH
                clip.z = (clip.z + clip.w) * 0.5;
                #endif
                gl_Position = clip;
            }
            """;
    private static final String FRAGMENT = """
            layout(location=0) in float eyeZ;
            layout(location=0) out vec4 color;
            void main() {
                float d = abs(eyeZ);
                float f;
                if (sky.fog.x == 2048.0) f = exp(-sky.fog.w * d); // GL_EXP
                else if (sky.fog.x == 2049.0) f = exp(-pow(sky.fog.w * d, 2.0)); // GL_EXP2
                else f = (sky.fog.z - d) / max(sky.fog.z - sky.fog.y, 0.0001);
                color = vec4(mix(sky.fogColor.rgb, sky.color.rgb, clamp(f, 0.0, 1.0)), 1);
            }
            """;
    private static final int[] CELL_CORNERS = {0, 0, 1, 0, 0, 1, 1, 0, 1, 1, 0, 1};
    private static final int UNIFORM_BYTES = 128;
    private static final int TRANSFORM_BYTES = 16 * Float.BYTES;
    private static final int STAR_UNIFORM_BYTES = TRANSFORM_BYTES + 4 * Float.BYTES;
    private static final int POSITION_STRIDE = 3 * Float.BYTES;
    private final VulkanDevice renderDevice;
    private BackendRenderPipeline pipeline;
    private BackendRenderPipeline twilightPipeline;
    private BackendRenderPipeline starPipeline;
    private GpuBuffer corners;
    private GpuBuffer starVertices;
    private GpuBuffer starIndices;
    private int starIndexCount;
    private byte[] uploadedStars;

    VulkanSkyBackground(VulkanDevice renderDevice) {
        this.renderDevice = renderDevice;
    }

    void initialize(int format, int depthFormat) {
        String header = "#version 450\n#define OPENGL_CLIP_DEPTH "
                + (renderDevice.vkDevice().getCapabilities().VK_EXT_depth_clip_control ? "1\n" : "0\n");
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer cornerData = stack.malloc(CELL_CORNERS.length * Integer.BYTES);
            cornerData.asIntBuffer().put(CELL_CORNERS);
            corners = renderDevice.createBuffer(() -> "Sky cell corners", GpuBuffer.USAGE_VERTEX, cornerData);
            try (var vertex = skyShader(header + CONSTANTS + VERTEX, ShaderType.VERTEX, shaderc_glsl_vertex_shader);
                 var fragment = skyShader(header + CONSTANTS + FRAGMENT, ShaderType.FRAGMENT, shaderc_glsl_fragment_shader)) {
                var state = new CreateInfo("Sky background",
                        List.of(new CreateInfo.Shader("Sky vertex", "main", vertex),
                                new CreateInfo.Shader("Sky fragment", "main", fragment)),
                        List.of(new CreateInfo.VertexBuffer(0, 2 * Integer.BYTES, 0)),
                        List.of(new CreateInfo.AttribBinding(0, 0, 0, GpuFormat.RG32_SINT)),
                        List.of(new BindGroupLayout.UniformDescription("Sky", UniformType.UNIFORM_BUFFER)),
                        0, new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false),
                        PolygonMode.FILL, true, List.of(ColorTargetState.DEFAULT), PrimitiveTopology.TRIANGLES);
                pipeline = RenderPearlPlatform.compilePipeline(renderDevice, state, format, depthFormat);
            }
        }
        twilightPipeline = compileTwilightPipeline(header, format, depthFormat);
        starPipeline = compileStarsPipeline(header, format, depthFormat);
    }

    private BackendRenderPipeline compileStarsPipeline(String header, int format, int depthFormat) {
        String uniforms = """
                layout(std140, set=0, binding=0) uniform DynamicTransforms {
                    mat4 transform;
                    float brightness;
                } stars;
                """;
        try (var vertex = skyShader(header + uniforms + """
                layout(location=0) in vec3 position;
                void main() {
                    vec4 clip = stars.transform * vec4(position, 1);
                    #if !OPENGL_CLIP_DEPTH
                    clip.z = (clip.z + clip.w) * 0.5;
                    #endif
                    gl_Position = clip;
                }
                """, ShaderType.VERTEX, shaderc_glsl_vertex_shader);
             var fragment = skyShader(header + uniforms + """
                layout(location=0) out vec4 color;
                void main() { color = vec4(stars.brightness); }
                """, ShaderType.FRAGMENT, shaderc_glsl_fragment_shader)) {
            var state = new CreateInfo("Stars",
                    List.of(new CreateInfo.Shader("Stars vertex", "main", vertex),
                            new CreateInfo.Shader("Stars fragment", "main", fragment)),
                    List.of(new CreateInfo.VertexBuffer(0, POSITION_STRIDE, 0)),
                    List.of(new CreateInfo.AttribBinding(0, 0, 0, GpuFormat.RGB32_FLOAT)),
                    List.of(new BindGroupLayout.UniformDescription("DynamicTransforms", UniformType.UNIFORM_BUFFER)),
                    0, new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false),
                    PolygonMode.FILL, true, List.of(new ColorTargetState(BlendFunction.OVERLAY)), PrimitiveTopology.QUADS);
            return RenderPearlPlatform.compilePipeline(renderDevice, state, format, depthFormat);
        }
    }

    private BackendRenderPipeline compileTwilightPipeline(String header, int format, int depthFormat) {
        try (var vertex = skyShader(header + """
                layout(std140, set=0, binding=0) uniform DynamicTransforms { mat4 transform; } transforms;
                layout(location=0) in vec3 position;
                layout(location=1) in vec4 vertexColor;
                layout(location=0) out vec4 color;
                void main() {
                    vec4 clip = transforms.transform * vec4(position, 1);
                    #if !OPENGL_CLIP_DEPTH
                    clip.z = (clip.z + clip.w) * 0.5;
                    #endif
                    gl_Position = clip;
                    color = vertexColor;
                }
                """, ShaderType.VERTEX, shaderc_glsl_vertex_shader);
             var fragment = skyShader(header + """
                layout(location=0) in vec4 color;
                layout(location=0) out vec4 result;
                void main() { result = color; }
                """, ShaderType.FRAGMENT, shaderc_glsl_fragment_shader)) {
            var blend = new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA,
                    BlendFactor.ONE, BlendFactor.ZERO);
            var state = new CreateInfo("Sunrise sunset",
                    List.of(new CreateInfo.Shader("Twilight vertex", "main", vertex),
                            new CreateInfo.Shader("Twilight fragment", "main", fragment)),
                    List.of(new CreateInfo.VertexBuffer(0, POSITION_COLOR_STRIDE, 0)),
                    List.of(new CreateInfo.AttribBinding(0, 0, 0, GpuFormat.RGB32_FLOAT),
                            new CreateInfo.AttribBinding(0, 1, 3 * Float.BYTES, GpuFormat.RGBA8_UNORM)),
                    List.of(new BindGroupLayout.UniformDescription("DynamicTransforms", UniformType.UNIFORM_BUFFER)),
                    0, new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false),
                    PolygonMode.FILL, true, List.of(new ColorTargetState(blend)), PrimitiveTopology.TRIANGLE_FAN);
            return RenderPearlPlatform.compilePipeline(renderDevice, state, format, depthFormat);
        }
    }

    static SPIRVModule skyShader(String source, ShaderType type, int kind) {
        return VulkanGraphics.withSpirv(source, kind, "Sky " + type.getName(),
                bytes -> new SPIRVModule(memAlloc(bytes.remaining()).put(bytes).flip(), type));
    }

    void draw(RenderPassBackend pass, State sky) {
        int alignment = renderDevice.getDeviceInfo().limits().minUniformOffsetAlignment();
        pass.setPipeline(pipeline);
        try (var uniform = renderDevice.createCommandEncoder().transientMemory()
                .allocateGpuMapped(UNIFORM_BYTES, alignment, GpuBuffer.USAGE_UNIFORM)) {
            ByteBuffer data = uniform.data();
            sky.transform.get(0, data);
            sky.eyeZ.get(64, data);
            sky.color.get(80, data);
            data.putInt(92, sky.cells);
            sky.fogColor.get(96, data);
            data.putFloat(108, sky.planeY);
            sky.fog.get(112, data);
            pass.setUniform(0, uniform.slice());
        }
        pass.setVertexBuffer(0, corners.slice());
        pass.draw(CELL_CORNERS.length / 2, sky.cells * sky.cells, 0, 0);
    }

    void drawTwilight(RenderPassBackend pass, Twilight twilight) {
        int alignment = renderDevice.getDeviceInfo().limits().minUniformOffsetAlignment();
        var memory = renderDevice.createCommandEncoder().transientMemory();
        pass.setPipeline(twilightPipeline);
        try (var uniform = memory.allocateGpuMapped(TRANSFORM_BYTES, alignment, GpuBuffer.USAGE_UNIFORM);
             var vertices = memory.allocateGpuMapped(twilight.vertices.length, Float.BYTES, GpuBuffer.USAGE_VERTEX)) {
            twilight.transform.get(0, uniform.data());
            vertices.data().put(twilight.vertices);
            pass.setUniform(0, uniform.slice());
            pass.setVertexBuffer(0, vertices.slice());
        }
        pass.draw(FAN_VERTICES, 1, 0, 0);
    }

    void prepareStars(Stars stars) {
        if (uploadedStars == stars.positions) return;

        int quads = stars.positions.length / (4 * POSITION_STRIDE);
        int indexCount = quads * 6;
        if (starIndices == null || starIndices.size() < (long) indexCount * Integer.BYTES) {
            GpuBuffer replacement = VulkanQuadIndices.create(renderDevice, quads);
            if (starIndices != null) starIndices.close();
            starIndices = replacement;
        }
        ByteBuffer data = memAlloc(stars.positions.length);
        try {
            GpuBuffer replacement = renderDevice.createBuffer(() -> "Star positions", GpuBuffer.USAGE_VERTEX,
                    data.put(stars.positions).flip());
            if (starVertices != null) starVertices.close();
            starVertices = replacement;
        } finally {
            memFree(data);
        }
        starIndexCount = indexCount;
        uploadedStars = stars.positions;
    }

    void drawStars(RenderPassBackend pass, Stars stars) {
        int alignment = renderDevice.getDeviceInfo().limits().minUniformOffsetAlignment();
        pass.setPipeline(starPipeline);
        try (var uniform = renderDevice.createCommandEncoder().transientMemory()
                .allocateGpuMapped(STAR_UNIFORM_BYTES, alignment, GpuBuffer.USAGE_UNIFORM)) {
            ByteBuffer data = uniform.data();
            stars.transform.get(0, data);
            data.putFloat(TRANSFORM_BYTES, stars.brightness);
            pass.setUniform(0, uniform.slice());
        }
        pass.setVertexBuffer(0, starVertices.slice());
        pass.setIndexBuffer(starIndices, IndexType.INT);
        pass.drawIndexed(starIndexCount, 1, 0, 0, 0);
    }

    @Override
    public void close() {
        if (starVertices != null) starVertices.close();
        if (starIndices != null) starIndices.close();
        if (starPipeline != null) starPipeline.close();
        if (twilightPipeline != null) twilightPipeline.close();
        if (pipeline != null) pipeline.close();
        if (corners != null) corners.close();
    }
}
