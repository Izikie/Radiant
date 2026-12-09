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
import net.minecraft.client.Minecraft;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_fragment_shader;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_vertex_shader;
import static org.lwjgl.vulkan.VK10.VK_FILTER_LINEAR;
import static org.lwjgl.vulkan.VK10.VK_SAMPLER_ADDRESS_MODE_REPEAT;

final class VulkanParticlePipeline implements AutoCloseable {
    private static final int UNIFORM_BYTES = VulkanFogState.BYTES + 16;
    private static final int QUAD_WORDS = 4 * VulkanParticleVertices.STRIDE / Integer.BYTES;

    private record Batch(boolean blockAtlas, boolean depthWrite, boolean mipmapped, int[] vertices) {}

    static final class State {
        private final List<Batch> batches = new ArrayList<>();
        private final VulkanFogState fog = new VulkanFogState();
        private int bytes;
        private int sheetId = -1;
        private VulkanTextureBindings.Image sheet;
        int[] lightmap;

        boolean isEmpty() {
            return batches.isEmpty();
        }

        void clear() {
            batches.clear();
            bytes = 0;
            lightmap = null;
        }

        void invalidateTexture() {
            sheetId = -1;
            sheet = null;
        }

        void add(boolean blockAtlas, boolean depthWrite, int[] vertices) {
            if (batches.isEmpty()) {
                fog.capture();
                lightmap = Minecraft.get().entityRenderer.copyTerrainLightmap();
            }
            boolean mipmapped = false;
            if (blockAtlas) {
                int filter = glGetTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER);
                mipmapped = filter != GL_NEAREST && filter != GL_LINEAR;
            } else {
                int id = glGetInteger(GL_TEXTURE_BINDING_2D);
                if (id != sheetId) {
                    sheet = VulkanTextureBindings.Image.capture();
                    sheetId = id;
                }
            }
            batches.add(new Batch(blockAtlas, depthWrite, mipmapped, vertices));
            bytes += vertices.length * Integer.BYTES;
        }
    }

    private final VulkanDevice renderDevice;
    private BackendRenderPipeline depthWritePipeline, translucentPipeline;
    private VulkanTexture sheetTexture;
    private VulkanTextureBindings.Image uploadedSheet;

    VulkanParticlePipeline(VulkanDevice renderDevice) {
        this.renderDevice = renderDevice;
    }

    void initialize(int colorFormat, int depthFormat) {
        String header = VulkanFogState.shaderHeader(renderDevice.vkDevice(), "int mipmapped;\n")
                .replace("layout(push_constant)", "layout(std140, set=0, binding=3)");
        String fragment = header + VulkanFogState.FRAGMENT_FOG + VulkanTerrainPipeline.FRAME_UNIFORMS
                + VulkanTerrainPipeline.ATLAS_MIP_LOD + """
                layout(set=0,binding=0) uniform sampler2D particleTexture;
                layout(set=0,binding=2) uniform sampler2D lightmap;
                layout(location=0) in vec2 uv;
                layout(location=1) flat in vec4 tint;
                layout(location=2) in float eyeZ;
                layout(location=3) in vec2 lightCoord;
                layout(location=0) out vec4 color;
                void main() {
                    float lod = draw.mipmapped != 0 ? atlasMipLod(particleTexture, uv) : 0.0;
                    color = textureLod(particleTexture, uv, lod) * tint;
                    if (color.a <= draw.fogColorAndAlphaRef.a) discard;
                    color.rgb = applyFog(color.rgb * texture(lightmap, lightCoord).rgb, eyeZ);
                }
                """;
        try (var vertex = VulkanGraphics.spirvModule(header + VulkanParticleVertices.SHADER,
                     ShaderType.VERTEX, shaderc_glsl_vertex_shader, "particle.vert");
             var pixel = VulkanGraphics.spirvModule(fragment,
                     ShaderType.FRAGMENT, shaderc_glsl_fragment_shader, "particle.frag")) {
            var shaders = List.of(new CreateInfo.Shader("Particle vertex", "main", vertex),
                    new CreateInfo.Shader("Particle fragment", "main", pixel));
            depthWritePipeline = compilePipeline("Depth-writing particles", shaders, true, colorFormat, depthFormat);
            translucentPipeline = compilePipeline("Translucent particles", shaders, false, colorFormat, depthFormat);
        }
    }

    private BackendRenderPipeline compilePipeline(String name, List<CreateInfo.Shader> shaders, boolean depthWrite,
                                                  int colorFormat, int depthFormat) {
        var blend = new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA,
                BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA);
        var state = new CreateInfo(name, shaders,
                List.of(new CreateInfo.VertexBuffer(0, VulkanParticleVertices.STRIDE, 0)),
                List.of(new CreateInfo.AttribBinding(0, 0, 0, GpuFormat.RGB32_FLOAT),
                        new CreateInfo.AttribBinding(0, 1, 12, GpuFormat.RG32_FLOAT),
                        new CreateInfo.AttribBinding(0, 2, 20, GpuFormat.RGBA8_UNORM),
                        new CreateInfo.AttribBinding(0, 3, 24, GpuFormat.RG16_SINT)),
                List.of(new BindGroupLayout.UniformDescription("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER),
                        new BindGroupLayout.UniformDescription("TerrainUniform", UniformType.UNIFORM_BUFFER),
                        new BindGroupLayout.UniformDescription("Sampler2", UniformType.COMBINED_IMAGE_SAMPLER),
                        new BindGroupLayout.UniformDescription("ParticleDraw", UniformType.UNIFORM_BUFFER)),
                0, new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, depthWrite),
                PolygonMode.FILL, true, List.of(new ColorTargetState(blend)), PrimitiveTopology.QUADS);
        return RenderPearlPlatform.compilePipeline(renderDevice, state, colorFormat, depthFormat);
    }

    void prepare(State particles) {
        var sheet = particles.sheet;
        if (sheet == null || sheet == uploadedSheet) return;
        var replacement = VulkanTexture.createSampled(renderDevice, "Particle sheet", sheet.width(), sheet.height(),
                new ByteBuffer[]{sheet.pixels().duplicate()},
                sheet.filter() == VK_FILTER_LINEAR ? FilterMode.LINEAR : FilterMode.NEAREST,
                addressMode(sheet.wrapU()), addressMode(sheet.wrapV()));
        if (sheetTexture != null) sheetTexture.close();
        sheetTexture = replacement;
        uploadedSheet = sheet;
    }

    private static AddressMode addressMode(int wrap) {
        return wrap == VK_SAMPLER_ADDRESS_MODE_REPEAT ? AddressMode.REPEAT : AddressMode.CLAMP_TO_EDGE;
    }

    void draw(MemoryStack stack, RenderPassBackend pass, VulkanTerrainPipeline terrain, GpuBuffer indices,
              VulkanTexture atlas, VulkanTexture lightmap, State particles) {
        var memory = renderDevice.createCommandEncoder().transientMemory();
        int alignment = renderDevice.getDeviceInfo().limits().minUniformOffsetAlignment();
        ByteBuffer fog = particles.fog.constants(stack);
        try (var vertices = memory.allocateGpuMapped(particles.bytes, Float.BYTES, GpuBuffer.USAGE_VERTEX)) {
            var target = vertices.data().asIntBuffer();
            for (Batch batch : particles.batches) target.put(batch.vertices);
            pass.setVertexBuffer(0, vertices.slice());
            pass.setIndexBuffer(indices, IndexType.INT);
            int firstVertex = 0;
            for (Batch batch : particles.batches) {
                VulkanTexture texture = batch.blockAtlas ? atlas : sheetTexture;
                int quads = batch.vertices.length / QUAD_WORDS;
                if (texture != null) {
                    pass.setPipeline(batch.depthWrite ? depthWritePipeline : translucentPipeline);
                    pass.setUniform(0, texture.renderPearlBinding());
                    pass.setUniform(1, terrain.frameUniforms());
                    pass.setUniform(2, lightmap.renderPearlBinding());
                    try (var uniform = memory.allocateGpuMapped(UNIFORM_BYTES, alignment, GpuBuffer.USAGE_UNIFORM)) {
                        uniform.data().put(0, fog, 0, VulkanFogState.BYTES)
                                .putInt(VulkanFogState.BYTES, batch.mipmapped ? 1 : 0);
                        pass.setUniform(3, uniform.slice());
                        for (int first = 0; first < quads; first += VulkanQuadIndices.CAPACITY) {
                            int count = Math.min(quads - first, VulkanQuadIndices.CAPACITY);
                            pass.drawIndexed(count * 6, 1, 0, firstVertex + first * 4, 0);
                        }
                    }
                }
                firstVertex += quads * 4;
            }
        }
    }

    @Override
    public void close() {
        if (depthWritePipeline != null) depthWritePipeline.close();
        if (translucentPipeline != null) translucentPipeline.close();
        if (sheetTexture != null) sheetTexture.close();
    }
}
