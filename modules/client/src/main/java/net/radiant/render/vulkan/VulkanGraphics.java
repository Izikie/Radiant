package net.radiant.render.vulkan;

import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.frontend.shaders.SPIRVModule;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;

import java.nio.ByteBuffer;
import java.nio.LongBuffer;
import java.util.function.Function;

import static org.lwjgl.opengl.GL11.GL_VENDOR;
import static org.lwjgl.opengl.GL11.glGetString;
import static org.lwjgl.system.MemoryUtil.memAlloc;
import static org.lwjgl.util.shaderc.Shaderc.*;
import static org.lwjgl.vulkan.VK10.*;

final class VulkanGraphics {
    static final int RGBA = VK_COLOR_COMPONENT_R_BIT | VK_COLOR_COMPONENT_G_BIT | VK_COLOR_COMPONENT_B_BIT | VK_COLOR_COMPONENT_A_BIT;

    enum Blend { OPAQUE, TRANSLUCENT, PREMULTIPLIED, ADDITIVE, SRC_ALPHA_ONE, ONE_ONE, BLOCK_DAMAGE, PARTICLE, ITEM_GLINT, SRC_ALPHA_DST_ALPHA }

    private VulkanGraphics() {
    }

    static SPIRVModule spirvModule(String source, ShaderType type, int kind, String name) {
        return withSpirv(source, kind, name, bytes -> new SPIRVModule(memAlloc(bytes.remaining()).put(bytes).flip(), type));
    }

    // AMD OpenGL offsets the reference D24 attachment by four fixed depth steps per unit.
    // On a D32 Vulkan target apply that constant in window depth, independent of the exponent.
    static boolean emulateD24Bias(int depthFormat) {
        return depthFormat == VK_FORMAT_D32_SFLOAT && "ATI Technologies Inc.".equals(glGetString(GL_VENDOR));
    }

    static long pipeline(MemoryStack stack, VkDevice device, long layout, int colorFormat, int depthFormat, int topology, Blend blendMode, boolean depthWrite,
                         VkPipelineVertexInputStateCreateInfo vertexInput, String vertexSource, String fragmentSource) {
        return pipeline(stack, device, layout, colorFormat, depthFormat, topology, blendMode, depthWrite, VK_CULL_MODE_BACK_BIT, RGBA,
                vertexInput, vertexSource, fragmentSource);
    }

    static long pipeline(MemoryStack stack, VkDevice device, long layout, int colorFormat, int depthFormat, int topology, Blend blendMode, boolean depthWrite, int cullMode, int colorMask,
                         VkPipelineVertexInputStateCreateInfo vertexInput, String vertexSource, String fragmentSource) {
        return pipeline(stack, device, layout, colorFormat, depthFormat, topology, blendMode, depthWrite, cullMode,
                colorMask, 0, 0, vertexInput, vertexSource, fragmentSource);
    }

    static long pipeline(MemoryStack stack, VkDevice device, long layout, int colorFormat, int depthFormat, int topology,
                         Blend blendMode, boolean depthWrite, int cullMode, int colorMask, float depthBiasSlope,
                         float depthBiasConstant, VkPipelineVertexInputStateCreateInfo vertexInput, String vertexSource, String fragmentSource) {
        var rasterization = VkPipelineRasterizationStateCreateInfo.calloc(stack).sType$Default()
                .cullMode(cullMode).frontFace(VK_FRONT_FACE_CLOCKWISE).lineWidth(1)
                .depthBiasEnable(depthBiasSlope != 0 || depthBiasConstant != 0)
                .depthBiasSlopeFactor(depthBiasSlope).depthBiasConstantFactor(depthBiasConstant);
        return pipeline(stack, device, layout, colorFormat, depthFormat, topology, blendMode, depthWrite, colorMask,
                rasterization, vertexInput, vertexSource, fragmentSource);
    }

    static long pipeline(MemoryStack stack, VkDevice device, long layout, int colorFormat, int depthFormat, int topology,
                         Blend blendMode, boolean depthWrite, int colorMask, VkPipelineRasterizationStateCreateInfo rasterization,
                         VkPipelineVertexInputStateCreateInfo vertexInput, String vertexSource, String fragmentSource) {
        int depthCompare = blendMode == Blend.ITEM_GLINT ? VK_COMPARE_OP_EQUAL : VK_COMPARE_OP_LESS_OR_EQUAL;
        return pipeline(stack, device, layout, colorFormat, depthFormat, topology, blendMode, depthWrite, colorMask,
                rasterization, depthCompare, vertexInput, vertexSource, fragmentSource);
    }

    static long pipeline(MemoryStack stack, VkDevice device, long layout, int colorFormat, int depthFormat, int topology,
                         Blend blendMode, boolean depthWrite, int colorMask, VkPipelineRasterizationStateCreateInfo rasterization,
                         int depthCompare, VkPipelineVertexInputStateCreateInfo vertexInput, String vertexSource, String fragmentSource) {
        long vertex = shader(stack, device, vertexSource, shaderc_glsl_vertex_shader, "scene.vert");
        long fragment = 0;
        try {
            fragment = shader(stack, device, fragmentSource, shaderc_glsl_fragment_shader, "scene.frag");
            VkPipelineShaderStageCreateInfo.Buffer stages = VkPipelineShaderStageCreateInfo.calloc(2, stack);
            stages.get(0).sType$Default().stage(VK_SHADER_STAGE_VERTEX_BIT).module(vertex).pName(stack.UTF8("main"));
            stages.get(1).sType$Default().stage(VK_SHADER_STAGE_FRAGMENT_BIT).module(fragment).pName(stack.UTF8("main"));
            VkPipelineRenderingCreateInfo rendering = VkPipelineRenderingCreateInfo.calloc(stack).sType$Default()
                    .pColorAttachmentFormats(stack.ints(colorFormat)).depthAttachmentFormat(depthFormat);
            VkPipelineColorBlendAttachmentState.Buffer blend = VkPipelineColorBlendAttachmentState.calloc(1, stack);
            blend.get(0).colorWriteMask(colorMask);
            if (blendMode != Blend.OPAQUE) {
                blend.get(0).blendEnable(true)
                        .srcColorBlendFactor(switch (blendMode) {
                            case BLOCK_DAMAGE -> VK_BLEND_FACTOR_DST_COLOR;
                            case ITEM_GLINT -> VK_BLEND_FACTOR_SRC_COLOR;
                            case ONE_ONE, PREMULTIPLIED -> VK_BLEND_FACTOR_ONE;
                            default -> VK_BLEND_FACTOR_SRC_ALPHA;
                        })
                        .dstColorBlendFactor(switch (blendMode) {
                            case BLOCK_DAMAGE -> VK_BLEND_FACTOR_SRC_COLOR;
                            case SRC_ALPHA_DST_ALPHA -> VK_BLEND_FACTOR_DST_ALPHA;
                            case ADDITIVE, SRC_ALPHA_ONE, ONE_ONE, ITEM_GLINT -> VK_BLEND_FACTOR_ONE;
                            default -> VK_BLEND_FACTOR_ONE_MINUS_SRC_ALPHA;
                        })
                        .colorBlendOp(VK_BLEND_OP_ADD)
                        .srcAlphaBlendFactor(switch (blendMode) {
                            case PARTICLE, SRC_ALPHA_ONE, ITEM_GLINT, SRC_ALPHA_DST_ALPHA -> VK_BLEND_FACTOR_SRC_ALPHA;
                            case PREMULTIPLIED -> VK_BLEND_FACTOR_ZERO;
                            default -> VK_BLEND_FACTOR_ONE;
                        })
                        .dstAlphaBlendFactor(switch (blendMode) {
                            case PARTICLE -> VK_BLEND_FACTOR_ONE_MINUS_SRC_ALPHA;
                            case SRC_ALPHA_DST_ALPHA -> VK_BLEND_FACTOR_DST_ALPHA;
                            case SRC_ALPHA_ONE, ONE_ONE, ITEM_GLINT, PREMULTIPLIED -> VK_BLEND_FACTOR_ONE;
                            default -> VK_BLEND_FACTOR_ZERO;
                        })
                        .alphaBlendOp(VK_BLEND_OP_ADD);

            }
            VkPipelineViewportStateCreateInfo viewport = VkPipelineViewportStateCreateInfo.calloc(stack).sType$Default()
                    .viewportCount(1).scissorCount(1);
            if (device.getCapabilities().VK_EXT_depth_clip_control) {
                viewport.pNext(VkPipelineViewportDepthClipControlCreateInfoEXT.calloc(stack).sType$Default()
                        .negativeOneToOne(true).address());
            }
            VkGraphicsPipelineCreateInfo.Buffer configurations = VkGraphicsPipelineCreateInfo.calloc(1, stack);
            VkGraphicsPipelineCreateInfo config = configurations.get(0).sType$Default().pNext(rendering.address())
                    .pStages(stages).layout(layout).pVertexInputState(vertexInput)
                    .pInputAssemblyState(VkPipelineInputAssemblyStateCreateInfo.calloc(stack).sType$Default().topology(topology))
                    .pViewportState(viewport)
                    .pRasterizationState(rasterization)
                    .pMultisampleState(VkPipelineMultisampleStateCreateInfo.calloc(stack).sType$Default().rasterizationSamples(VK_SAMPLE_COUNT_1_BIT))
                    .pColorBlendState(VkPipelineColorBlendStateCreateInfo.calloc(stack).sType$Default().pAttachments(blend))
                    .pDynamicState(VkPipelineDynamicStateCreateInfo.calloc(stack).sType$Default()
                            .pDynamicStates(stack.ints(VK_DYNAMIC_STATE_VIEWPORT, VK_DYNAMIC_STATE_SCISSOR)));
            if (depthFormat != VK_FORMAT_UNDEFINED) {
                config.pDepthStencilState(VkPipelineDepthStencilStateCreateInfo.calloc(stack).sType$Default()
                        .depthTestEnable(true).depthWriteEnable(depthWrite).depthCompareOp(depthCompare));
            }
            LongBuffer handle = stack.mallocLong(1);
            VulkanPresenter.check(vkCreateGraphicsPipelines(device, 0, configurations, null, handle), "create graphics pipeline");
            return handle.get(0);
        } finally {
            if (fragment != 0) {
                vkDestroyShaderModule(device, fragment, null);
            }
            vkDestroyShaderModule(device, vertex, null);
        }
    }

    private static long shader(MemoryStack stack, VkDevice device, String source, int kind, String name) {
        return withSpirv(source, kind, name, spirv -> {
            VkShaderModuleCreateInfo info = VkShaderModuleCreateInfo.calloc(stack).sType$Default().pCode(spirv);
            LongBuffer handle = stack.mallocLong(1);
            VulkanPresenter.check(vkCreateShaderModule(device, info, null, handle), "create module for " + name);
            return handle.get(0);
        });
    }

    static <T> T withSpirv(String source, int kind, String name, Function<ByteBuffer, T> use) {
        long compiler = shaderc_compiler_initialize();
        if (compiler == 0) {
            throw new IllegalStateException("Could not initialize shaderc");
        }
        try {
            long result = shaderc_compile_into_spv(compiler, source, kind, name, "main", 0);
            if (result == 0) {
                throw new IllegalStateException("Could not compile " + name);
            }
            try {
                if (shaderc_result_get_compilation_status(result) != shaderc_compilation_status_success) {
                    throw new IllegalStateException(shaderc_result_get_error_message(result));
                }
                return use.apply(shaderc_result_get_bytes(result));
            } finally {
                shaderc_result_release(result);
            }
        } finally {
            shaderc_compiler_release(compiler);
        }
    }

    static void viewport(MemoryStack stack, VkCommandBuffer commands, int width, int height) {
        viewport(stack, commands, 0, 0, width, height);
    }

    static void viewport(MemoryStack stack, VkCommandBuffer commands, int x, int y, int width, int height) {
        VkViewport.Buffer viewport = VkViewport.calloc(1, stack);
        viewport.get(0).x(x).y(y).width(width).height(height).maxDepth(1.0f);
        VkRect2D.Buffer scissor = VkRect2D.calloc(1, stack);
        scissor.get(0).extent().set(width, height);
        scissor.get(0).offset().set(x, y);
        vkCmdSetViewport(commands, 0, viewport);
        vkCmdSetScissor(commands, 0, scissor);
    }
}
