package net.radiant.render.vulkan;

import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.resource.ResourceHandle;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.RenderPass.RenderArea;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.pipeline.*;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline.CreateInfo;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTexture;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTextureView;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPass;
import com.mojang.renderpearl.util.TextureViewAndSampler;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.lwjgl.system.MemoryStack;

import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_fragment_shader;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_vertex_shader;
import static org.lwjgl.vulkan.VK10.VK_FORMAT_R8G8B8A8_UNORM;
import static org.lwjgl.vulkan.VK10.VK_FORMAT_UNDEFINED;

final class VulkanEntityOutlines implements AutoCloseable {
    static final int FORMAT = VK_FORMAT_R8G8B8A8_UNORM;
    private static final Vector4fc TRANSPARENT = new Vector4f(0);
    private static final String SCREEN = """
            void main() {
                vec2 uv = vec2((gl_VertexIndex << 1) & 2, gl_VertexIndex & 2);
                texCoord = uv;
                gl_Position = vec4(uv * 2.0 - 1.0, 0.0, 1.0);
            }
            """;
    private static final String SAMPLE = """
            layout(set=0, binding=0) uniform sampler2D inputTexture;
            layout(location=0) in vec2 texCoord;
            layout(location=0) out vec4 color;

            vec4 pixel(ivec2 offset) {
                ivec2 size = textureSize(inputTexture, 0);
                ivec2 texel = clamp(ivec2(texCoord * vec2(size)) + offset, ivec2(0), size - 1);
                return texelFetch(inputTexture, texel, 0);
            }
            """;
    private static final String SOBEL = """
            void main() {
                vec4 center = pixel(ivec2(0));
                vec4 left = pixel(ivec2(-1, 0));
                vec4 right = pixel(ivec2(1, 0));
                vec4 up = pixel(ivec2(0, 1));
                vec4 down = pixel(ivec2(0, -1));
                float alpha = abs(center.a - left.a) + abs(center.a - right.a)
                            + abs(center.a - up.a) + abs(center.a - down.a);
                vec3 sum = center.rgb * center.a + left.rgb * left.a + right.rgb * right.a
                         + up.rgb * up.a + down.rgb * down.a;
                color = vec4(sum * 0.2, clamp(alpha, 0.0, 1.0));
            }
            """;
    private static final String BLUR = """
            void main() {
                vec4 sum = vec4(0);
                for (int i = -2; i <= 2; i++) {
                    sum += pixel(axis * i);
                }
                color = vec4(sum.rgb / 5.0, sum.a);
            }
            """;
    private static final String BLIT = """
            void main() {
                color = pixel(ivec2(0));
            }
            """;

    private final VulkanDevice device;
    private final GpuSampler sampler;
    private final BackendRenderPipeline sobel, blendedSobel, horizontal, vertical, blit, composite;
    private VulkanRenderTarget outline, swap;

    VulkanEntityOutlines(VulkanDevice device, int mainFormat) {
        this.device = device;
        var alphaBlend = new ColorTargetState(new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA));
        var compositeColor = new ColorTargetState(Optional.of(BlendFunction.ENTITY_OUTLINE_BLIT),
                GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_COLOR);
        try (var vertex = VulkanGraphics.spirvModule("#version 450\nlayout(location=0) out vec2 texCoord;\n" + SCREEN,
                ShaderType.VERTEX, shaderc_glsl_vertex_shader, "outline_screen.vert")) {
            var stage = new CreateInfo.Shader("Outline screen vertex", "main", vertex);
            sobel = compile("Outline Sobel", stage, SOBEL, ColorTargetState.DEFAULT, FORMAT);
            blendedSobel = compile("Blended outline Sobel", stage, SOBEL, alphaBlend, FORMAT);
            horizontal = compile("Outline horizontal blur", stage, "const ivec2 axis = ivec2(1, 0);\n" + BLUR,
                    ColorTargetState.DEFAULT, FORMAT);
            vertical = compile("Outline vertical blur", stage, "const ivec2 axis = ivec2(0, 1);\n" + BLUR,
                    ColorTargetState.DEFAULT, FORMAT);
            blit = compile("Outline blit", stage, BLIT, alphaBlend, FORMAT);
            composite = compile("Outline composite", stage, BLIT, compositeColor, mainFormat);
        }
        sampler = device.createSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
                FilterMode.NEAREST, FilterMode.NEAREST, 1, OptionalDouble.empty());
    }

    private BackendRenderPipeline compile(String name, CreateInfo.Shader vertex, String source, ColorTargetState color, int format) {
        try (var fragment = VulkanGraphics.spirvModule("#version 450\n" + SAMPLE + source, ShaderType.FRAGMENT,
                shaderc_glsl_fragment_shader, "outline_post.frag")) {
            var state = new CreateInfo(name, List.of(vertex, new CreateInfo.Shader(name, "main", fragment)),
                    List.of(), List.of(),
                    List.of(new BindGroupLayout.UniformDescription("Input", UniformType.COMBINED_IMAGE_SAMPLER)),
                    0, null, PolygonMode.FILL, false, List.of(color), PrimitiveTopology.TRIANGLES);
            return RenderPearlPlatform.compilePipeline(device, state, format, VK_FORMAT_UNDEFINED);
        }
    }

    ResourceHandle<VulkanRenderTarget> addPostChain(FrameGraphBuilder graph, MemoryStack stack, RenderArea view,
                                                    ResourceHandle<RenderPassDescriptor> world, boolean blendEdges,
                                                    BiConsumer<VulkanRenderPass, RenderArea> drawModels) {
        int width = view.width();
        int height = view.height();
        if (outline == null || outline.view().getWidth(0) != width || outline.view().getHeight(0) != height) {
            closeTargets();
            outline = createTarget("Entity outline", width, height);
            swap = createTarget("Entity outline swap", width, height);
        }
        var area = new RenderArea(0, 0, width, height);
        var outlineTarget = graph.importExternal("entity outline", outline);
        var swapTarget = graph.importExternal("entity outline swap", swap);
        var models = graph.addPass("outline");
        models.reads(world);
        var mask = models.readsAndWrites(outlineTarget);
        models.executes(() -> draw(stack, "Outline", mask.get(), area, true, pass -> drawModels.accept(pass, area)));

        var edges = filter(graph, stack, "Outline Sobel", mask, swapTarget, area, blendEdges ? blendedSobel : sobel);
        var wide = filter(graph, stack, "Outline horizontal blur", edges, mask, area, horizontal);
        var blurred = filter(graph, stack, "Outline vertical blur", wide, edges, area, vertical);
        return filter(graph, stack, "Outline blit", blurred, wide, area, blit);
    }

    ResourceHandle<RenderPassDescriptor> addComposite(FrameGraphBuilder graph, MemoryStack stack, RenderArea view,
                      ResourceHandle<RenderPassDescriptor> main, VulkanRenderTarget color,
                      ResourceHandle<VulkanRenderTarget> filtered) {
        var blend = graph.addPass("outline composite");
        blend.reads(filtered);
        var output = blend.readsAndWrites(main);
        blend.executes(() -> draw(stack, "Outline composite", color, view, false,
                pass -> sample(pass, composite, filtered.get())));
        return output;
    }

    private ResourceHandle<VulkanRenderTarget> filter(FrameGraphBuilder graph, MemoryStack stack, String name,
                                                     ResourceHandle<VulkanRenderTarget> input, ResourceHandle<VulkanRenderTarget> output,
                                                     RenderArea area, BackendRenderPipeline pipeline) {
        var node = graph.addPass(name);
        node.reads(input);
        var result = node.readsAndWrites(output);
        node.executes(() -> draw(stack, name, result.get(), area, true, pass -> sample(pass, pipeline, input.get())));
        return result;
    }

    private void draw(MemoryStack stack, String name, VulkanRenderTarget target, RenderArea area, boolean clear,
                      Consumer<VulkanRenderPass> draw) {
        var descriptor = RenderPassDescriptor.builder(() -> name)
                .withColorAttachment(target.view(), clear ? Optional.of(TRANSPARENT) : Optional.empty())
                .withRenderArea(area).build();
        var encoder = device.createCommandEncoder();
        var pass = (VulkanRenderPass) encoder.createRenderPass(descriptor);
        try {
            VulkanGraphics.viewport(stack, pass.commandBuffer(), area.x(), area.y(), area.width(), area.height());
            draw.accept(pass);
        } finally {
            encoder.submitRenderPass();
        }
    }

    private void sample(VulkanRenderPass pass, BackendRenderPipeline pipeline, VulkanRenderTarget source) {
        pass.setPipeline(pipeline);
        pass.setUniform(0, new TextureViewAndSampler(source.view(), sampler));
        pass.draw(3, 1, 0, 0);
    }

    private VulkanRenderTarget createTarget(String name, int width, int height) {
        var texture = (VulkanGpuTexture) device.createTexture(name,
                GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING,
                GpuFormat.RGBA8_UNORM, width, height, 1, 1);
        try {
            return new VulkanRenderTarget(texture, (VulkanGpuTextureView) device.createTextureView(texture, 0, 1));
        } catch (RuntimeException | Error e) {
            texture.close();
            throw e;
        }
    }

    private void closeTargets() {
        if (swap != null) swap.close();
        if (outline != null) outline.close();
    }

    @Override
    public void close() {
        closeTargets();
        sampler.close();
        sobel.close();
        blendedSobel.close();
        horizontal.close();
        vertical.close();
        blit.close();
        composite.close();
    }
}
