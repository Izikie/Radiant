package net.radiant.render.vulkan;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.*;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline.CreateInfo;
import com.mojang.renderpearl.backend.api.RenderPassBackend;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import net.minecraft.client.Minecraft;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_fragment_shader;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_vertex_shader;
import static org.lwjgl.vulkan.VK10.VK_FILTER_LINEAR;
import static org.lwjgl.vulkan.VK10.VK_SAMPLER_ADDRESS_MODE_REPEAT;

final class VulkanWeatherPipeline implements AutoCloseable {
    private static final int QUAD_WORDS = 4 * VulkanParticleVertices.STRIDE / Integer.BYTES;

    private record Batch(int texture, int[] vertices) {}

    static final class State {
        private final List<Batch> batches = new ArrayList<>();
        private final int[] textureIds = {-1, -1};
        private final VulkanTextureBindings.Image[] images = new VulkanTextureBindings.Image[2];
        private final VulkanFogState draw = new VulkanFogState();
        private int bytes;
        int[] lightmap;

        boolean isEmpty() {
            return batches.isEmpty();
        }

        void clear() {
            batches.clear();
            bytes = 0;
            lightmap = null;
        }

        void invalidateTextures() {
            Arrays.fill(textureIds, -1);
        }

        void add(int texture, int[] vertices) {
            if (batches.isEmpty()) {
                draw.capture();
                lightmap = Minecraft.get().entityRenderer.copyTerrainLightmap();
            }
            int id = glGetInteger(GL_TEXTURE_BINDING_2D);
            if (id != textureIds[texture]) {
                images[texture] = VulkanTextureBindings.Image.capture();
                textureIds[texture] = id;
            }
            batches.add(new Batch(texture, vertices));
            bytes += vertices.length * Integer.BYTES;
        }
    }

    private final VulkanDevice renderDevice;
    private final VulkanTexture[] textures = new VulkanTexture[2];
    private final VulkanTextureBindings.Image[] uploaded = new VulkanTextureBindings.Image[2];
    private BackendRenderPipeline pipeline;

    VulkanWeatherPipeline(VulkanDevice renderDevice) {
        this.renderDevice = renderDevice;
    }

    void initialize(int colorFormat, int depthFormat) {
        String header = VulkanFogState.shaderHeader(renderDevice.vkDevice())
                .replace("layout(push_constant)", "layout(std140, set=0, binding=2)");
        String fragment = header + VulkanFogState.FRAGMENT_FOG + """
                layout(set=0,binding=0) uniform sampler2D weatherTexture;
                layout(set=0,binding=1) uniform sampler2D lightmap;
                layout(location=0) in vec2 uv;
                layout(location=1) flat in vec4 tint;
                layout(location=2) in float eyeZ;
                layout(location=3) in vec2 lightCoord;
                layout(location=0) out vec4 color;
                void main() {
                    color = texture(weatherTexture, uv) * tint;
                    if (color.a <= draw.fogColorAndAlphaRef.a) discard;
                    color.rgb = applyFog(color.rgb * texture(lightmap, lightCoord).rgb, eyeZ);
                }
                """;
        try (var vertex = VulkanGraphics.spirvModule(header + VulkanParticleVertices.SHADER,
                     ShaderType.VERTEX, shaderc_glsl_vertex_shader, "weather.vert");
             var pixel = VulkanGraphics.spirvModule(fragment,
                     ShaderType.FRAGMENT, shaderc_glsl_fragment_shader, "weather.frag")) {
            var shaders = List.of(new CreateInfo.Shader("Weather vertex", "main", vertex),
                    new CreateInfo.Shader("Weather fragment", "main", pixel));
            var blend = new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA,
                    BlendFactor.ONE, BlendFactor.ZERO);
            var state = new CreateInfo("Weather", shaders, VulkanParticleVertices.BUFFERS, VulkanParticleVertices.ATTRIBUTES,
                    List.of(new BindGroupLayout.UniformDescription("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER),
                            new BindGroupLayout.UniformDescription("Sampler2", UniformType.COMBINED_IMAGE_SAMPLER),
                            new BindGroupLayout.UniformDescription("WeatherDraw", UniformType.UNIFORM_BUFFER)),
                    0, new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false), PolygonMode.FILL, false,
                    List.of(new ColorTargetState(blend)), PrimitiveTopology.QUADS);
            pipeline = RenderPearlPlatform.compilePipeline(renderDevice, state, colorFormat, depthFormat);
        }
    }

    void prepare(State weather) {
        for (int slot = 0; slot < weather.images.length; slot++) {
            var image = weather.images[slot];
            if (image == null || image == uploaded[slot]) continue;
            var replacement = VulkanTexture.createSampled(renderDevice, slot == 0 ? "Rain" : "Snow", image.width(), image.height(),
                    new ByteBuffer[]{image.pixels().duplicate()},
                    image.filter() == VK_FILTER_LINEAR ? FilterMode.LINEAR : FilterMode.NEAREST,
                    addressMode(image.wrapU()), addressMode(image.wrapV()));
            if (textures[slot] != null) textures[slot].close();
            textures[slot] = replacement;
            uploaded[slot] = image;
        }
    }

    private static AddressMode addressMode(int wrap) {
        return wrap == VK_SAMPLER_ADDRESS_MODE_REPEAT ? AddressMode.REPEAT : AddressMode.CLAMP_TO_EDGE;
    }

    void draw(MemoryStack stack, RenderPassBackend pass, GpuBuffer indices, VulkanTexture lightmap, State weather) {
        var memory = renderDevice.createCommandEncoder().transientMemory();
        int alignment = renderDevice.getDeviceInfo().limits().minUniformOffsetAlignment();
        try (var vertices = memory.allocateGpuMapped(weather.bytes, Float.BYTES, GpuBuffer.USAGE_VERTEX);
             var uniform = memory.allocateGpuMapped(VulkanFogState.BYTES, alignment, GpuBuffer.USAGE_UNIFORM)) {
            var target = vertices.data().asIntBuffer();
            for (Batch batch : weather.batches) target.put(batch.vertices);
            uniform.data().put(0, weather.draw.constants(stack), 0, VulkanFogState.BYTES);
            pass.setPipeline(pipeline);
            pass.setUniform(1, lightmap.renderPearlBinding());
            pass.setUniform(2, uniform.slice());
            pass.setVertexBuffer(0, vertices.slice());
            pass.setIndexBuffer(indices, IndexType.INT);
            int firstIndex = 0;
            for (Batch batch : weather.batches) {
                int indexCount = batch.vertices.length / QUAD_WORDS * 6;
                pass.setUniform(0, textures[batch.texture].renderPearlBinding());
                pass.drawIndexed(indexCount, 1, firstIndex, 0, 0);
                firstIndex += indexCount;
            }
        }
    }

    @Override
    public void close() {
        if (pipeline != null) pipeline.close();
        for (VulkanTexture texture : textures) {
            if (texture != null) texture.close();
        }
    }
}
