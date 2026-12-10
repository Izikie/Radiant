package net.radiant.render.vulkan;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.*;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline.CreateInfo;
import com.mojang.renderpearl.backend.api.RenderPassBackend;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.Optional;

import static org.lwjgl.opengl.GL11.*;
import static com.mojang.renderpearl.api.pipeline.ColorTargetState.*;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_fragment_shader;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_vertex_shader;
import static org.lwjgl.vulkan.VK10.VK_FILTER_LINEAR;
import static org.lwjgl.vulkan.VK10.VK_SAMPLER_ADDRESS_MODE_REPEAT;

final class VulkanCloudPipeline implements AutoCloseable {
    private static final int STRIDE = 24;

    static final class State {
        boolean visible, afterTerrain, fancy;
        int colorPass;
        private byte[] mesh;
        private final VulkanFogState draw = new VulkanFogState();
        private int textureId = -1;
        private VulkanTextureBindings.Image image;

        void invalidateTexture() {
            textureId = -1;
        }

        void capture(byte[] vertices, boolean fancy, int colorPass) {
            int id = glGetInteger(GL_TEXTURE_BINDING_2D);
            if (id != textureId) {
                image = VulkanTextureBindings.Image.capture();
                textureId = id;
            }
            draw.capture();
            this.fancy = fancy;
            this.colorPass = colorPass;
            mesh = vertices;
            visible = true;
        }
    }

    private final VulkanDevice renderDevice;
    private VulkanTexture texture;
    private VulkanTextureBindings.Image uploadedImage;
    private GpuBuffer vertices;
    private byte[] uploadedMesh;
    private final BackendRenderPipeline[] colorPipelines = new BackendRenderPipeline[3];
    private BackendRenderPipeline depthPipeline;

    VulkanCloudPipeline(VulkanDevice renderDevice) {
        this.renderDevice = renderDevice;
    }

    void initialize(int format, int depthFormat) {
        String header = VulkanFogState.shaderHeader(renderDevice.vkDevice())
                .replace("layout(push_constant)", "layout(std140, set=0, binding=1)");
        String vertex = header + """
                layout(location=0) in vec3 position;
                layout(location=1) in vec2 texCoord;
                layout(location=2) in vec4 vertexColor;
                layout(location=0) out vec2 uv;
                layout(location=1) flat out vec4 tint;
                layout(location=2) out float eyeZ;
                void main() {
                    uv = texCoord;
                    tint = vertexColor;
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
                layout(set=0,binding=0) uniform sampler2D cloudTexture;
                layout(location=0) in vec2 uv;
                layout(location=1) flat in vec4 tint;
                layout(location=2) in float eyeZ;
                layout(location=0) out vec4 color;
                void main() {
                    color = texture(cloudTexture, uv) * tint;
                    if (color.a <= draw.fogColorAndAlphaRef.a) discard;
                    color.rgb = applyFog(color.rgb, eyeZ);
                }
                """;
        try (var vertexModule = VulkanGraphics.spirvModule(vertex,
                     ShaderType.VERTEX, shaderc_glsl_vertex_shader, "clouds.vert");
             var fragmentModule = VulkanGraphics.spirvModule(fragment,
                     ShaderType.FRAGMENT, shaderc_glsl_fragment_shader, "clouds.frag")) {
            var shaderStages = List.of(new CreateInfo.Shader("Cloud vertex", "main", vertexModule),
                    new CreateInfo.Shader("Cloud fragment", "main", fragmentModule));
            var blend = new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA,
                    BlendFactor.ONE, BlendFactor.ZERO);
            int[] colorMasks = {WRITE_GREEN | WRITE_BLUE | WRITE_ALPHA, WRITE_RED | WRITE_ALPHA, WRITE_ALL};
            for (int pass = 0; pass < colorPipelines.length; pass++) {
                var target = new ColorTargetState(Optional.of(blend), GpuFormat.RGBA8_UNORM, colorMasks[pass]);
                colorPipelines[pass] = compile("Cloud color " + pass, shaderStages, target, format, depthFormat);
            }
            var depthOnly = new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM, WRITE_NONE);
            depthPipeline = compile("Fancy cloud depth", shaderStages, depthOnly, format, depthFormat);
        }
    }

    private BackendRenderPipeline compile(String name, List<CreateInfo.Shader> shaders, ColorTargetState target,
                                          int format, int depthFormat) {
        var attributes = List.of(new CreateInfo.AttribBinding(0, 0, 0, GpuFormat.RGB32_FLOAT),
                new CreateInfo.AttribBinding(0, 1, 12, GpuFormat.RG32_FLOAT),
                new CreateInfo.AttribBinding(0, 2, 20, GpuFormat.RGBA8_UNORM));
        var uniforms = List.of(new BindGroupLayout.UniformDescription("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER),
                new BindGroupLayout.UniformDescription("CloudDraw", UniformType.UNIFORM_BUFFER));
        var state = new CreateInfo(name, shaders, List.of(new CreateInfo.VertexBuffer(0, STRIDE, 0)),
                attributes, uniforms, 0, new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, true),
                PolygonMode.FILL, false, List.of(target), PrimitiveTopology.QUADS);
        return RenderPearlPlatform.compilePipeline(renderDevice, state, format, depthFormat);
    }

    void prepare(State state) {
        var image = state.image;
        if (uploadedImage != image) {
            var replacement = VulkanTexture.createSampled(renderDevice, "Clouds", image.width(), image.height(),
                    new ByteBuffer[]{image.pixels().duplicate()},
                    image.filter() == VK_FILTER_LINEAR ? FilterMode.LINEAR : FilterMode.NEAREST,
                    addressMode(image.wrapU()), addressMode(image.wrapV()));
            if (texture != null) texture.close();
            texture = replacement;
            uploadedImage = image;
        }
        if (uploadedMesh != state.mesh) {
            if (vertices == null || vertices.size() != state.mesh.length) {
                var replacement = renderDevice.createBuffer(() -> "Cloud vertices",
                        GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE, state.mesh.length);
                if (vertices != null) vertices.close();
                vertices = replacement;
            }
            try (var mapped = vertices.map(false, true)) {
                mapped.data().put(state.mesh);
            }
            uploadedMesh = state.mesh;
        }
    }

    private static AddressMode addressMode(int wrap) {
        return wrap == VK_SAMPLER_ADDRESS_MODE_REPEAT ? AddressMode.REPEAT : AddressMode.CLAMP_TO_EDGE;
    }

    void draw(MemoryStack stack, RenderPassBackend pass, GpuBuffer indices, State state) {
        var memory = renderDevice.createCommandEncoder().transientMemory();
        int alignment = renderDevice.getDeviceInfo().limits().minUniformOffsetAlignment();
        try (var uniform = memory.allocateGpuMapped(VulkanFogState.BYTES, alignment, GpuBuffer.USAGE_UNIFORM)) {
            uniform.data().put(state.draw.constants(stack));
            pass.setVertexBuffer(0, vertices.slice());
            pass.setIndexBuffer(indices, IndexType.INT);
            int quads = state.mesh.length / (STRIDE * 4);
            if (state.fancy) draw(pass, depthPipeline, uniform.slice(), quads);
            draw(pass, colorPipelines[state.colorPass], uniform.slice(), quads);
        }
    }

    private void draw(RenderPassBackend pass, BackendRenderPipeline pipeline, GpuBufferSlice uniform, int quads) {
        pass.setPipeline(pipeline);
        pass.setUniform(0, texture.renderPearlBinding());
        pass.setUniform(1, uniform);
        for (int first = 0; first < quads; first += VulkanQuadIndices.CAPACITY) {
            int count = Math.min(quads - first, VulkanQuadIndices.CAPACITY);
            pass.drawIndexed(count * 6, 1, 0, first * 4, 0);
        }
    }

    @Override
    public void close() {
        for (BackendRenderPipeline pipeline : colorPipelines) if (pipeline != null) pipeline.close();
        if (depthPipeline != null) depthPipeline.close();
        if (texture != null) texture.close();
        if (vertices != null) vertices.close();
    }
}
