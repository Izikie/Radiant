package net.radiant.render.vulkan;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline.CreateInfo;

import java.util.List;

/** The 1.8.9 PARTICLE_POSITION_TEX_COLOR_LMAP stream used by particles and precipitation. */
final class VulkanParticleVertices {
    static final int STRIDE = 28;
    static final List<CreateInfo.VertexBuffer> BUFFERS = List.of(new CreateInfo.VertexBuffer(0, STRIDE, 0));
    static final List<CreateInfo.AttribBinding> ATTRIBUTES = List.of(
            new CreateInfo.AttribBinding(0, 0, 0, GpuFormat.RGB32_FLOAT),
            new CreateInfo.AttribBinding(0, 1, 12, GpuFormat.RG32_FLOAT),
            new CreateInfo.AttribBinding(0, 2, 20, GpuFormat.RGBA8_UNORM),
            new CreateInfo.AttribBinding(0, 3, 24, GpuFormat.RG16_SINT));
    static final String SHADER = """
            layout(location=0) in vec3 position;
            layout(location=1) in vec2 texCoord;
            layout(location=2) in vec4 vertexColor;
            layout(location=3) in ivec2 lightUv;
            layout(location=0) out vec2 uv;
            layout(location=1) flat out vec4 tint;
            layout(location=2) out float eyeZ;
            layout(location=3) out vec2 lightCoord;
            void main() {
                uv = texCoord;
                tint = vertexColor;
                lightCoord = (vec2(lightUv) + 8.0) / 256.0;
                vec4 p = vec4(position, 1);
                eyeZ = dot(draw.eyeZ, p);
                vec4 clip = draw.transform * p;
                #if !OPENGL_CLIP_DEPTH
                clip.z = (clip.z + clip.w) * 0.5;
                #endif
                gl_Position = clip;
            }
            """;

    private VulkanParticleVertices() {}
}
