package net.radiant.render.vulkan;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass.RenderArea;
import com.mojang.renderpearl.api.pipeline.*;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline.CreateInfo;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPass;
import com.mojang.renderpearl.util.TextureViewAndSampler;
import net.minecraft.client.gui.ScaledResolution;
import org.joml.Matrix3x2fc;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;

import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_fragment_shader;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_vertex_shader;

/** Prepares extracted GUI quads for the main target. */
final class VulkanGuiRenderer implements AutoCloseable {
    private static final int HUD_QUADS = 6;
    private static final int HOTBAR_SLOTS = 9;
    // A signed int has at most 11 glyphs, each with a shadow. A bar adds up to three fills.
    private static final int DECORATION_QUADS = HOTBAR_SLOTS * (2 * 11 + 3);
    private static final int STRIDE = 9 * Float.BYTES;
    private static final int QUAD_BYTES = 4 * STRIDE;
    // RenderPearl's draw path requires a descriptor even for a solid fill.
    static final VulkanTextureBindings.Image WHITE = VulkanTextureBindings.Image.nearestArgb(1, 1, new int[]{-1});
    private static final String VERTEX = """
            #version 450
            layout(location=0) in vec2 clipPosition;
            layout(location=1) in vec2 uv;
            layout(location=2) in vec4 tint;
            layout(location=3) in float alphaCutoff;
            layout(location=0) out vec2 texCoord;
            layout(location=1) out vec4 vertexColor;
            layout(location=2) flat out float cutoff;

            void main() {
                gl_Position = vec4(clipPosition, 0.0, 1.0);
                texCoord = uv;
                vertexColor = tint;
                cutoff = alphaCutoff;
            }
            """;
    private static final String FRAGMENT = """
            #version 450
            layout(set=0, binding=0) uniform sampler2D Sampler0;
            layout(location=0) in vec2 texCoord;
            layout(location=1) in vec4 vertexColor;
            layout(location=2) flat in float cutoff;
            layout(location=0) out vec4 color;

            void main() {
                color = textureLod(Sampler0, texCoord, 0.0) * vertexColor;
                if (color.a <= cutoff) discard;
            }
            """;
    private static final String FOREGROUND_FRAGMENT = """
            #version 450
            layout(set=0, binding=0) uniform sampler2D Sampler0;
            layout(set=0, binding=1) uniform sampler2D ModelDepth;
            layout(location=0) in vec2 texCoord;
            layout(location=0) out vec4 color;

            void main() {
                if (textureLod(ModelDepth, texCoord, 0.0).r >= 0.5) discard;
                color = textureLod(Sampler0, texCoord, 0.0);
            }
            """;

    // A blit with no standalone image samples the animated block atlas.
    record Blit(Pipeline pipeline, VulkanTextureBindings.Image image, float left, float top, float right, float bottom,
                float minU, float minV, float maxU, float maxV, float red, float green, float blue, float alpha, float cutoff,
                float bottomLeft, float bottomRight, boolean glyph,
                float bottomRed, float bottomGreen, float bottomBlue, float bottomAlpha, Matrix3x2fc pose) {
        Blit(Pipeline pipeline, VulkanTextureBindings.Image image, float left, float top, float right, float bottom,
             float minU, float minV, float maxU, float maxV, float red, float green, float blue, float alpha, float cutoff,
             float bottomLeft, float bottomRight, boolean glyph,
             float bottomRed, float bottomGreen, float bottomBlue, float bottomAlpha) {
            this(pipeline, image, left, top, right, bottom, minU, minV, maxU, maxV, red, green, blue, alpha, cutoff,
                    bottomLeft, bottomRight, glyph, bottomRed, bottomGreen, bottomBlue, bottomAlpha, null);
        }

        Blit withPose(Matrix3x2fc pose) {
            if (pose == null) return this;
            return new Blit(pipeline, image, left, top, right, bottom, minU, minV, maxU, maxV, red, green, blue, alpha,
                    cutoff, bottomLeft, bottomRight, glyph, bottomRed, bottomGreen, bottomBlue, bottomAlpha, pose);
        }

        Blit(Pipeline pipeline, VulkanTextureBindings.Image image, float left, float top, float right, float bottom,
             float minU, float minV, float maxU, float maxV, float red, float green, float blue, float alpha, float cutoff,
             float bottomLeft, float bottomRight, boolean glyph, float bottomAlpha) {
            this(pipeline, image, left, top, right, bottom, minU, minV, maxU, maxV, red, green, blue, alpha, cutoff,
                    bottomLeft, bottomRight, glyph, red, green, blue, bottomAlpha);
        }

        Blit(Pipeline pipeline, VulkanTextureBindings.Image image, float left, float top, float right, float bottom,
             float minU, float minV, float maxU, float maxV, float red, float green, float blue, float alpha, float cutoff) {
            this(pipeline, image, left, top, right, bottom, minU, minV, maxU, maxV, red, green, blue, alpha, cutoff,
                    left, right, false, alpha);
        }

        static Blit backgroundGradient(ScaledResolution size, int width, int height, int topColor, int bottomColor) {
            float right = (float) (width / size.getScaledWidth_double());
            float bottom = (float) (height / size.getScaledHeight_double());
            return gradient(0, 0, right, bottom, topColor, bottomColor);
        }

        static Blit gradient(float left, float top, float right, float bottom, int topColor, int bottomColor) {
            return tinted(Pipeline.TRANSLUCENT_FILL, WHITE, left, top, right, bottom, 0, 0, 0, 0,
                    topColor, bottomColor, -1.0F);
        }

        static Blit tinted(Pipeline pipeline, VulkanTextureBindings.Image image, float left, float top, float right, float bottom,
                           float minU, float minV, float maxU, float maxV, int topColor, int bottomColor, float cutoff) {
            return new Blit(pipeline, image, left, top, right, bottom, minU, minV, maxU, maxV,
                    (topColor >>> 16 & 255) / 255.0F, (topColor >>> 8 & 255) / 255.0F, (topColor & 255) / 255.0F,
                    (topColor >>> 24) / 255.0F, cutoff, left, right, false,
                    (bottomColor >>> 16 & 255) / 255.0F, (bottomColor >>> 8 & 255) / 255.0F, (bottomColor & 255) / 255.0F,
                    (bottomColor >>> 24) / 255.0F);
        }

        static Blit widget(Pipeline pipeline, VulkanTextureBindings.Image image, ScaledResolution size,
                           int x, int y, int u, int v, int width, int height, float cutoff) {
            double screenWidth = size.getScaledWidth_double();
            double screenHeight = size.getScaledHeight_double();
            return new Blit(pipeline, image, (float) (x / screenWidth), (float) (y / screenHeight),
                    (float) ((x + width) / screenWidth), (float) ((y + height) / screenHeight),
                    u / 256.0F, v / 256.0F, (u + width) / 256.0F, (v + height) / 256.0F,
                    1.0F, 1.0F, 1.0F, 1.0F, cutoff);
        }

        void buildVertices(ByteBuffer output) {
            // Start the glyph at top-left so the shared indices split it along the legacy font strip's diagonal.
            if (glyph) vertex(output, left, top, minU, minV, red, green, blue, alpha);
            vertex(output, bottomLeft, bottom, minU, maxV, bottomRed, bottomGreen, bottomBlue, bottomAlpha);
            vertex(output, bottomRight, bottom, maxU, maxV, bottomRed, bottomGreen, bottomBlue, bottomAlpha);
            vertex(output, right, top, maxU, minV, red, green, blue, alpha);
            if (!glyph) vertex(output, left, top, minU, minV, red, green, blue, alpha);
        }

        private void vertex(ByteBuffer output, float x, float y, float u, float v,
                            float red, float green, float blue, float opacity) {
            // Match OpenGL's unfused clip transform so rotated glyphs sample the same texels.
            float clipX = pose == null ? 2 * x - 1 : pose.m00() * x + pose.m10() * y + pose.m20();
            float clipY = pose == null ? 1 - 2 * y : pose.m01() * x + pose.m11() * y + pose.m21();
            output.putFloat(clipX).putFloat(clipY).putFloat(u).putFloat(v)
                    .putFloat(red).putFloat(green).putFloat(blue).putFloat(opacity).putFloat(cutoff);
        }
    }

    enum Pipeline {
        VIGNETTE("Vignette", new BlendFunction(BlendFactor.ZERO, BlendFactor.ONE_MINUS_SRC_COLOR, BlendFactor.ONE, BlendFactor.ZERO)),
        CREDITS_VIGNETTE("Credits vignette",
                new BlendFunction(BlendFactor.ZERO, BlendFactor.ONE_MINUS_SRC_COLOR, BlendFactor.ZERO, BlendFactor.ONE_MINUS_SRC_ALPHA)),
        TEXTURED("GUI textured", new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA, BlendFactor.ONE, BlendFactor.ZERO)),
        FILL("GUI fill", null),
        TRANSLUCENT_FILL("GUI translucent fill",
                new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA, BlendFactor.ONE, BlendFactor.ZERO)),
        PRESERVE_ALPHA_FILL("GUI fill preserving destination alpha",
                new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA, BlendFactor.ZERO, BlendFactor.ONE)),
        PANORAMA("GUI panorama crop", TEXTURED.blend),
        TEXTURED_OPAQUE("GUI textured without blending", null),
        INVENTORY_EFFECT("Inventory effect textured", TEXTURED.blend, new DepthStencilState(CompareOp.LESS_THAN, false)),
        INVENTORY_EFFECT_OPAQUE("Inventory effect without blending", null, new DepthStencilState(CompareOp.LESS_THAN, false)),
        ITEM_ATLAS("GUI premultiplied item atlas",
                new BlendFunction(BlendFactor.ONE, BlendFactor.ONE_MINUS_SRC_ALPHA, BlendFactor.ONE, BlendFactor.ZERO)),
        ITEM_ATLAS_STRAIGHT("GUI straight-alpha item atlas",
                new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA, BlendFactor.ONE, BlendFactor.ZERO)),
        ITEM_ATLAS_GLINT("GUI item glint",
                new BlendFunction(BlendFactor.SRC_COLOR, BlendFactor.ONE, BlendFactor.SRC_ALPHA, BlendFactor.ONE)),
        ITEM_ATLAS_DEPTH("GUI premultiplied item atlas with depth", ITEM_ATLAS.blend,
                new DepthStencilState(CompareOp.ALWAYS_PASS, true)),
        ITEM_ATLAS_STRAIGHT_DEPTH("GUI straight-alpha item atlas with depth", ITEM_ATLAS_STRAIGHT.blend,
                new DepthStencilState(CompareOp.ALWAYS_PASS, true)),
        PICTURE_IN_PICTURE("GUI premultiplied picture in picture", BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA),
        PICTURE_IN_PICTURE_FOREGROUND("GUI picture in picture foreground", PICTURE_IN_PICTURE.blend),
        INVERT("GUI invert", BlendFunction.INVERT),
        TEXT_HIGHLIGHT("GUI text highlight", BlendFunction.ADDITIVE);

        final String label;
        final BlendFunction blend;
        final DepthStencilState depth;

        Pipeline(String label, BlendFunction blend) {
            this(label, blend, null);
        }

        Pipeline(String label, BlendFunction blend, DepthStencilState depth) {
            this.label = label;
            this.blend = blend;
            this.depth = depth;
        }

    }

    record Item(ItemFeatureRenderer.Batch model, List<Blit> layer, int insertionIndex) {}

    record Clip(float left, float top, float right, float bottom) {
        RenderArea inViewport(RenderArea view) {
            int x0 = Math.clamp((int) Math.ceil(left - 0.5F), 0, view.width());
            int x1 = Math.clamp((int) Math.ceil(right - 0.5F), 0, view.width());
            int y0 = Math.clamp((int) Math.ceil(top - 0.5F), 0, view.height());
            int y1 = Math.clamp((int) Math.ceil(bottom - 0.5F), 0, view.height());
            return new RenderArea(view.x() + x0, view.y() + view.height() - y1, x1 - x0, y1 - y0);
        }
    }

    static final class RenderState {
        final List<Blit> blits = new ArrayList<>(HUD_QUADS);
        // OpenGL extracts the hotbar before the crosshair. GuiRenderer consumes it in the next stratum.
        final List<Blit> hotbar = new ArrayList<>(2);
        final List<Item> items = new ArrayList<>(HOTBAR_SLOTS);
        // The legacy durability strip covers the lower glyph pixels when both decorations share a slot.
        final List<Blit> decorations = new ArrayList<>();
        final List<Blit> playerStats = new ArrayList<>();
        final List<Blit> contextualBar = new ArrayList<>(2);
        final List<Blit> experienceLevel = new ArrayList<>();
        final List<Blit> selectedItemName = new ArrayList<>();
        final List<Blit> bossOverlay = new ArrayList<>();
        final List<Blit> debugOverlay = new ArrayList<>();
        final List<Blit> overlayMessage = new ArrayList<>();
        final List<Blit> title = new ArrayList<>();
        final List<Blit> scoreboardSidebar = new ArrayList<>();
        final List<Blit> chat = new ArrayList<>();
        final List<Blit> tabList = new ArrayList<>();
        final List<Blit> standaloneFps = new ArrayList<>();
        final List<Blit> screenBackground = new ArrayList<>();
        final List<Blit> screenLabels = new ArrayList<>();
        final List<Blit> clippedScreenContent = new ArrayList<>();
        final List<Blit> screenContent = new ArrayList<>();
        final List<Blit> slotHighlightFront = new ArrayList<>();
        final List<Blit> slotTooltip = new ArrayList<>();
        final List<Blit> inventoryEffects = new ArrayList<>();
        final List<Blit> carriedItem = new ArrayList<>();
        final List<Blit> tooltip = new ArrayList<>();
        final List<Blit> toasts = new ArrayList<>();
        ItemFeatureRenderer.Batch entity;
        List<Blit> entityLayer;
        RenderArea entityViewport;
        int entityBlitIndex;
        Blit sleepOverlay;
        VulkanTitlePanorama.RenderState panorama;
        Clip screenContentClip;
        int clippedScreenStart;

        void addItem(ItemFeatureRenderer.Batch model, List<Blit> layer) {
            items.add(new Item(model, layer, layer.size()));
        }

        void clear() {
            blits.clear();
            panorama = null;
            hotbar.clear();
            items.clear();
            decorations.clear();
            playerStats.clear();
            contextualBar.clear();
            experienceLevel.clear();
            selectedItemName.clear();
            bossOverlay.clear();
            debugOverlay.clear();
            overlayMessage.clear();
            title.clear();
            scoreboardSidebar.clear();
            chat.clear();
            tabList.clear();
            standaloneFps.clear();
            screenBackground.clear();
            screenLabels.clear();
            clippedScreenContent.clear();
            screenContentClip = null;
            screenContent.clear();
            slotHighlightFront.clear();
            slotTooltip.clear();
            inventoryEffects.clear();
            carriedItem.clear();
            tooltip.clear();
            toasts.clear();
            entity = null;
            entityLayer = null;
            entityViewport = null;
            entityBlitIndex = -1;
            sleepOverlay = null;
        }
    }

    private final VulkanDevice device;
    private final EnumMap<Pipeline, BackendRenderPipeline> pipelines = new EnumMap<>(Pipeline.class);
    private final IdentityHashMap<VulkanTextureBindings.Image, VulkanTexture> textures = new IdentityHashMap<>();
    private GpuBuffer vertices;
    private GpuBufferSlice.MappedView mapped;

    VulkanGuiRenderer(VulkanDevice device, int colorFormat, int depthFormat) {
        this.device = device;
        try (var vertex = VulkanGraphics.spirvModule(VERTEX, ShaderType.VERTEX, shaderc_glsl_vertex_shader, "gui_blit.vert");
             var fragment = VulkanGraphics.spirvModule(FRAGMENT, ShaderType.FRAGMENT, shaderc_glsl_fragment_shader, "gui_blit.frag");
             var foreground = VulkanGraphics.spirvModule(FOREGROUND_FRAGMENT, ShaderType.FRAGMENT,
                     shaderc_glsl_fragment_shader, "gui_pip_foreground.frag")) {
            for (Pipeline type : Pipeline.values()) {
                boolean testsModelDepth = type == Pipeline.PICTURE_IN_PICTURE_FOREGROUND;
                var sampler = new BindGroupLayout.UniformDescription("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER);
                var pipeline = new CreateInfo(type.label, List.of(new CreateInfo.Shader("GUI blit", "main", vertex),
                        new CreateInfo.Shader("GUI blit", "main", testsModelDepth ? foreground : fragment)),
                        List.of(new CreateInfo.VertexBuffer(0, STRIDE, 0)),
                        List.of(new CreateInfo.AttribBinding(0, 0, 0, GpuFormat.RG32_FLOAT),
                                new CreateInfo.AttribBinding(0, 1, 2 * Float.BYTES, GpuFormat.RG32_FLOAT),
                                new CreateInfo.AttribBinding(0, 2, 4 * Float.BYTES, GpuFormat.RGBA32_FLOAT),
                                new CreateInfo.AttribBinding(0, 3, 8 * Float.BYTES, GpuFormat.R32_FLOAT)),
                        testsModelDepth ? List.of(sampler,
                                new BindGroupLayout.UniformDescription("ModelDepth", UniformType.COMBINED_IMAGE_SAMPLER)) : List.of(sampler),
                        0, type.depth, PolygonMode.FILL, false,
                        List.of(type.blend == null ? ColorTargetState.DEFAULT : new ColorTargetState(type.blend)),
                        PrimitiveTopology.TRIANGLES);
                pipelines.put(type, RenderPearlPlatform.compilePipeline(device, pipeline, colorFormat, depthFormat));
            }
        }
    }

    void prepare(RenderState state, VulkanGuiItemAtlas itemAtlas, VulkanGuiEntityRenderer entityRenderer, int width, int height) {
        itemAtlas.prepare(state, width, height);
        entityRenderer.prepare(state, width, height);
        if (state.panorama != null) state.blits.addFirst(state.panorama.crop);
        state.blits.addAll(state.hotbar);
        state.hotbar.clear();
        state.blits.addAll(state.decorations);
        state.blits.addAll(state.playerStats);
        if (state.sleepOverlay != null) {
            // The sleep stratum tints the boss bar. Legacy XP, jump bars and item names stay above the tint.
            state.blits.addAll(state.bossOverlay);
            state.blits.add(state.sleepOverlay);
        }
        state.blits.addAll(state.contextualBar);
        state.blits.addAll(state.experienceLevel);
        state.blits.addAll(state.selectedItemName);
        if (state.sleepOverlay == null) state.blits.addAll(state.bossOverlay);
        // Legacy HUD messages, titles, sidebar, chat and player list draw over the debug text.
        state.blits.addAll(state.debugOverlay);
        // The legacy sidebar covers the overlay message and title where they overlap.
        state.blits.addAll(state.overlayMessage);
        state.blits.addAll(state.title);
        state.blits.addAll(state.scoreboardSidebar);
        state.blits.addAll(state.chat);
        state.blits.addAll(state.tabList);
        state.blits.addAll(state.standaloneFps);
        state.blits.addAll(state.screenBackground);
        state.blits.addAll(state.screenLabels);
        state.clippedScreenStart = state.blits.size();
        state.blits.addAll(state.clippedScreenContent);
        state.blits.addAll(state.screenContent);
        state.blits.addAll(state.slotHighlightFront);
        state.blits.addAll(state.carriedItem);
        state.blits.addAll(state.slotTooltip);
        // The effect panel draws over decorations wherever the item model did not write depth.
        state.blits.addAll(state.inventoryEffects);
        state.blits.addAll(state.tooltip);
        state.blits.addAll(state.toasts);
        textures.entrySet().removeIf(entry -> {
            if (state.blits.stream().anyMatch(blit -> blit.image() == entry.getKey())) return false;
            entry.getValue().close();
            return true;
        });
        if (state.blits.isEmpty()) return;
        long bytes = (long) state.blits.size() * QUAD_BYTES;
        if (vertices == null || vertices.size() < bytes) {
            long capacity = vertices == null ? (HUD_QUADS + HOTBAR_SLOTS + DECORATION_QUADS) * QUAD_BYTES
                    : vertices.size() * 2;
            if (mapped != null) mapped.close();
            if (vertices != null) vertices.close();
            vertices = device.createBuffer(() -> "GUI vertices", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE,
                    Math.max(bytes, capacity));
            mapped = vertices.map(false, true);
        }
        var output = mapped.data().duplicate().order(ByteOrder.nativeOrder());
        for (Blit blit : state.blits) {
            if (blit.image() != null) {
                textures.computeIfAbsent(blit.image(), image -> image.uploadSampled(device, blit.pipeline().label));
            }
            blit.buildVertices(output);
        }
    }

    void draw(RenderState state, VulkanRenderPass pass, VulkanGpuBuffer quadIndices, VulkanTexture atlas,
              VulkanGuiItemAtlas itemAtlas, VulkanGuiEntityRenderer entityRenderer, VulkanTitlePanorama panorama, MemoryStack stack, RenderArea view) {
        pass.setIndexBuffer(quadIndices, IndexType.INT);
        int clippedEnd = state.clippedScreenStart + state.clippedScreenContent.size();
        for (int index = 0; index < state.blits.size(); index++) {
            if (!state.clippedScreenContent.isEmpty()) {
                if (index == state.clippedScreenStart) {
                    VulkanGraphics.viewport(stack, pass.commandBuffer(), view.x(), view.y(), view.width(), view.height(),
                            state.screenContentClip.inViewport(view));
                } else if (index == clippedEnd) {
                    VulkanGraphics.viewport(stack, pass.commandBuffer(), view.x(), view.y(), view.width(), view.height());
                }
            }
            Blit blit = state.blits.get(index);
            TextureViewAndSampler texture = switch (blit.pipeline()) {
                case ITEM_ATLAS, ITEM_ATLAS_DEPTH -> itemAtlas.binding(false);
                case ITEM_ATLAS_STRAIGHT, ITEM_ATLAS_STRAIGHT_DEPTH, ITEM_ATLAS_GLINT -> itemAtlas.binding(true);
                case PICTURE_IN_PICTURE, PICTURE_IN_PICTURE_FOREGROUND -> entityRenderer.binding();
                case PANORAMA -> panorama.binding();
                default -> (blit.image() == null ? atlas : textures.get(blit.image())).renderPearlBinding();
            };
            pass.setPipeline(pipelines.get(blit.pipeline()));
            pass.setUniform(0, texture);
            if (blit.pipeline() == Pipeline.PICTURE_IN_PICTURE_FOREGROUND) {
                pass.setUniform(1, entityRenderer.depthBinding());
            }
            pass.setVertexBuffer(0, vertices.slice(index * QUAD_BYTES, QUAD_BYTES));
            pass.drawIndexed(6, 1, 0, 0, 0);
        }
    }

    @Override
    public void close() {
        for (VulkanTexture texture : textures.values()) texture.close();
        if (mapped != null) mapped.close();
        if (vertices != null) vertices.close();
        for (BackendRenderPipeline pipeline : pipelines.values()) pipeline.close();
    }
}
