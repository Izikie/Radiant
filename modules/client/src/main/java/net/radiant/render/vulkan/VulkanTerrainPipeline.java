package net.radiant.render.vulkan;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.*;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline.CreateInfo;
import com.mojang.renderpearl.backend.api.RenderPassBackend;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.LongBuffer;
import java.util.List;

import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_fragment_shader;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_vertex_shader;
import static org.lwjgl.vulkan.VK10.*;

final class VulkanTerrainPipeline implements AutoCloseable {
    private static final int FRAME_BYTES = 32 + 65 * 16;
    private static final int SECTION_BYTES = 96;
    static final String FRAME_UNIFORMS = """
            layout(std140, set = 0, binding = 1) uniform Frame {
                vec4 fogColor;
                vec4 fog;
                vec4 mipWeights[65];
            } frame;
            """;
    static final String ATLAS_MIP_LOD = """
            float atlasMipLod(sampler2D atlas, vec2 uv) {
                float lod = textureQueryLod(atlas, uv).x;
                float index = fract(lod) * 256.0;
                int lo = int(index);
                int hi = lo + 1;
                float weight = mix(frame.mipWeights[lo / 4][lo % 4], frame.mipWeights[hi / 4][hi % 4], fract(index));
                return floor(lod) + weight;
            }
            """;
    private static final String SECTION_UNIFORMS = """
            uniform ChunkSection {
                mat4 transform;
                vec4 parameters;
                vec4 eyeZ;
            } section;
            """;
    private static final String VERTEX_SHADER = """
            layout(location = 0) in vec3 position;
            layout(location = 1) in vec4 blockColor;
            layout(location = 2) in vec2 atlasUv;
            layout(location = 3) in ivec2 lightUv;
            layout(location = 0) out vec4 tint;
            layout(location = 1) out vec2 uv;
            layout(location = 2) out float eyeSpaceZ;
            layout(location = 3) out vec2 lightCoord;

            void main() {
                vec4 clip = section.transform * vec4(position, 1.0);
                #if OPENGL_CLIP_DEPTH
                gl_Position = clip;
                #else
                gl_Position = vec4(clip.xy, (clip.z + clip.w) * 0.5, clip.w);
                #endif
                // Preserve the sign through clipping when a face crosses the eye plane.
                eyeSpaceZ = dot(section.eyeZ, vec4(position, 1.0));
                tint = blockColor;
                uv = atlasUv;
                // Lightmap coordinates are in sixteenths of a texel, relative to its center.
                lightCoord = (vec2(lightUv) + 8.0) / 256.0;
            }
            """;
    private static final String FRAGMENT_SHADER = ATLAS_MIP_LOD + """
            layout(set = 0, binding = 0) uniform sampler2D atlas;
            layout(location = 0) in vec4 tint;
            layout(location = 1) in vec2 uv;
            layout(location = 2) in float eyeSpaceZ;
            layout(location = 3) in vec2 lightCoord;
            layout(location = 0) out vec4 color;

            layout(set = 0, binding = 2) uniform sampler2D lightmap;
            void main() {
                float layer = section.parameters.x;
                vec4 texel = textureLod(atlas, uv, section.parameters.y == 0.0 ? 0.0 : atlasMipLod(atlas, uv));
                vec4 lit = texel * tint;
                if (layer != 0.0 && lit.a <= 0.1) discard;
                lit.rgb *= texture(lightmap, lightCoord).rgb;
                float distanceToCamera = abs(eyeSpaceZ);
                float visibility = 1.0;
                if (frame.fog.x == 1.0) {
                    visibility = (frame.fog.z - distanceToCamera) / max(frame.fog.z - frame.fog.y, 0.0001);
                } else if (frame.fog.x == 2.0) {
                    visibility = exp(-distanceToCamera * frame.fog.w);
                } else if (frame.fog.x == 3.0) {
                    float density = distanceToCamera * frame.fog.w;
                    visibility = exp(-density * density);
                }
                // Fixed-function OpenGL writes the lit color directly when fog is disabled.
                vec3 rgb = frame.fog.x == 0.0 ? lit.rgb
                        : mix(frame.fogColor.rgb, lit.rgb, clamp(visibility, 0.0, 1.0));
                color = vec4(rgb, layer == 3.0 ? lit.a : 1.0);
            }
            """;
    private static final int DRAW_STAGES = VK_SHADER_STAGE_VERTEX_BIT | VK_SHADER_STAGE_FRAGMENT_BIT;

    private final VulkanDevice renderDevice;
    private final VkDevice device;
    private VulkanGpuBuffer frameBuffer;
    private GpuBufferSlice.MappedView frameUniforms;
    private long descriptorLayout;
    private long descriptorPool;
    private long descriptorSet;
    private long layout;
    private BackendRenderPipeline opaquePipeline;
    private long translucentPipeline;

    VulkanTerrainPipeline(VulkanDevice device) {
        this.renderDevice = device;
        this.device = device.vkDevice();
    }

    void initialize(int colorFormat, int depthFormat) {
        frameBuffer = renderDevice.createBuffer(() -> "Terrain frame uniforms",
                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, FRAME_BYTES);
        frameUniforms = frameBuffer.map(false, true);
        String header = "#version 450\n#define OPENGL_CLIP_DEPTH " +
                (device.getCapabilities().VK_EXT_depth_clip_control ? "1\n" : "0\n");
        opaquePipeline = compileOpaque(header, colorFormat, depthFormat);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            createDescriptors(stack);
            VkPushConstantRange.Buffer constants = VkPushConstantRange.calloc(1, stack);
            constants.get(0).stageFlags(DRAW_STAGES).size(SECTION_BYTES);
            VkPipelineLayoutCreateInfo layoutInfo = VkPipelineLayoutCreateInfo.calloc(stack).sType$Default()
                    .pSetLayouts(stack.longs(descriptorLayout)).pPushConstantRanges(constants);
            LongBuffer handle = stack.mallocLong(1);
            VulkanPresenter.check(vkCreatePipelineLayout(device, layoutInfo, null, handle), "create terrain pipeline layout");
            layout = handle.get(0);

            VkVertexInputBindingDescription.Buffer bindings = VkVertexInputBindingDescription.calloc(1, stack);
            bindings.get(0).stride(VulkanTerrainMeshes.STRIDE).inputRate(VK_VERTEX_INPUT_RATE_VERTEX);
            VkVertexInputAttributeDescription.Buffer attributes = VkVertexInputAttributeDescription.calloc(4, stack);
            attributes.get(0).location(0).format(VK_FORMAT_R32G32B32_SFLOAT);
            attributes.get(1).location(1).format(VK_FORMAT_R8G8B8A8_UNORM).offset(12);
            attributes.get(2).location(2).format(VK_FORMAT_R32G32_SFLOAT).offset(16);
            attributes.get(3).location(3).format(VK_FORMAT_R16G16_SINT).offset(24);
            VkPipelineVertexInputStateCreateInfo vertexInput = VkPipelineVertexInputStateCreateInfo.calloc(stack).sType$Default()
                    .pVertexBindingDescriptions(bindings).pVertexAttributeDescriptions(attributes);
            String uniforms = FRAME_UNIFORMS + "layout(push_constant) " + SECTION_UNIFORMS;
            translucentPipeline = VulkanGraphics.pipeline(stack, device, layout, colorFormat, depthFormat,
                    VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST, VulkanGraphics.Blend.TRANSLUCENT, false, vertexInput,
                    header + uniforms + VERTEX_SHADER, header + uniforms + FRAGMENT_SHADER);
        }
    }

    private BackendRenderPipeline compileOpaque(String header, int colorFormat, int depthFormat) {
        String uniforms = FRAME_UNIFORMS + "layout(std140, set = 0, binding = 3) " + SECTION_UNIFORMS;
        try (var vertex = VulkanGraphics.spirvModule(header + uniforms + VERTEX_SHADER,
                     ShaderType.VERTEX, shaderc_glsl_vertex_shader, "terrain.vert");
             var fragment = VulkanGraphics.spirvModule(header + uniforms + FRAGMENT_SHADER,
                     ShaderType.FRAGMENT, shaderc_glsl_fragment_shader, "terrain.frag")) {
            var state = new CreateInfo("Opaque terrain",
                    List.of(new CreateInfo.Shader("Terrain vertex", "main", vertex),
                            new CreateInfo.Shader("Terrain fragment", "main", fragment)),
                    List.of(new CreateInfo.VertexBuffer(0, VulkanTerrainMeshes.STRIDE, 0)),
                    List.of(new CreateInfo.AttribBinding(0, 0, 0, GpuFormat.RGB32_FLOAT),
                            new CreateInfo.AttribBinding(0, 1, 12, GpuFormat.RGBA8_UNORM),
                            new CreateInfo.AttribBinding(0, 2, 16, GpuFormat.RG32_FLOAT),
                            new CreateInfo.AttribBinding(0, 3, 24, GpuFormat.RG16_SINT)),
                    List.of(new BindGroupLayout.UniformDescription("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER),
                            new BindGroupLayout.UniformDescription("TerrainUniform", UniformType.UNIFORM_BUFFER),
                            new BindGroupLayout.UniformDescription("Sampler2", UniformType.COMBINED_IMAGE_SAMPLER),
                            new BindGroupLayout.UniformDescription("ChunkSection", UniformType.UNIFORM_BUFFER)),
                    0, new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, true),
                    PolygonMode.FILL, true, List.of(ColorTargetState.DEFAULT), PrimitiveTopology.QUADS);
            return RenderPearlPlatform.compilePipeline(renderDevice, state, colorFormat, depthFormat);
        }
    }

    private void createDescriptors(MemoryStack stack) {
        LongBuffer handle = stack.mallocLong(1);
        VkDescriptorSetLayoutBinding.Buffer bindings = VkDescriptorSetLayoutBinding.calloc(3, stack);
        bindings.get(0).descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(1)
                .stageFlags(VK_SHADER_STAGE_FRAGMENT_BIT);
        bindings.get(2).binding(2).descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(1)
                .stageFlags(VK_SHADER_STAGE_FRAGMENT_BIT);
        bindings.get(1).binding(1).descriptorType(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER).descriptorCount(1).stageFlags(DRAW_STAGES);
        VkDescriptorSetLayoutCreateInfo descriptorInfo = VkDescriptorSetLayoutCreateInfo.calloc(stack).sType$Default().pBindings(bindings);
        VulkanPresenter.check(vkCreateDescriptorSetLayout(device, descriptorInfo, null, handle), "create terrain descriptor layout");
        descriptorLayout = handle.get(0);
        VkDescriptorPoolSize.Buffer sizes = VkDescriptorPoolSize.calloc(2, stack);
        sizes.get(0).type(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(2);
        sizes.get(1).type(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER).descriptorCount(1);
        VkDescriptorPoolCreateInfo pool = VkDescriptorPoolCreateInfo.calloc(stack).sType$Default().pPoolSizes(sizes).maxSets(1);
        VulkanPresenter.check(vkCreateDescriptorPool(device, pool, null, handle), "create terrain descriptor pool");
        descriptorPool = handle.get(0);
        VkDescriptorSetAllocateInfo allocate = VkDescriptorSetAllocateInfo.calloc(stack).sType$Default()
                .descriptorPool(descriptorPool).pSetLayouts(stack.longs(descriptorLayout));
        VulkanPresenter.check(vkAllocateDescriptorSets(device, allocate, handle), "allocate terrain descriptor set");
        descriptorSet = handle.get(0);
    }

    void setMipmapFilter(float[] weights) {
        ByteBuffer uniforms = frameUniforms.data();
        for (int i = 0; i < weights.length; i++) {
            uniforms.putFloat(32 + i * Float.BYTES, weights[i]);
        }
    }

    void bindTextures(VulkanTexture texture, VulkanTexture lightmap) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkDescriptorImageInfo.Buffer image = VkDescriptorImageInfo.calloc(1, stack);
            image.get(0).imageView(texture.view()).sampler(texture.sampler()).imageLayout(texture.sampledLayout());
            VkDescriptorBufferInfo.Buffer uniforms = VkDescriptorBufferInfo.calloc(1, stack);
            uniforms.get(0).buffer(frameBuffer.vkBuffer()).range(FRAME_BYTES);
            VkWriteDescriptorSet.Buffer writes = VkWriteDescriptorSet.calloc(3, stack);
            writes.get(0).sType$Default().dstSet(descriptorSet).descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER)
                    .descriptorCount(1).pImageInfo(image);
            writes.get(1).sType$Default().dstSet(descriptorSet).dstBinding(1)
                    .descriptorType(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER).descriptorCount(1).pBufferInfo(uniforms);
            VkDescriptorImageInfo.Buffer lighting = VkDescriptorImageInfo.calloc(1, stack);
            lighting.get(0).imageView(lightmap.view()).sampler(lightmap.sampler()).imageLayout(lightmap.sampledLayout());
            writes.get(2).sType$Default().dstSet(descriptorSet).dstBinding(2).descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER)
                    .descriptorCount(1).pImageInfo(lighting);
            vkUpdateDescriptorSets(device, writes, null);
        }
    }

    void updateFrame(VulkanTerrainScene.Fog fog) {
        ByteBuffer data = frameUniforms.data();
        data.position(0);
        data.putFloat(fog.red()).putFloat(fog.green()).putFloat(fog.blue()).putFloat(1);
        data.putFloat(fog.mode()).putFloat(fog.start()).putFloat(fog.end()).putFloat(fog.density());
    }

    long descriptorLayout() {
        return descriptorLayout;
    }

    void bindFrame(MemoryStack stack, VkCommandBuffer commands, long pipelineLayout) {
        vkCmdBindDescriptorSets(commands, VK_PIPELINE_BIND_POINT_GRAPHICS, pipelineLayout, 0, stack.longs(descriptorSet), null);
    }

    int drawOpaque(RenderPassBackend pass, GpuBuffer indices, List<VulkanTerrainScene.Draw> draws,
                   VulkanTexture atlas, VulkanTexture lightmap) {
        pass.setPipeline(opaquePipeline);
        pass.setUniform(0, atlas.renderPearlBinding());
        pass.setUniform(1, frameUniforms.slice());
        pass.setUniform(2, lightmap.renderPearlBinding());
        pass.setIndexBuffer(indices, IndexType.INT);

        int alignment = renderDevice.getDeviceInfo().limits().minUniformOffsetAlignment();
        int stride = Math.ceilDiv(SECTION_BYTES, alignment) * alignment;
        int bytes = Math.addExact(Math.multiplyExact(draws.size() - 1, stride), SECTION_BYTES);
        int calls = 0;
        try (var sections = renderDevice.createCommandEncoder().transientMemory()
                .allocateGpuMapped(bytes, alignment, GpuBuffer.USAGE_UNIFORM)) {
            ByteBuffer uniforms = sections.data();
            GpuBufferSlice sectionUniforms = sections.slice();
            int quadBytes = 4 * VulkanTerrainMeshes.STRIDE;
            for (int i = 0; i < draws.size(); i++) {
                VulkanTerrainScene.Draw draw = draws.get(i);
                int offset = i * stride;
                draw.transform().get(offset, uniforms);
                uniforms.putFloat(offset + 64, draw.layer()).putFloat(offset + 68, draw.mipmapped() ? 1 : 0);
                draw.eyeZ().get(offset + 80, uniforms);
                pass.setUniform(3, sectionUniforms.slice(offset, SECTION_BYTES));
                VulkanTerrainMeshes.Slice mesh = draw.mesh();
                GpuBufferSlice vertices = mesh.vertices();
                for (int base = 0; base < mesh.quads(); base += VulkanQuadIndices.CAPACITY) {
                    int quads = Math.min(VulkanQuadIndices.CAPACITY, mesh.quads() - base);
                    pass.setVertexBuffer(0, vertices.slice((long) base * quadBytes, (long) quads * quadBytes));
                    pass.drawIndexed(quads * 6, 1, 0, 0, 0);
                    calls++;
                }
            }
        }
        return calls;
    }

    int drawTranslucent(MemoryStack stack, VkCommandBuffer commands, long indices, List<VulkanTerrainScene.Draw> draws) {
        bindFrame(stack, commands, layout);
        vkCmdBindIndexBuffer(commands, indices, 0, VK_INDEX_TYPE_UINT32);
        vkCmdBindPipeline(commands, VK_PIPELINE_BIND_POINT_GRAPHICS, translucentPipeline);
        FloatBuffer constants = stack.callocFloat(SECTION_BYTES / Float.BYTES);
        LongBuffer buffer = stack.mallocLong(1);
        LongBuffer offset = stack.mallocLong(1);
        int calls = 0;
        for (VulkanTerrainScene.Draw draw : draws) {
            VulkanTerrainMeshes.Slice mesh = draw.mesh();
            draw.transform().get(0, constants);
            constants.put(16, draw.layer()).put(17, draw.mipmapped() ? 1 : 0);
            draw.eyeZ().get(20, constants);
            vkCmdPushConstants(commands, layout, DRAW_STAGES, 0, constants);
            buffer.put(0, mesh.buffer());
            for (int base = 0; base < mesh.quads(); base += VulkanQuadIndices.CAPACITY) {
                offset.put(0, mesh.offset() + (long) base * 4 * VulkanTerrainMeshes.STRIDE);
                vkCmdBindVertexBuffers(commands, 0, buffer, offset);
                vkCmdDrawIndexed(commands, Math.min(VulkanQuadIndices.CAPACITY, mesh.quads() - base) * 6, 1, 0, 0, 0);
                calls++;
            }
        }
        return calls;
    }

    @Override
    public void close() {
        if (translucentPipeline != 0) vkDestroyPipeline(device, translucentPipeline, null);
        if (opaquePipeline != null) opaquePipeline.close();
        if (layout != 0) vkDestroyPipelineLayout(device, layout, null);
        if (descriptorPool != 0) vkDestroyDescriptorPool(device, descriptorPool, null);
        if (descriptorLayout != 0) vkDestroyDescriptorSetLayout(device, descriptorLayout, null);
        if (frameUniforms != null) frameUniforms.close();
        if (frameBuffer != null) frameBuffer.close();
    }
}
