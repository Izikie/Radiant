package net.radiant.render.vulkan;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.*;
import com.mojang.renderpearl.api.textures.*;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline.CreateInfo;
import com.mojang.renderpearl.backend.api.CommandEncoderBackend;
import com.mojang.renderpearl.backend.api.RenderPassBackend;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.util.TextureViewAndSampler;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.List;
import java.util.OptionalDouble;

import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_fragment_shader;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_vertex_shader;
import static org.lwjgl.vulkan.VK10.VK_FILTER_LINEAR;
import static org.lwjgl.vulkan.VK10.VK_SAMPLER_ADDRESS_MODE_REPEAT;

final class VulkanCelestialPipeline implements AutoCloseable {
    private static final int STRIDE = 5 * Float.BYTES;
    private static final int QUAD_BYTES = 4 * STRIDE;
    private static final int TRANSFORM_BYTES = 16 * Float.BYTES;
    private static final int UNIFORM_BYTES = TRANSFORM_BYTES + 4 * Float.BYTES;
    // OpenGL splits the quad along the diagonal between vertices 1 and 3.
    private static final short[] QUAD_INDICES = {0, 1, 3, 1, 2, 3};

    static final class Body {
        final int slot;
        boolean visible;
        private final byte[] vertices = new byte[QUAD_BYTES];
        private Matrix4f transform;
        private final Vector4f color = new Vector4f();
        private int textureId = -1;
        private VulkanTextureBindings.Image image;

        Body(boolean sun) {
            slot = sun ? 0 : 1;
        }

        void invalidateTexture() {
            textureId = -1;
        }

        void capture(ByteBuffer quad) {
            int id = glGetInteger(GL_TEXTURE_BINDING_2D);
            if (id != textureId) {
                image = VulkanTextureBindings.Image.capture();
                textureId = id;
            }
            try (MemoryStack stack = MemoryStack.stackPush()) {
                FloatBuffer floats = stack.mallocFloat(16);
                glGetFloatv(GL_MODELVIEW_MATRIX, floats);
                transform = VulkanSkyBackground.projectionModelView(floats);
                glGetFloatv(GL_CURRENT_COLOR, floats);
                color.set(floats);
            }
            quad.get(0, vertices);
            visible = true;
        }
    }

    private record Texture(VulkanTextureBindings.Image source, GpuTexture texture,
                           TextureViewAndSampler binding) implements AutoCloseable {
        @Override
        public void close() {
            binding.sampler().close();
            binding.view().close();
            texture.close();
        }
    }

    private final VulkanDevice renderDevice;
    private final Texture[] textures = new Texture[2];
    private BackendRenderPipeline pipeline;
    private GpuBuffer indices;

    VulkanCelestialPipeline(VulkanDevice renderDevice) {
        this.renderDevice = renderDevice;
    }

    void initialize(int format, int depthFormat) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = stack.malloc(QUAD_INDICES.length * Short.BYTES);
            data.asShortBuffer().put(QUAD_INDICES);
            indices = renderDevice.createBuffer(() -> "Celestial quad indices", GpuBuffer.USAGE_INDEX, data);
        }
        String header = "#version 450\n#define OPENGL_CLIP_DEPTH "
                + (renderDevice.vkDevice().getCapabilities().VK_EXT_depth_clip_control ? "1\n" : "0\n")
                + "layout(std140, set=0, binding=0) uniform DynamicTransforms { mat4 transform; vec4 color; } body;\n";
        try (var vertex = VulkanSkyBackground.skyShader(header + """
                layout(location=0) in vec3 position;
                layout(location=1) in vec2 texCoord;
                layout(location=0) out vec2 uv;
                void main() {
                    uv = texCoord;
                    vec4 clip = body.transform * vec4(position, 1);
                    #if !OPENGL_CLIP_DEPTH
                    clip.z = (clip.z + clip.w) * 0.5;
                    #endif
                    gl_Position = clip;
                }
                """, ShaderType.VERTEX, shaderc_glsl_vertex_shader);
             var fragment = VulkanSkyBackground.skyShader(header + """
                layout(set=0, binding=1) uniform sampler2D Sampler0;
                layout(location=0) in vec2 uv;
                layout(location=0) out vec4 color;
                void main() { color = texture(Sampler0, uv) * body.color; }
                """, ShaderType.FRAGMENT, shaderc_glsl_fragment_shader)) {
            var state = new CreateInfo("Celestial",
                    List.of(new CreateInfo.Shader("Celestial vertex", "main", vertex),
                            new CreateInfo.Shader("Celestial fragment", "main", fragment)),
                    List.of(new CreateInfo.VertexBuffer(0, STRIDE, 0)),
                    List.of(new CreateInfo.AttribBinding(0, 0, 0, GpuFormat.RGB32_FLOAT),
                            new CreateInfo.AttribBinding(0, 1, 3 * Float.BYTES, GpuFormat.RG32_FLOAT)),
                    List.of(new BindGroupLayout.UniformDescription("DynamicTransforms", UniformType.UNIFORM_BUFFER),
                            new BindGroupLayout.UniformDescription("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER)),
                    0, new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false),
                    PolygonMode.FILL, true, List.of(new ColorTargetState(BlendFunction.OVERLAY)), PrimitiveTopology.QUADS);
            pipeline = RenderPearlPlatform.compilePipeline(renderDevice, state, format, depthFormat);
        }
    }

    void prepare(CommandEncoderBackend encoder, Body body) {
        if (!body.visible) return;
        Texture previous = textures[body.slot];
        if (previous != null && previous.source == body.image) return;

        var image = body.image;
        String name = body.slot == 0 ? "Sun" : "Moon phases";
        GpuTexture texture = renderDevice.createTexture(name, GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                GpuFormat.RGBA8_UNORM, image.width(), image.height(), 1, 1);
        GpuTextureView view = null;
        GpuSampler sampler = null;
        try {
            view = renderDevice.createTextureView(texture, 0, 1);
            FilterMode filter = image.filter() == VK_FILTER_LINEAR ? FilterMode.LINEAR : FilterMode.NEAREST;
            sampler = renderDevice.createSampler(addressMode(image.wrapU()), addressMode(image.wrapV()),
                    filter, filter, 1, OptionalDouble.of(0));
            encoder.writeToTexture(texture, image.pixels().duplicate(), 0, 0, 0, 0, image.width(), image.height());
            textures[body.slot] = new Texture(image, texture, new TextureViewAndSampler(view, sampler));
        } catch (RuntimeException | Error e) {
            if (sampler != null) sampler.close();
            if (view != null) view.close();
            texture.close();
            throw e;
        }
        if (previous != null) previous.close();
    }

    private static AddressMode addressMode(int wrap) {
        return wrap == VK_SAMPLER_ADDRESS_MODE_REPEAT ? AddressMode.REPEAT : AddressMode.CLAMP_TO_EDGE;
    }

    void draw(RenderPassBackend pass, Body body) {
        if (!body.visible) return;
        int alignment = renderDevice.getDeviceInfo().limits().minUniformOffsetAlignment();
        var memory = renderDevice.createCommandEncoder().transientMemory();
        pass.setPipeline(pipeline);
        pass.setUniform(1, textures[body.slot].binding);
        try (var uniform = memory.allocateGpuMapped(UNIFORM_BYTES, alignment, GpuBuffer.USAGE_UNIFORM);
             var vertices = memory.allocateGpuMapped(QUAD_BYTES, Float.BYTES, GpuBuffer.USAGE_VERTEX)) {
            ByteBuffer data = uniform.data();
            body.transform.get(0, data);
            body.color.get(TRANSFORM_BYTES, data);
            vertices.data().put(body.vertices);
            pass.setUniform(0, uniform.slice());
            pass.setVertexBuffer(0, vertices.slice());
        }
        pass.setIndexBuffer(indices, IndexType.SHORT);
        pass.drawIndexed(QUAD_INDICES.length, 1, 0, 0, 0);
    }

    @Override
    public void close() {
        if (pipeline != null) pipeline.close();
        if (indices != null) indices.close();
        for (Texture texture : textures) if (texture != null) texture.close();
    }
}
