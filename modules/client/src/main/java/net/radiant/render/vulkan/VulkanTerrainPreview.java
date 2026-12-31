package net.radiant.render.vulkan;

import com.mojang.renderpearl.api.commands.RenderPass.RenderArea;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiConfirmOpenLink;
import net.minecraft.client.gui.GuiCreateFlatWorld;
import net.minecraft.client.gui.GuiFlatPresets;
import net.minecraft.client.gui.GuiCreateWorld;
import net.minecraft.client.gui.GuiCustomizeWorldScreen;
import net.minecraft.client.gui.GuiScreenCustomizePresets;
import net.minecraft.client.gui.GuiControls;
import net.minecraft.client.gui.GuiCustomizeSkin;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiDownloadTerrain;
import net.minecraft.client.gui.GuiErrorScreen;
import net.minecraft.client.gui.GuiLanguage;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMemoryErrorScreen;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiRenameWorld;
import net.minecraft.client.gui.GuiScreenOptionsSounds;
import net.minecraft.client.gui.GuiVideoSettings;
import net.minecraft.client.gui.GuiSelectWorld;
import net.minecraft.client.gui.GuiSelectWorld.DeleteWorldConfirmation;
import net.minecraft.client.gui.GuiMultiplayer.DeleteServerConfirmation;
import net.minecraft.client.gui.GuiScreenAddServer;
import net.minecraft.client.gui.GuiScreenServerList;
import net.minecraft.client.gui.GuiScreenWorking;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.ScreenChatOptions;
import net.minecraft.client.gui.resourcepack.GuiScreenResourcePacks;
import net.minecraft.client.gui.resourcepack.GuiScreenResourcePacks.IncompatiblePackConfirmation;
import net.minecraft.client.network.NetHandlerPlayClient.PackConfirmScreen;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.renderer.chunk.CompiledChunk;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureCompass;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.RenderLayer;
import net.optifine.Config;
import net.optifine.gui.GuiAnimationSettingsOF;
import net.optifine.gui.GuiDetailSettingsOF;
import net.optifine.gui.GuiMessage;
import net.optifine.gui.GuiOtherSettingsOF;
import net.optifine.gui.GuiOtherSettingsOF.ResetConfirmation;
import net.optifine.gui.GuiPerformanceSettingsOF;
import net.optifine.gui.GuiQualitySettingsOF;
import net.optifine.gui.GuiScreenCapeOF;
import net.optifine.gui.GuiShaderMessage;
import net.optifine.shaders.gui.GuiShaderOptions;
import net.optifine.shaders.gui.GuiShaders;
import net.optifine.shaders.gui.GuiShaders.IncompatibleShaderPackConfirmation;
import net.radiant.render.opengl.OpenGlMipmapFilter;
import net.radiant.render.terrain.TerrainDrawSubmitter;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL13;
import org.lwjgl.system.MemoryStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.system.MemoryUtil.memAlloc;
import static org.lwjgl.system.MemoryUtil.memFree;

/** Temporary presentation bridge while 1.8.9 runs its game loop and chunk builders. */
public final class VulkanTerrainPreview implements AutoCloseable {
    public enum ScreenEffect { BLOCK, WATER, FIRE }
    public static final boolean ENABLED = Boolean.getBoolean("radiant.vulkan.terrain");
    static final boolean COMPARE = Boolean.getBoolean("radiant.vulkan.compareTerrain");
    private static final boolean HIDE_PREVIEW = Boolean.getBoolean("radiant.vulkan.hidePreview");
    private static final Logger LOGGER = LoggerFactory.getLogger(VulkanTerrainPreview.class);
    private static final RenderLayer[] LAYERS = RenderLayer.values();
    private static VulkanTerrainPreview active;
    private static boolean manuallyClosed;
    private static boolean unsupportedSettings;

    private final long window;
    private final VulkanTerrainScene terrain = new VulkanTerrainScene();
    private final VulkanPresenter presenter;
    private final Map<RenderChunk, VulkanTerrainMeshes.Slice[]> sections = new IdentityHashMap<>();
    private boolean atlasDirty = true;
    private boolean windowActive;
    private int sourceWidth;
    private int sourceHeight;
    private Extraction frame;
    private boolean frameStarted;
    private ItemFeatureRenderer.Batch itemBatch;
    private boolean guiItem;
    private HudText itemDecorations;
    private ScaledResolution experienceLevelSize;
    private record TextPose(float x, float y, float scale) {
        static final TextPose IDENTITY = new TextPose(0, 0, 1);

        float vertexX(int coordinate, double width) {
            return screenX(Float.intBitsToFloat(coordinate), width);
        }

        float vertexY(int coordinate, double height) {
            return screenY(Float.intBitsToFloat(coordinate), height);
        }

        float screenX(float coordinate, double width) {
            return (float) ((x + scale * coordinate) / width);
        }

        float screenY(float coordinate, double height) {
            return (float) ((y + scale * coordinate) / height);
        }
    }

    private record HudText(ScaledResolution size, List<VulkanGuiRenderer.Blit> blits, TextPose pose,
                           Matrix3x2fc affinePose) {
        HudText(ScaledResolution size, List<VulkanGuiRenderer.Blit> blits, TextPose pose) {
            this(size, blits, pose, null);
        }
    }

    private HudText hudText;
    private enum ModelCapture { SPECIAL_ITEM, MOB_APPEARANCE, ENTITY_OUTLINE, LIVING, LIVING_MODEL_LAYER, LIVING_LAYER, DRAGON_DISSOLVE_MASK, BLOCK_ENTITY_CRUMBLING }

    private ModelCapture modelCapture;
    private boolean blockModel;
    private ItemStack framedItem;
    private boolean signText;
    private ItemFeatureRenderer.Batch nameTags;
    private float clearRed, clearGreen, clearBlue;
    private TerrainComparison comparison;
    private int screenFramebuffer = -1;
    private boolean auxiliaryFramebuffer;
    private int presentationWidth, presentationHeight;
    private long frames;
    private long drawCalls;

    private VulkanTerrainPreview(long window, int width, int height) {
        this.window = window;
        this.sourceWidth = width;
        this.sourceHeight = height;
        this.presenter = new VulkanPresenter(window, terrain, COMPARE);
    }

    public static void openIfNeeded(Minecraft mc) {
        if (manuallyClosed) {
            return;
        }
        // Worldless screens submit directly to the GUI pipelines.
        if (mc.world != null && (Config.isShaders() || Config.isMultiTexture())) {
            if (!unsupportedSettings) {
                shutdown();
                unsupportedSettings = true;
                LOGGER.warn("Vulkan terrain preview requires shader packs, antialiasing, and anisotropic filtering to be off");
            }
            return;
        }
        unsupportedSettings = false;
        if (active != null) {
            if (mc.displayWidth != active.sourceWidth || mc.displayHeight != active.sourceHeight) {
                active.sourceWidth = mc.displayWidth;
                active.sourceHeight = mc.displayHeight;
                glfwSetWindowSize(active.window, active.sourceWidth, active.sourceHeight);
            }
            if (!active.windowActive) {
                active.resumePreview();
            }
            return;
        }
        glfwWindowHint(GLFW_CLIENT_API, GLFW_NO_API);
        glfwWindowHint(GLFW_FOCUS_ON_SHOW, GLFW_FALSE);
        glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);
        long window;
        try {
            window = glfwCreateWindow(mc.displayWidth, mc.displayHeight, "Radiant Vulkan Terrain", 0, 0);
        } finally {
            glfwWindowHint(GLFW_CLIENT_API, GLFW_OPENGL_API);
            glfwWindowHint(GLFW_FOCUS_ON_SHOW, GLFW_TRUE);
        }
        if (window == 0) {
            throw new IllegalStateException("Could not create Vulkan terrain window");
        }
        VulkanTerrainPreview preview = new VulkanTerrainPreview(window, mc.displayWidth, mc.displayHeight);
        try {
            preview.presenter.initialize(Boolean.parseBoolean(System.getProperty("radiant.vulkan.validation", "false")));
            preview.resumePreview();
            active = preview;
        } catch (RuntimeException | Error e) {
            preview.close();
            throw e;
        }
    }

    public static void upload(RenderChunk chunk, CompiledChunk compiled, RenderLayer layer, WorldRenderer mesh) {
        VulkanTerrainPreview preview = active;
        if (preview == null) {
            return;
        }
        if (Config.isShaders() || Config.isMultiTexture()) {
            return;
        }
        // An empty display-list upload does not target the chunk's layer list.
        // VBO uploads replace the layer buffer even when the upload is empty.
        if (!OpenGlHelper.useVbo() && compiled.isLayerEmpty(layer)) {
            return;
        }
        ByteBuffer vertices = mesh.getByteBuffer();
        int vertexCount = mesh.getVertexCount();
        if (mesh.getDrawMode() != GL_QUADS || mesh.getVertexFormat().getNextOffset() != VulkanTerrainMeshes.STRIDE
                || vertexCount % 4 != 0 || vertices.remaining() != vertexCount * VulkanTerrainMeshes.STRIDE) {
            throw new IllegalStateException("Unexpected chunk vertex buffer for Vulkan terrain");
        }
        VulkanTerrainMeshes.Slice[] layers = preview.sections.computeIfAbsent(chunk,
                unused -> new VulkanTerrainMeshes.Slice[LAYERS.length]);
        int index = layer.ordinal();
        VulkanTerrainMeshes.Slice previous = layers[index];
        layers[index] = vertexCount == 0 ? null : preview.terrain.upload(vertices);
        if (previous != null) {
            preview.terrain.retire(previous);
        }
    }

    public static void remove(RenderChunk chunk) {
        VulkanTerrainPreview preview = active;
        if (preview != null) {
            preview.retire(preview.sections.remove(chunk));
        }
    }

    private void retire(VulkanTerrainMeshes.Slice[] layers) {
        if (layers != null) {
            for (VulkanTerrainMeshes.Slice mesh : layers) {
                if (mesh != null) {
                    terrain.retire(mesh);
                }
            }
        }
    }

    public static void invalidateTerrain() {
        VulkanTerrainPreview preview = active;
        if (preview != null) {
            preview.frame = null;
            preview.sections.values().forEach(preview::retire);
            preview.sections.clear();
            preview.atlasDirty = true;
            preview.terrain.setAtlas(null);
            preview.terrain.clouds.invalidateTexture();
            preview.terrain.weather.invalidateTextures();
            preview.terrain.particles.invalidateTexture();
            preview.terrain.items.invalidateTextures();
            preview.terrain.border.invalidateTexture();
            preview.terrain.sun.invalidateTexture();
            preview.terrain.moon.invalidateTexture();
        }
    }

    public static void updateSprite(TextureAtlasSprite sprite, int[][] pixels) {
        VulkanTerrainPreview preview = active;
        if (preview == null || preview.atlasDirty) {
            return;
        }
        String name = sprite.getIconName();
        if (Minecraft.get().getTextureMapBlocks().getAtlasSprite(name) == sprite) {
            preview.terrain.updateSprite(name, sprite.getOriginX(), sprite.getOriginY(),
                    sprite.getIconWidth(), sprite.getIconHeight(), pixels);
        }
    }

    public static void leaveWorld() {
        if (active != null) {
            invalidateTerrain();
            active.suspendPreview();
        }
    }

    private void suspendPreview() {
        frameStarted = false;
        if (windowActive && !HIDE_PREVIEW) {
            glfwHideWindow(window);
        }
        windowActive = false;
    }

    private void resumePreview() {
        if (!HIDE_PREVIEW) {
            glfwShowWindow(window);
        }
        windowActive = true;
    }

    public static void beginWorld(Minecraft mc) {
        openIfNeeded(mc);
        VulkanTerrainPreview preview = active;
        if (preview != null) {
            preview.beginFrame(mc.entityRenderer.fogColorRed, mc.entityRenderer.fogColorGreen,
                    mc.entityRenderer.fogColorBlue);
            if (COMPARE && preview.frames % 47 == 0 && OpenGlHelper.isFramebufferEnabled()) {
                if (preview.comparison == null) preview.comparison = new TerrainComparison();
                preview.comparison.begin(preview.sourceWidth, preview.sourceHeight);
                preview.comparison.copyBackground();
            }
        }
    }

    public static void beginWorldlessScreen(Minecraft mc) {
        boolean working = mc.currentScreen instanceof GuiScreenWorking progress && !progress.isDoneWorking();
        if (!(mc.currentScreen instanceof GuiDisconnected)
                && !(mc.currentScreen instanceof GuiConnecting)
                && !(mc.currentScreen instanceof GuiDownloadTerrain)
                && !(mc.currentScreen instanceof GuiErrorScreen)
                && !(mc.currentScreen instanceof GuiMemoryErrorScreen)
                && !(mc.currentScreen instanceof GuiConfirmOpenLink)
                && !(mc.currentScreen instanceof DeleteServerConfirmation)
                && !(mc.currentScreen instanceof GuiScreenServerList)
                && !(mc.currentScreen instanceof GuiScreenAddServer)
                && !(mc.currentScreen instanceof GuiMultiplayer)
                && !(mc.currentScreen instanceof GuiSelectWorld)
                && !(mc.currentScreen instanceof DeleteWorldConfirmation)
                && !(mc.currentScreen instanceof GuiRenameWorld)
                && !(mc.currentScreen instanceof GuiCreateWorld)
                && !(mc.currentScreen instanceof GuiCustomizeWorldScreen)
                && !(mc.currentScreen instanceof GuiScreenCustomizePresets)
                && !(mc.currentScreen instanceof GuiCreateFlatWorld)
                && !(mc.currentScreen instanceof GuiFlatPresets)
                && !(mc.currentScreen instanceof GuiOptions)
                && !(mc.currentScreen instanceof GuiControls)
                && !(mc.currentScreen instanceof GuiCustomizeSkin)
                && !(mc.currentScreen instanceof GuiScreenCapeOF)
                && !(mc.currentScreen instanceof GuiShaderMessage)
                && !(mc.currentScreen instanceof GuiMessage)
                && !(mc.currentScreen instanceof ScreenChatOptions)
                && !(mc.currentScreen instanceof GuiLanguage)
                && !(mc.currentScreen instanceof GuiScreenResourcePacks)
                && !(mc.currentScreen instanceof IncompatiblePackConfirmation)
                && !(mc.currentScreen instanceof PackConfirmScreen)
                && !(mc.currentScreen instanceof GuiScreenOptionsSounds)
                && !(mc.currentScreen instanceof GuiVideoSettings)
                && !(mc.currentScreen instanceof GuiAnimationSettingsOF)
                && !(mc.currentScreen instanceof GuiDetailSettingsOF)
                && !(mc.currentScreen instanceof GuiOtherSettingsOF)
                && !(mc.currentScreen instanceof ResetConfirmation)
                && !(mc.currentScreen instanceof GuiPerformanceSettingsOF)
                && !(mc.currentScreen instanceof GuiQualitySettingsOF)
                && !(mc.currentScreen instanceof GuiShaders)
                && !(mc.currentScreen instanceof GuiShaderOptions)
                && !(mc.currentScreen instanceof IncompatibleShaderPackConfirmation)
                && !(mc.currentScreen instanceof GuiMainMenu)
                && !working) {
            if (active != null) active.suspendPreview();
            return;
        }
        // Minecraft presents the OpenGL framebuffer before present() compares the two windows.
        beginScreenFrame(mc, 0, 0, 0, 0);
    }

    public static void beginLoadingScreen(Minecraft mc, Framebuffer framebuffer, int width, int height) {
        float[] color = framebuffer.framebufferColor;
        beginScreenFrame(mc, 0, color[0], color[1], color[2]);
        if (active != null && OpenGlHelper.isFramebufferEnabled()) {
            active.auxiliaryFramebuffer = true;
            active.presentationWidth = width;
            active.presentationHeight = height;
        }
    }

    public static void extractStartupSplash(Minecraft mc, ScaledResolution size, Framebuffer framebuffer,
                                            int logoX, int logoY, int logoSize) {
        openIfNeeded(mc);
        var preview = active;
        if (preview == null) return;

        float[] clear = framebuffer.framebufferColor;
        preview.beginFrame(clear[0], clear[1], clear[2]);
        preview.auxiliaryFramebuffer = OpenGlHelper.isFramebufferEnabled();
        if (canCompareScreens()) {
            if (preview.comparison == null) preview.comparison = new TerrainComparison();
            preview.screenFramebuffer = 0;
        }

        // The rounded OpenGL blit viewport starts at the bottom left. The window
        // clips any excess at the right and top, so shift the logo up by the excess height.
        boolean framebufferEnabled = OpenGlHelper.isFramebufferEnabled();
        float xScale = framebufferEnabled ? (float) size.getScaleFactor() / mc.displayWidth : 1.0F / size.getScaledWidth();
        float yScale = framebufferEnabled ? (float) size.getScaleFactor() / mc.displayHeight : 1.0F / size.getScaledHeight();
        float yOffset = framebufferEnabled ? (float) (mc.displayHeight - framebuffer.framebufferHeight) / mc.displayHeight : 0;
        var gui = preview.terrain.gui;
        var texture = preview.terrain.items.boundTexture();
        var pipeline = preview.guiTexturePipeline(null);
        float cutoff = glIsEnabled(GL_ALPHA_TEST) ? glGetFloat(GL_ALPHA_TEST_REF) : -1.0F;
        gui.screenBackground.add(VulkanGuiRenderer.Blit.tinted(pipeline, texture,
                0, 0, 1, 1, 0, 0, 0, 0, -1, -1, cutoff));
        gui.screenContent.add(VulkanGuiRenderer.Blit.tinted(pipeline, texture,
                logoX * xScale, logoY * yScale + yOffset,
                (logoX + logoSize) * xScale, (logoY + logoSize) * yScale + yOffset,
                0, 0, 1, 1, -1, -1, cutoff));
    }

    private static void beginScreenFrame(Minecraft mc, int framebuffer, float red, float green, float blue) {
        openIfNeeded(mc);
        VulkanTerrainPreview preview = active;
        if (preview != null) {
            preview.beginFrame(red, green, blue);
            if (canCompareScreens() && preview.frames % 47 == 0 && OpenGlHelper.isFramebufferEnabled()) {
                if (preview.comparison == null) preview.comparison = new TerrainComparison();
                preview.screenFramebuffer = framebuffer;
            }
        }
    }

    private static boolean canCompareScreens() {
        return COMPARE && !Config.isShaders() && !Config.isMultiTexture();
    }

    private void beginFrame(float red, float green, float blue) {
        clearRed = red;
        clearGreen = green;
        clearBlue = blue;
        terrain.upperSky = null;
        terrain.lowerSky = null;
        terrain.twilight = null;
        terrain.stars = null;
        terrain.clouds.visible = false;
        terrain.outline.bounds = null;
        terrain.damage.vertices = null;
        terrain.particles.clear();
        terrain.items.clear();
        terrain.gui.clear();
        terrain.weather.clear();
        terrain.border.vertices = null;
        terrain.sun.visible = false;
        terrain.moon.visible = false;
        terrain.sourceWidth = sourceWidth;
        terrain.sourceHeight = sourceHeight;
        frameStarted = true;
        frame = null;
        screenFramebuffer = -1;
        auxiliaryFramebuffer = false;
        presentationWidth = presentationHeight = 0;
        if (comparison != null) comparison.end();
    }

    public static void skyPlane(boolean upper, int radius, Runnable drawReference) {
        VulkanTerrainPreview preview = active;
        if (preview == null || !preview.frameStarted) return;
        var plane = VulkanSkyBackground.capture(upper, radius);
        if (upper) preview.terrain.upperSky = plane;
        else preview.terrain.lowerSky = plane;
        replaySky(drawReference);
    }

    public static void submitBlockOutline(AxisAlignedBB bounds) {
        VulkanTerrainPreview preview = active;
        if (preview == null || !preview.frameStarted) return;
        preview.terrain.outline.capture(bounds);
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(() -> RenderGlobal.drawSelectionBoundingBox(bounds));
        }
    }

    public static void submitBlockDamage(WorldRenderer mesh) {
        VulkanTerrainPreview preview = active;
        if (preview == null || !preview.frameStarted || mesh.getVertexCount() == 0) return;
        int[] vertices = mesh.getVertexState().getRawBuffer();
        preview.terrain.damage.capture(vertices);
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(vertices, DefaultVertexFormats.BLOCK);
        }
    }

    public static void withItemSubmissions(boolean litParticles, Runnable render) {
        VulkanTerrainPreview preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }
        var previous = preview.itemBatch;
        preview.itemBatch = litParticles ? preview.terrain.items.litParticles : preview.terrain.items.drops;
        try {
            render.run();
        } finally {
            preview.itemBatch = previous;
        }
    }

    public static void clearReferenceDepth() {
        VulkanTerrainPreview preview = active;
        if (preview != null && preview.frameStarted && preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawSky(() -> glClear(GL_DEPTH_BUFFER_BIT));
        }
    }

    public static void withFirstPersonItems(Runnable render) {
        VulkanTerrainPreview preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }
        var previous = preview.itemBatch;
        preview.itemBatch = preview.terrain.items.firstPersonItems;
        try {
            render.run();
        } finally {
            preview.itemBatch = previous;
        }
    }

    public static void withFramedItem(ItemStack item, Runnable render) {
        VulkanTerrainPreview preview = active;
        if (preview == null || preview.itemBatch == null || item == null) {
            render.run();
            return;
        }
        ItemStack previous = preview.framedItem;
        preview.framedItem = item;
        try {
            render.run();
        } finally {
            preview.framedItem = previous;
        }
    }

    public static boolean capturingTransformedItems() {
        return active != null && (active.framedItem != null || active.itemBatch == active.terrain.items.firstPersonItems);
    }

    public static boolean capturingEntityItems() {
        return active != null && active.itemBatch != null;
    }

    public static void withSpecialItem(Runnable render) {
        withModelCapture(ModelCapture.SPECIAL_ITEM, render);
    }

    public static void withMobAppearance(Runnable render) {
        withModelCapture(ModelCapture.MOB_APPEARANCE, render);
    }

    public static void withEntityOutline(Runnable render) {
        if (active == null || !OpenGlHelper.isFramebufferEnabled()) {
            render.run();
            return;
        }
        withModelCapture(ModelCapture.ENTITY_OUTLINE, render);
    }

    public static Runnable outlineSobelStateCapture() {
        VulkanTerrainPreview preview = active;
        if (preview == null || preview.terrain.items.entityOutlines.isEmpty()) return null;
        // The legacy blend cache can leave blending disabled when Sobel follows the prior frame's blit.
        return () -> preview.terrain.blendOutlineEdges = glIsEnabled(GL_BLEND);
    }

    public static void compositeEntityOutline(Runnable composite) {
        VulkanTerrainPreview preview = active;
        if (preview != null && preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(composite);
        }
    }

    public static void withLivingModel(Runnable render) {
        withModelCapture(ModelCapture.LIVING, render);
    }

    public static void withLivingModelLayer(Runnable render) {
        withModelCapture(ModelCapture.LIVING_MODEL_LAYER, render);
    }

    public static void withLivingLayer(Runnable render) {
        withModelCapture(ModelCapture.LIVING_LAYER, render);
    }

    public static void withDragonDissolveMask(Runnable render) {
        withModelCapture(ModelCapture.DRAGON_DISSOLVE_MASK, render);
    }

    public static void withRenderPearlBlockEntityModel(boolean damaged, Runnable render) {
        withModelCapture(damaged ? ModelCapture.BLOCK_ENTITY_CRUMBLING : ModelCapture.LIVING_MODEL_LAYER, render);
    }

    private static void withModelCapture(ModelCapture capture, Runnable render) {
        VulkanTerrainPreview preview = active;
        if (preview == null || preview.itemBatch == null
                || (capture == ModelCapture.MOB_APPEARANCE && preview.itemBatch != preview.terrain.items.litParticles)
                || ((capture == ModelCapture.LIVING || capture == ModelCapture.LIVING_MODEL_LAYER || capture == ModelCapture.LIVING_LAYER
                || capture == ModelCapture.DRAGON_DISSOLVE_MASK || capture == ModelCapture.BLOCK_ENTITY_CRUMBLING)
                && preview.modelCapture != null)) {
            render.run();
            return;
        }
        ModelCapture previous = preview.modelCapture;
        preview.modelCapture = capture;
        try {
            render.run();
        } finally {
            preview.modelCapture = previous;
        }
    }

    public static boolean capturingModel() {
        return active != null && active.modelCapture != null;
    }

    public static void withSignText(Runnable render) {
        VulkanTerrainPreview preview = active;
        if (preview == null || preview.itemBatch == null) {
            render.run();
            return;
        }
        boolean previous = preview.signText;
        preview.signText = true;
        try {
            render.run();
        } finally {
            preview.signText = previous;
        }
    }

    public static void submitNameTag(Runnable render) {
        VulkanTerrainPreview preview = active;
        if (preview == null || preview.itemBatch == null) {
            render.run();
            return;
        }
        var previous = preview.nameTags;
        var phase = new ItemFeatureRenderer.Batch();
        preview.nameTags = phase;
        try {
            render.run();
            // The legacy foreground can overwrite the see-through part at the same pixels.
            // Finish the feature at this entity's ordered position, before subsequent entities draw.
            preview.itemBatch.append(phase);
        } finally {
            preview.nameTags = previous;
        }
    }

    public static boolean capturingText() {
        return active != null && (active.signText || active.nameTags != null
                || active.itemDecorations != null || active.experienceLevelSize != null
                || active.hudText != null);
    }

    public static void submitGlyph(int[] vertices) {
        submitText(vertices, DefaultVertexFormats.POSITION_TEX, GL_TRIANGLE_STRIP);
    }

    public static void submitTextDecoration(WorldRenderer mesh) {
        if (capturingText()) submitText(mesh.getVertexState().getRawBuffer(), DefaultVertexFormats.POSITION, GL_QUADS);
    }

    public static void submitNameTagBackground(WorldRenderer mesh) {
        if (active != null && active.nameTags != null) {
            submitText(mesh.getVertexState().getRawBuffer(), DefaultVertexFormats.POSITION_COLOR, GL_QUADS);
        }
    }

    private static void submitText(int[] vertices, VertexFormat format, int mode) {
        VulkanTerrainPreview preview = active;
        if (preview.itemDecorations != null) {
            var capture = preview.itemDecorations;
            capture.blits().add(preview.guiGlyph(vertices, capture.size(), capture.pose()));
        } else if (preview.experienceLevelSize != null) {
            preview.terrain.gui.experienceLevel.add(preview.guiGlyph(vertices, preview.experienceLevelSize, TextPose.IDENTITY));
        } else if (preview.hudText != null) {
            var size = preview.hudText.size();
            preview.hudText.blits().add(format == DefaultVertexFormats.POSITION_TEX
                    ? preview.guiGlyph(vertices, size, preview.hudText.pose())
                    : preview.guiTextLine(vertices, size, preview.hudText.pose()));
        } else {
            preview.ensureAtlas(Minecraft.get());
            boolean textured = format == DefaultVertexFormats.POSITION_TEX;
            if (preview.nameTags != null) {
                preview.terrain.items.submitNameTagText(preview.nameTags, vertices, textured, format == DefaultVertexFormats.POSITION_COLOR);
            } else {
                preview.terrain.items.submitSignText(preview.itemBatch, vertices, textured);
            }
        }
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(vertices, format, mode);
        }
    }

    public static void submitModelPart(int[] vertices, int displayList) {
        VulkanTerrainPreview preview = active;
        if (!capturingModel() || vertices.length == 0) return;
        if ((preview.modelCapture == ModelCapture.LIVING_MODEL_LAYER || preview.modelCapture == ModelCapture.LIVING_LAYER
                || preview.modelCapture == ModelCapture.DRAGON_DISSOLVE_MASK)
                && !ItemFeatureRenderer.supportsLivingLayer(preview.modelCapture == ModelCapture.LIVING_MODEL_LAYER)) return;
        preview.ensureAtlas(Minecraft.get());
        // Snapshot current model color before replaying the legacy display list.
        var items = preview.terrain.items;
        int[] quads = vertices.clone();
        switch (preview.modelCapture) {
            case SPECIAL_ITEM -> items.submitSpecial(preview.itemBatch, quads);
            case MOB_APPEARANCE -> items.submitMobAppearance(preview.itemBatch, quads);
            case ENTITY_OUTLINE -> {
                items.submitEntityOutline(quads);
                return;
            }
            case LIVING, LIVING_MODEL_LAYER -> items.submitLivingModel(preview.itemBatch, quads, true);
            case LIVING_LAYER -> items.submitLivingModel(preview.itemBatch, quads, false);
            case DRAGON_DISSOLVE_MASK -> items.submitDragonDissolveMask(preview.itemBatch, quads);
            case BLOCK_ENTITY_CRUMBLING -> items.submitCrumblingModel(preview.itemBatch, quads);
        }
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(() -> GlStateManager.callList(displayList));
        }
    }

    public static void invalidateItemTexture(int texture) {
        if (active != null) active.terrain.items.invalidateTexture(texture);
    }

    public static void submitVignette(ScaledResolution size, float red, float greenBlue, WorldRenderer mesh) {
        submitGuiBlit(VulkanGuiRenderer.Pipeline.VIGNETTE, size, red, greenBlue, 1.0F, null, mesh);
    }

    public static void submitPumpkinOverlay(ScaledResolution size, WorldRenderer mesh) {
        submitGuiBlit(VulkanGuiRenderer.Pipeline.TEXTURED, size, 1.0F, 1.0F, 1.0F, null, mesh);
    }

    public static void submitPortalOverlay(ScaledResolution size, TextureAtlasSprite sprite, float alpha, WorldRenderer mesh) {
        submitGuiBlit(VulkanGuiRenderer.Pipeline.TEXTURED, size, 1.0F, 1.0F, alpha, sprite, mesh);
    }

    public static void submitCrosshair(ScaledResolution size, int x, int y, Runnable reference) {
        var preview = active;
        if (preview == null || !preview.frameStarted) return;

        preview.terrain.gui.blits.add(VulkanGuiRenderer.Blit.widget(VulkanGuiRenderer.Pipeline.INVERT,
                preview.terrain.items.boundTexture(), size, x, y, 0, 0, 16, 16, glGetFloat(GL_ALPHA_TEST_REF)));
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(reference);
        }
    }

    public static void submitHotbar(ScaledResolution size, int x, int y, int selectionX,
                                    Runnable background, Runnable selection) {
        var preview = active;
        if (preview == null || !preview.frameStarted) return;

        var widgets = preview.terrain.items.boundTexture();
        float cutoff = glIsEnabled(GL_ALPHA_TEST) ? glGetFloat(GL_ALPHA_TEST_REF) : -1.0F;
        var hotbar = preview.terrain.gui.hotbar;
        hotbar.add(VulkanGuiRenderer.Blit.widget(VulkanGuiRenderer.Pipeline.TEXTURED,
                widgets, size, x, y, 0, 0, 182, 22, cutoff));
        hotbar.add(VulkanGuiRenderer.Blit.widget(VulkanGuiRenderer.Pipeline.TEXTURED,
                widgets, size, selectionX, y - 1, 0, 22, 24, 22, cutoff));
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(() -> {
                background.run();
                selection.run();
            });
        }
    }

    public static void extractSpectatorHotbar(ScaledResolution size, Runnable render) {
        var preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }
        preview.captureHudText(size, preview.terrain.gui.hotbar, render);
    }

    public static void extractSpectatorIcon(int x, float y, Runnable render) {
        var preview = active;
        if (preview == null || preview.hudText == null) {
            render.run();
            return;
        }
        var capture = preview.hudText;
        preview.captureHudText(new HudText(capture.size(), capture.blits(), new TextPose(x, y, 1)), render);
    }

    public static boolean capturingGuiItem() {
        return active != null && active.guiItem;
    }

    public static void submitPlayerStat(ScaledResolution size, int x, int y, int u, int v, Runnable reference) {
        var preview = active;
        if (preview == null || !preview.frameStarted) return;

        preview.terrain.gui.playerStats.add(VulkanGuiRenderer.Blit.widget(VulkanGuiRenderer.Pipeline.TEXTURED,
                preview.terrain.items.boundTexture(), size, x, y, u, v, 9, 9, glGetFloat(GL_ALPHA_TEST_REF)));
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(reference);
        }
    }

    public static void submitContextualBarSprite(ScaledResolution size, int x, int y, int textureY,
                                                 int width, int height, Runnable reference) {
        var preview = active;
        if (preview == null || !preview.frameStarted) return;

        preview.submitHudSprite(preview.terrain.gui.contextualBar, size, x, y, textureY, width, height, reference);
    }

    public static void submitBossBarSprite(ScaledResolution size, int x, int y, int textureY,
                                         int width, int height, Runnable reference) {
        var preview = active;
        if (preview == null || !preview.frameStarted) return;

        preview.submitHudSprite(preview.terrain.gui.bossOverlay, size, x, y, textureY, width, height, reference);
    }

    public static void submitSleepOverlay(ScaledResolution size, int color, Runnable reference) {
        var preview = active;
        if (preview == null || !preview.frameStarted) return;

        preview.terrain.gui.sleepOverlay = new VulkanGuiRenderer.Blit(VulkanGuiRenderer.Pipeline.TRANSLUCENT_FILL,
                VulkanGuiRenderer.WHITE, 0.0F, 0.0F,
                (float) (size.getScaledWidth() / size.getScaledWidth_double()),
                (float) (size.getScaledHeight() / size.getScaledHeight_double()),
                0.0F, 0.0F, 0.0F, 0.0F,
                (color >>> 16 & 255) / 255.0F, (color >>> 8 & 255) / 255.0F, (color & 255) / 255.0F,
                (color >>> 24) / 255.0F, -1.0F);
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(reference);
        }
    }

    private void submitHudSprite(List<VulkanGuiRenderer.Blit> blits, ScaledResolution size, int x, int y, int textureY,
                                 int width, int height, Runnable reference) {
        var pipeline = glIsEnabled(GL_BLEND) ? VulkanGuiRenderer.Pipeline.TEXTURED : VulkanGuiRenderer.Pipeline.TEXTURED_OPAQUE;
        float cutoff = glIsEnabled(GL_ALPHA_TEST) ? glGetFloat(GL_ALPHA_TEST_REF) : -1.0F;
        blits.add(VulkanGuiRenderer.Blit.widget(pipeline,
                terrain.items.boundTexture(), size, x, y, 0, textureY, width, height, cutoff));
        if (comparison != null && comparison.active()) {
            comparison.drawOverlay(reference);
        }
    }

    public static void extractEntityInInventoryFollowsMouse(Runnable render) {
        extractGuiEntity(gui -> gui.screenBackground, null, render);
    }

    public static void extractSignPreview(Runnable render) {
        // The sign writes depth in front of the Done button if they overlap on a short window.
        extractGuiEntity(gui -> gui.screenContent, null, render);
    }

    public static void extractEnchantmentBook(int x, int y, int width, int height, Runnable render) {
        extractGuiEntity(gui -> gui.screenBackground, new RenderArea(x, y, width, height),
                () -> withLivingModelLayer(render));
    }

    private static void extractGuiEntity(
            Function<VulkanGuiRenderer.RenderState, List<VulkanGuiRenderer.Blit>> layer, RenderArea viewport, Runnable render) {
        var preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }
        var previous = preview.itemBatch;
        var model = new ItemFeatureRenderer.Batch(true);
        preview.itemBatch = model;
        try {
            render.run();
        } finally {
            preview.itemBatch = previous;
        }
        if (!model.isEmpty()) {
            var gui = preview.terrain.gui;
            gui.entity = model;
            gui.entityLayer = layer.apply(gui);
            gui.entityViewport = viewport;
            // The book is composed between the panel and the offer rows.
            gui.entityBlitIndex = viewport == null ? -1 : gui.entityLayer.size();
        }
    }

    public static void withHotbarItem(Runnable render) {
        withGuiItem(render, false);
    }

    public static void withScreenBackgroundItem(Runnable render) {
        withGuiItem(render, true);
    }

    private static void withGuiItem(Runnable render, boolean screenBackground) {
        var preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }
        var gui = preview.terrain.gui;
        preview.captureGuiItem(screenBackground ? gui.screenBackground : gui.hotbar, render);
    }

    private void captureGuiItem(List<VulkanGuiRenderer.Blit> layer, Runnable render) {
        var batch = new ItemFeatureRenderer.Batch();
        var previous = itemBatch;
        boolean previousGuiItem = guiItem;
        itemBatch = batch;
        guiItem = true;
        try {
            render.run();
        } finally {
            guiItem = previousGuiItem;
            itemBatch = previous;
        }
        if (layer == terrain.gui.clippedScreenContent || layer == terrain.gui.toasts) {
            var glints = batch.detachItemGlints();
            if (!batch.isEmpty()) terrain.gui.addItem(batch, layer);
            for (var glint : glints) terrain.gui.addItem(glint, layer);
        } else if (!batch.isEmpty()) {
            terrain.gui.addItem(batch, layer);
        }
    }

    public static void itemDecorations(ScaledResolution size, Runnable render) {
        var preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }
        preview.captureItemDecorations(new HudText(size, preview.terrain.gui.decorations, TextPose.IDENTITY), render);
    }

    private void captureItemDecorations(HudText capture, Runnable render) {
        var previous = itemDecorations;
        itemDecorations = capture;
        try {
            render.run();
        } finally {
            itemDecorations = previous;
        }
    }

    public static void experienceLevelText(ScaledResolution size, Runnable render) {
        var preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }
        var previous = preview.experienceLevelSize;
        preview.experienceLevelSize = size;
        try {
            render.run();
        } finally {
            preview.experienceLevelSize = previous;
        }
    }

    public static void selectedItemNameText(ScaledResolution size, Runnable render) {
        var preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }
        preview.captureHudText(size, preview.terrain.gui.selectedItemName, render);
    }

    public static void bossTitleText(ScaledResolution size, Runnable render) {
        var preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }
        preview.captureHudText(size, preview.terrain.gui.bossOverlay, render);
    }

    public static void debugOverlay(ScaledResolution size, Runnable render) {
        var preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }
        preview.captureHudText(size, preview.terrain.gui.debugOverlay, render);
    }

    public static void overlayMessageText(ScaledResolution size, Runnable render) {
        var preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }
        preview.captureHudText(size, preview.terrain.gui.overlayMessage, render);
    }

    public static void standaloneFpsText(ScaledResolution size, Runnable render) {
        var preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }
        preview.captureHudText(size, preview.terrain.gui.standaloneFps, render);
    }

    public static void extractScreenBackgroundGradient(int width, int height, int topColor, int bottomColor, Runnable render) {
        render.run();
        var preview = active;
        if (preview == null || !preview.frameStarted) return;

        var size = new ScaledResolution(Minecraft.get());
        preview.terrain.gui.screenBackground.add(VulkanGuiRenderer.Blit.backgroundGradient(size, width, height,
                topColor, bottomColor));
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(render);
        }
    }

    public static void beginTitlePanorama(Matrix4f projection) {
        var preview = active;
        if (preview == null || !preview.frameStarted) return;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var clear = stack.mallocFloat(4);
            glGetFloatv(GL_COLOR_CLEAR_VALUE, clear);
            preview.terrain.gui.panorama = new VulkanTitlePanorama.RenderState(projection, Minecraft.get().displayHeight,
                    new Vector4f(clear.get(0), clear.get(1), clear.get(2), clear.get(3)));
        }
    }

    public static void extractTitlePanoramaFace(int face, int opacity) {
        var preview = active;
        if (preview == null || !preview.frameStarted) return;

        var panorama = preview.terrain.gui.panorama;
        if (panorama.images[face] == null) panorama.images[face] = preview.terrain.items.boundTexture();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var matrix = stack.mallocFloat(16);
            glGetFloatv(GL_MODELVIEW_MATRIX, matrix);
            panorama.faces.add(new VulkanTitlePanorama.Face(face, opacity, new Matrix4f().set(matrix)));
        }
    }

    public static void extractTitlePanoramaBlur(int taps) {
        var preview = active;
        if (preview == null || !preview.frameStarted) return;
        var panorama = preview.terrain.gui.panorama;
        panorama.blurTaps = taps;
        panorama.blurPasses++;
    }

    public static void extractTitlePanorama(int width, int height, float uRadius, float vRadius) {
        var preview = active;
        if (preview == null || !preview.frameStarted) return;

        var size = new ScaledResolution(Minecraft.get());
        float right = (float) (width / size.getScaledWidth_double());
        float bottom = (float) (height / size.getScaledHeight_double());
        var pose = new Matrix3x2f(0, -2 * bottom, 2 * right, 0, -1, 1);
        var panorama = preview.terrain.gui.panorama;
        // Match the legacy orthographic projection's float coefficients for the 256-square blur viewport.
        panorama.blurRight = Math.fma((float) (2.0 / size.getScaledWidth_double()), width, -1.0F);
        panorama.blurBottom = Math.fma((float) (-2.0 / size.getScaledHeight_double()), height, 1.0F);
        float cutoff = glIsEnabled(GL_ALPHA_TEST) ? glGetFloat(GL_ALPHA_TEST_REF) : -1.0F;
        panorama.crop = new VulkanGuiRenderer.Blit(VulkanGuiRenderer.Pipeline.PANORAMA, null,
                0, 0, 1, 1, 0.5F + uRadius, 0.5F + vRadius, 0.5F - uRadius, 0.5F - vRadius,
                1, 1, 1, 1, cutoff).withPose(pose);
    }

    public static void extractTransformedScreenText(Runnable render) {
        extractTransformedGui(gui -> gui.screenContent, render);
    }

    public static void extractToast(Runnable render) {
        extractTransformedGui(gui -> gui.toasts, render);
    }

    private static void extractTransformedGui(
            Function<VulkanGuiRenderer.RenderState, List<VulkanGuiRenderer.Blit>> layer, Runnable render) {
        var preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }

        var size = new ScaledResolution(Minecraft.get());
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var matrix = stack.mallocFloat(16);
            glGetFloatv(GL_PROJECTION_MATRIX, matrix);
            var projection = new Matrix4f().set(matrix);
            glGetFloatv(GL_MODELVIEW_MATRIX, matrix);
            projection.mul(new Matrix4f().set(matrix));
            var pose = new Matrix3x2f(projection.m00(), projection.m01(), projection.m10(), projection.m11(),
                    projection.m30(), projection.m31());
            preview.captureHudText(new HudText(size, layer.apply(preview.terrain.gui), TextPose.IDENTITY, pose), render);
        }
    }

    public static void extractScreenContent(Runnable render) {
        extractScreenContent(1, render);
    }

    public static void extractScreenContent(float scale, Runnable render) {
        extractScreenContent(0, scale, render);
    }

    public static void extractScreenContent(float y, float scale, Runnable render) {
        var preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }
        var pose = y == 0 && scale == 1 ? TextPose.IDENTITY : new TextPose(0, y, scale);
        preview.captureHudText(new HudText(new ScaledResolution(Minecraft.get()), preview.terrain.gui.screenContent, pose), render);
    }

    public static void extractClippedScreenContent(int x, int y, float scale,
                                                    int left, int top, int right, int bottom, Runnable render) {
        var preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }
        var gui = preview.terrain.gui;
        var size = new ScaledResolution(Minecraft.get());
        int pixels = size.getScaleFactor();
        gui.screenContentClip = new VulkanGuiRenderer.Clip(
                (x + left * scale) * pixels, (y + top * scale) * pixels,
                (x + right * scale) * pixels, (y + bottom * scale) * pixels);
        preview.captureHudText(new HudText(size, gui.clippedScreenContent, new TextPose(x, y, scale)), render);
    }

    public static void submitScreenListQuad(WorldRenderer mesh, int left, int top, int right, int bottom,
                                            float minU, float minV, float maxU, float maxV,
                                            int topColor, int bottomColor, boolean textured) {
        var preview = active;
        if (preview == null || preview.hudText == null) return;
        var capture = preview.hudText;
        if (capture.blits() != preview.terrain.gui.screenContent) return;

        var image = textured ? preview.terrain.items.boundTexture() : VulkanGuiRenderer.WHITE;
        var pipeline = VulkanGuiRenderer.Pipeline.FILL;
        if (textured) {
            pipeline = preview.guiTexturePipeline(capture);
        } else if (glIsEnabled(GL_BLEND)) {
            pipeline = VulkanGuiRenderer.Pipeline.PRESERVE_ALPHA_FILL;
        }
        preview.submitScreenQuad(capture.size(), capture.blits(), pipeline, image, mesh, left, top, right, bottom,
                minU, minV, maxU, maxV, topColor, bottomColor);
    }

    public static void submitScreenBackgroundQuad(WorldRenderer mesh, int width, int height,
                                                  float minU, float topV, float maxU, float bottomV, int color) {
        var preview = active;
        if (preview == null || preview.hudText == null) return;
        var capture = preview.hudText;
        if (capture.blits() != preview.terrain.gui.screenBackground) return;

        preview.submitScreenQuad(capture.size(), capture.blits(), preview.guiTexturePipeline(capture),
                preview.terrain.items.boundTexture(), mesh, 0, 0, width, height, minU, topV, maxU, bottomV, color, color);
    }

    public static void submitLoadingBarQuad(ScaledResolution size, int left, int top, int right, int bottom, int color) {
        var preview = active;
        if (preview == null || !preview.frameStarted || left == right) return;

        var capture = new HudText(size, preview.terrain.gui.screenContent, TextPose.IDENTITY);
        preview.submitGuiFill(capture, VulkanGuiRenderer.Pipeline.FILL, left, top, right, bottom, color, -1);
    }

    public static void submitCreditsVignette(WorldRenderer mesh, int width, int height) {
        var preview = active;
        if (preview == null || !preview.frameStarted) return;

        preview.submitScreenQuad(new ScaledResolution(Minecraft.get()), preview.terrain.gui.screenContent, VulkanGuiRenderer.Pipeline.CREDITS_VIGNETTE,
                preview.terrain.items.boundTexture(), mesh, 0, 0, width, height, 0, 0, 1, 1, -1, -1);
    }

    private void submitScreenQuad(ScaledResolution size, List<VulkanGuiRenderer.Blit> layer, VulkanGuiRenderer.Pipeline pipeline,
                                  VulkanTextureBindings.Image image, WorldRenderer mesh,
                                  int left, int top, int right, int bottom,
                                  float minU, float minV, float maxU, float maxV, int topColor, int bottomColor) {
        double width = size.getScaledWidth_double();
        double height = size.getScaledHeight_double();
        float cutoff = glIsEnabled(GL_ALPHA_TEST) ? glGetFloat(GL_ALPHA_TEST_REF) : -1.0F;
        layer.add(VulkanGuiRenderer.Blit.tinted(pipeline, image,
                (float) (left / width), (float) (top / height), (float) (right / width), (float) (bottom / height),
                minU, minV, maxU, maxV, topColor, bottomColor, cutoff));
        if (comparison != null && comparison.active()) {
            comparison.drawOverlay(mesh.getVertexState().getRawBuffer(), DefaultVertexFormats.POSITION_TEX_COLOR);
        }
    }

    public static void extractLabels(int left, int top, Runnable render) {
        var preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }
        preview.captureHudText(new HudText(new ScaledResolution(Minecraft.get()), preview.terrain.gui.screenLabels,
                new TextPose(left, top, 1)), render);
    }

    public static void extractSlot(int left, int top, Runnable render) {
        var preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }
        preview.captureHudText(new HudText(new ScaledResolution(Minecraft.get()), preview.terrain.gui.screenContent,
                new TextPose(left, top, 1)), render);
    }

    public static void extractCarriedItem(int left, int top, Runnable render) {
        var preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }
        preview.captureHudText(new HudText(new ScaledResolution(Minecraft.get()), preview.terrain.gui.carriedItem,
                new TextPose(left, top, 1)), render);
    }

    public static void extractGuiItem(Runnable model, Runnable decorations) {
        extractGuiItem(model);
        extractGuiItemDecorations(decorations);
    }

    public static void extractGuiItemDecorations(Runnable decorations) {
        var preview = active;
        if (preview == null || preview.hudText == null) {
            decorations.run();
            return;
        }
        preview.captureItemDecorations(preview.hudText, decorations);
    }

    public static void extractGuiItem(Runnable model) {
        var preview = active;
        if (preview == null || preview.hudText == null) {
            model.run();
            return;
        }
        preview.captureGuiItem(preview.hudText.blits(), model);
    }

    public static void extractSlotTooltip(Runnable render) {
        extractSlotTooltip(0, 0, render);
    }

    public static void extractSlotTooltip(int left, int top, Runnable render) {
        var preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }
        preview.captureHudText(new HudText(new ScaledResolution(Minecraft.get()), preview.terrain.gui.slotTooltip,
                new TextPose(left, top, 1)), render);
    }

    public static void extractAnvilNameField(Runnable render) {
        extractContentAfterSlotTooltip(render);
    }

    public static void extractContentAfterSlotTooltip(Runnable render) {
        // Slot tooltips do not write depth. Preserve late content over the tooltip when present.
        extractScreenOverlay(gui -> gui.slotTooltip.isEmpty() ? gui.screenContent : gui.tooltip, render);
    }

    public static void extractTooltip(Runnable render) {
        extractScreenOverlay(gui -> gui.tooltip, render);
    }

    public static void extractEffectsInInventory(Runnable render) {
        extractScreenOverlay(gui -> gui.inventoryEffects, render);
    }

    private static void extractScreenOverlay(
            Function<VulkanGuiRenderer.RenderState, List<VulkanGuiRenderer.Blit>> layer, Runnable render) {
        var preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }
        preview.captureHudText(new ScaledResolution(Minecraft.get()), layer.apply(preview.terrain.gui), render);
    }

    public static void submitTooltipBackground(WorldRenderer mesh, int left, int top, int right, int bottom,
                                               int topColor, int bottomColor) {
        var preview = active;
        if (preview == null || preview.hudText == null) return;
        var layer = preview.hudText.blits();
        if (layer != preview.terrain.gui.slotTooltip && layer != preview.terrain.gui.tooltip
                && layer != preview.terrain.gui.screenContent) return;

        var size = preview.hudText.size();
        var pose = preview.hudText.pose();
        double width = size.getScaledWidth_double();
        double height = size.getScaledHeight_double();
        layer.add(VulkanGuiRenderer.Blit.gradient(pose.screenX(left, width), pose.screenY(top, height),
                pose.screenX(right, width), pose.screenY(bottom, height), topColor, bottomColor));
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(mesh.getVertexState().getRawBuffer(), DefaultVertexFormats.POSITION_COLOR);
        }
    }

    public static void submitGuiRect(WorldRenderer mesh, int left, int top, int right, int bottom, int color) {
        var preview = active;
        if (preview == null || preview.hudText == null) return;
        var layer = preview.hudText.blits();
        if (layer != preview.terrain.gui.tooltip && layer != preview.terrain.gui.screenContent
                && layer != preview.terrain.gui.clippedScreenContent && layer != preview.terrain.gui.screenLabels
                && layer != preview.terrain.gui.hotbar) return;

        float cutoff = glIsEnabled(GL_ALPHA_TEST) ? glGetFloat(GL_ALPHA_TEST_REF) : -1.0F;
        preview.submitGuiFill(preview.hudText, VulkanGuiRenderer.Pipeline.TRANSLUCENT_FILL, left, top, right, bottom, color, cutoff);
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(mesh.getVertexState().getRawBuffer(), DefaultVertexFormats.POSITION);
        }
    }

    public static void extractSlotHighlightFront(int left, int top, int x, int y, int color, Runnable reference) {
        var preview = active;
        if (preview == null || !preview.frameStarted) return;

        // The legacy back highlight is transparent. Only the front contributes a GUI element.
        var capture = new HudText(new ScaledResolution(Minecraft.get()), preview.terrain.gui.slotHighlightFront,
                new TextPose(left, top, 1));
        preview.submitGuiFill(capture, VulkanGuiRenderer.Pipeline.PRESERVE_ALPHA_FILL, x, y, x + 16, y + 16, color, -1);
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(reference);
        }
    }

    public static void submitSlotSprite(int x, int y, TextureAtlasSprite sprite, Runnable reference) {
        var preview = active;
        if (preview == null || preview.hudText == null) return;

        preview.ensureAtlas(Minecraft.get());
        preview.submitGuiTexture(preview.hudText, null, x, y, 16, 16,
                sprite.getMinU(), sprite.getMinV(), sprite.getMaxU(), sprite.getMaxV(), reference);
    }

    public static void extractScreenBackgroundWidget(Runnable render) {
        var preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }
        preview.captureHudText(new ScaledResolution(Minecraft.get()), preview.terrain.gui.screenBackground, render);
    }

    public static void titleText(ScaledResolution size, int x, int y, int scale, Runnable render) {
        var preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }
        preview.captureHudText(new HudText(size, preview.terrain.gui.title, new TextPose(x, y, scale)), render);
    }

    public static void scoreboardSidebar(ScaledResolution size, Runnable render) {
        var preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }
        preview.captureHudText(size, preview.terrain.gui.scoreboardSidebar, render);
    }

    public static void chat(ScaledResolution size, float x, float y, float scale, Runnable render) {
        var preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }
        preview.captureHudText(new HudText(size, preview.terrain.gui.chat, new TextPose(x, y, scale)), render);
    }

    public static void tabList(ScaledResolution size, Runnable render) {
        var preview = active;
        if (preview == null || !preview.frameStarted) {
            render.run();
            return;
        }
        preview.captureHudText(size, preview.terrain.gui.tabList, render);
    }

    public static void submitGuiTexture(float x, float y, int width, int height,
                                        float minU, float minV, float maxU, float maxV, Runnable reference) {
        var preview = active;
        if (preview == null || preview.hudText == null) return;

        preview.submitGuiTexture(preview.hudText, x, y, width, height, minU, minV, maxU, maxV, reference);
    }

    public static void submitScreenBackgroundSprite(int x, int y, int textureX, int textureY,
                                                    int width, int height, Runnable reference) {
        var preview = active;
        if (preview == null || !preview.frameStarted) return;

        var capture = new HudText(new ScaledResolution(Minecraft.get()), preview.terrain.gui.screenBackground,
                TextPose.IDENTITY);
        preview.submitGuiTexture(capture, x, y, width, height, textureX / 256.0F, textureY / 256.0F,
                (textureX + width) / 256.0F, (textureY + height) / 256.0F, reference);
    }

    private void submitGuiTexture(HudText capture, float x, float y, int width, int height,
                                  float minU, float minV, float maxU, float maxV, Runnable reference) {
        submitGuiTexture(capture, terrain.items.boundTexture(), x, y, width, height, minU, minV, maxU, maxV, reference);
    }

    private void submitGuiTexture(HudText capture, VulkanTextureBindings.Image image, float x, float y, int width, int height,
                                  float minU, float minV, float maxU, float maxV, Runnable reference) {
        var pose = capture.pose();
        var affinePose = capture.affinePose();
        double screenWidth = affinePose == null ? capture.size().getScaledWidth_double() : 1;
        double screenHeight = affinePose == null ? capture.size().getScaledHeight_double() : 1;
        var pipeline = guiTexturePipeline(capture);
        float cutoff = glIsEnabled(GL_ALPHA_TEST) ? glGetFloat(GL_ALPHA_TEST_REF) : -1.0F;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer color = stack.mallocFloat(4);
            glGetFloatv(GL_CURRENT_COLOR, color);
            float light = spectatorHotbarLight(capture);
            capture.blits().add(new VulkanGuiRenderer.Blit(pipeline, image,
                    pose.screenX(x, screenWidth), pose.screenY(y, screenHeight),
                    pose.screenX(x + width, screenWidth), pose.screenY(y + height, screenHeight),
                    minU, minV, maxU, maxV, litGuiChannel(color.get(0), light), litGuiChannel(color.get(1), light),
                    litGuiChannel(color.get(2), light), color.get(3), cutoff).withPose(affinePose));
        }
        if (comparison != null && comparison.active()) {
            comparison.drawOverlay(reference);
        }
    }

    public static void submitHudFill(float left, float top, float right, float bottom, int color, Runnable reference) {
        var preview = active;
        if (preview == null || preview.hudText == null) return;

        float cutoff = glIsEnabled(GL_ALPHA_TEST) ? glGetFloat(GL_ALPHA_TEST_REF) : -1.0F;
        preview.submitGuiFill(preview.hudText, VulkanGuiRenderer.Pipeline.TRANSLUCENT_FILL, left, top, right, bottom, color, cutoff);
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(reference);
        }
    }

    public static void submitTextHighlight(int left, int top, int right, int bottom, WorldRenderer mesh) {
        var preview = active;
        if (preview == null || preview.hudText == null) return;

        // The legacy blue OR_REVERSE inverts red and green and sets blue to full intensity.
        preview.submitGuiFill(preview.hudText, VulkanGuiRenderer.Pipeline.INVERT, left, top, right, bottom, 0xFFFFFFFF, -1);
        preview.submitGuiFill(preview.hudText, VulkanGuiRenderer.Pipeline.TEXT_HIGHLIGHT, left, top, right, bottom, 0xFF0000FF, -1);
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(mesh.getVertexState().getRawBuffer(), DefaultVertexFormats.POSITION);
        }
    }

    private void submitGuiFill(HudText capture, VulkanGuiRenderer.Pipeline pipeline,
                                      float left, float top, float right, float bottom, int color, float cutoff) {
        var size = capture.size();
        var pose = capture.pose();
        double screenWidth = size.getScaledWidth_double();
        double screenHeight = size.getScaledHeight_double();
        float light = spectatorHotbarLight(capture);
        capture.blits().add(new VulkanGuiRenderer.Blit(pipeline, VulkanGuiRenderer.WHITE,
                pose.screenX(Math.min(left, right), screenWidth), pose.screenY(Math.min(top, bottom), screenHeight),
                pose.screenX(Math.max(left, right), screenWidth), pose.screenY(Math.max(top, bottom), screenHeight),
                0, 0, 0, 0, litGuiChannel((color >>> 16 & 255) / 255.0F, light),
                litGuiChannel((color >>> 8 & 255) / 255.0F, light), litGuiChannel((color & 255) / 255.0F, light),
                (color >>> 24) / 255.0F, cutoff));
    }

    private void captureHudText(ScaledResolution size, List<VulkanGuiRenderer.Blit> blits, Runnable render) {
        captureHudText(new HudText(size, blits, TextPose.IDENTITY), render);
    }

    private void captureHudText(HudText capture, Runnable render) {
        var previous = hudText;
        hudText = capture;
        try {
            render.run();
        } finally {
            hudText = previous;
        }
    }

    private VulkanGuiRenderer.Blit guiGlyph(int[] vertices, ScaledResolution size, TextPose pose) {
        var affinePose = hudText == null ? null : hudText.affinePose();
        double screenWidth = affinePose == null ? size.getScaledWidth_double() : 1;
        double screenHeight = affinePose == null ? size.getScaledHeight_double() : 1;
        var pipeline = guiTexturePipeline(hudText);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer color = stack.mallocFloat(4);
            glGetFloatv(GL_CURRENT_COLOR, color);
            float light = spectatorHotbarLight(hudText);
            return new VulkanGuiRenderer.Blit(pipeline, terrain.items.boundTexture(),
                    pose.vertexX(vertices[0], screenWidth), pose.vertexY(vertices[1], screenHeight),
                    pose.vertexX(vertices[10], screenWidth), pose.vertexY(vertices[6], screenHeight),
                    Float.intBitsToFloat(vertices[3]), Float.intBitsToFloat(vertices[4]),
                    Float.intBitsToFloat(vertices[13]), Float.intBitsToFloat(vertices[9]),
                    litGuiChannel(color.get(0), light), litGuiChannel(color.get(1), light), litGuiChannel(color.get(2), light),
                    color.get(3), glGetFloat(GL_ALPHA_TEST_REF),
                    pose.vertexX(vertices[5], screenWidth), pose.vertexX(vertices[15], screenWidth), true, color.get(3))
                    .withPose(affinePose);
        }
    }

    private VulkanGuiRenderer.Blit guiTextLine(int[] vertices, ScaledResolution size, TextPose pose) {
        var affinePose = hudText.affinePose();
        double screenWidth = affinePose == null ? size.getScaledWidth_double() : 1;
        double screenHeight = affinePose == null ? size.getScaledHeight_double() : 1;
        var pipeline = guiTexturePipeline(hudText);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer color = stack.mallocFloat(4);
            glGetFloatv(GL_CURRENT_COLOR, color);
            float light = spectatorHotbarLight(hudText);
            return new VulkanGuiRenderer.Blit(pipeline, VulkanGuiRenderer.WHITE,
                    pose.vertexX(vertices[0], screenWidth), pose.vertexY(vertices[7], screenHeight),
                    pose.vertexX(vertices[3], screenWidth), pose.vertexY(vertices[1], screenHeight),
                    0, 0, 0, 0, litGuiChannel(color.get(0), light), litGuiChannel(color.get(1), light), litGuiChannel(color.get(2), light),
                    color.get(3), glGetFloat(GL_ALPHA_TEST_REF))
                    .withPose(affinePose);
        }
    }

    private float spectatorHotbarLight(HudText capture) {
        if (capture == null || capture.blits() != terrain.gui.hotbar || !glIsEnabled(GL_LIGHTING)) return 1.0F;

        // The spectator slots use the current normal under the HUD's translation-only model-view.
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer values = stack.mallocFloat(4);
            glGetFloatv(GL_CURRENT_NORMAL, values);
            var normal = new Vector3f(values.get(0), values.get(1), values.get(2));
            glGetLightfv(GL_LIGHT0, GL_POSITION, values);
            float first = Math.max(0, normal.dot(values.get(0), values.get(1), values.get(2)));
            glGetLightfv(GL_LIGHT1, GL_POSITION, values);
            float second = Math.max(0, normal.dot(values.get(0), values.get(1), values.get(2)));
            return 0.4F + 0.6F * first + 0.6F * second;
        }
    }

    private static float litGuiChannel(float channel, float light) {
        return Math.min(1.0F, channel * light);
    }

    private VulkanGuiRenderer.Pipeline guiTexturePipeline(HudText capture) {
        boolean blend = glIsEnabled(GL_BLEND);
        if (capture != null && capture.blits() == terrain.gui.inventoryEffects) {
            return blend ? VulkanGuiRenderer.Pipeline.INVENTORY_EFFECT : VulkanGuiRenderer.Pipeline.INVENTORY_EFFECT_OPAQUE;
        }
        return blend ? VulkanGuiRenderer.Pipeline.TEXTURED : VulkanGuiRenderer.Pipeline.TEXTURED_OPAQUE;
    }

    public static void submitItemBar(WorldRenderer mesh, int x, int y, int width, int height, int red, int green, int blue) {
        var preview = active;
        if (preview == null || preview.itemDecorations == null) return;
        var capture = preview.itemDecorations;
        if (width > 0 || (width < 0 && !glIsEnabled(GL_CULL_FACE))) {
            double screenWidth = capture.size().getScaledWidth_double();
            double screenHeight = capture.size().getScaledHeight_double();
            var pose = capture.pose();
            capture.blits().add(new VulkanGuiRenderer.Blit(VulkanGuiRenderer.Pipeline.FILL, VulkanGuiRenderer.WHITE,
                    pose.screenX(Math.min(x, x + width), screenWidth), pose.screenY(y, screenHeight),
                    pose.screenX(Math.max(x, x + width), screenWidth), pose.screenY(y + height, screenHeight),
                    0, 0, 0, 0, (red & 255) / 255.0F, (green & 255) / 255.0F, (blue & 255) / 255.0F, 1, -1));
        }
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(mesh.getVertexState().getRawBuffer(), DefaultVertexFormats.POSITION_COLOR);
        }
    }

    private static void submitGuiBlit(VulkanGuiRenderer.Pipeline pipeline, ScaledResolution size,
                                      float red, float greenBlue, float alpha, TextureAtlasSprite sprite, WorldRenderer mesh) {
        var preview = active;
        if (preview == null || !preview.frameStarted) return;

        if (sprite != null) preview.ensureAtlas(Minecraft.get());
        float cutoff = glIsEnabled(GL_ALPHA_TEST) ? glGetFloat(GL_ALPHA_TEST_REF) : -1.0F;
        preview.terrain.gui.blits.add(new VulkanGuiRenderer.Blit(pipeline,
                sprite == null ? preview.terrain.items.boundTexture() : null,
                0.0F, 0.0F,
                (float) (size.getScaledWidth() / size.getScaledWidth_double()),
                (float) (size.getScaledHeight() / size.getScaledHeight_double()),
                sprite == null ? 0.0F : sprite.getMinU(), sprite == null ? 0.0F : sprite.getMinV(),
                sprite == null ? 1.0F : sprite.getMaxU(), sprite == null ? 1.0F : sprite.getMaxV(),
                Math.clamp(red, 0.0F, 1.0F), Math.clamp(greenBlue, 0.0F, 1.0F), Math.clamp(greenBlue, 0.0F, 1.0F),
                Math.clamp(alpha, 0.0F, 1.0F), cutoff));
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(mesh.getVertexState().getRawBuffer(), DefaultVertexFormats.POSITION_TEX);
        }
    }

    public static void submitFootprint(WorldRenderer mesh) {
        VulkanTerrainPreview preview = active;
        if (preview == null || preview.itemBatch != preview.terrain.items.litParticles || mesh.getVertexCount() == 0) return;
        preview.ensureAtlas(Minecraft.get());
        int[] vertices = mesh.getVertexState().getRawBuffer();
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(vertices, mesh.getVertexFormat());
        }
        preview.terrain.items.submitFootprint(preview.itemBatch, vertices);
    }

    public static void submitExplosion(WorldRenderer mesh) {
        VulkanTerrainPreview preview = active;
        if (preview == null || preview.itemBatch != preview.terrain.items.litParticles || mesh.getVertexCount() == 0) return;
        preview.ensureAtlas(Minecraft.get());
        int[] vertices = mesh.getVertexState().getRawBuffer();
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(vertices, mesh.getVertexFormat());
        }
        preview.terrain.items.submitExplosion(preview.itemBatch, vertices);
    }

    public static void submitExperienceOrb(WorldRenderer mesh) {
        VulkanTerrainPreview preview = active;
        if (preview == null || preview.itemBatch == null || mesh.getVertexCount() == 0) return;
        preview.ensureAtlas(Minecraft.get());
        int[] vertices = mesh.getVertexState().getRawBuffer();
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(vertices, DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL);
        }
        preview.terrain.items.submitOrb(preview.itemBatch, vertices);
    }

    public static void submitArrow(WorldRenderer mesh) {
        submitPositionTex(mesh, false);
    }

    public static void submitOpaqueEntityGeometry(WorldRenderer mesh) {
        VulkanTerrainPreview preview = active;
        if (preview == null || preview.itemBatch == null || mesh.getVertexCount() == 0) return;
        preview.ensureAtlas(Minecraft.get());
        int[] vertices = mesh.getVertexState().getRawBuffer();
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(vertices, DefaultVertexFormats.POSITION_TEX_NORMAL);
        }
        preview.terrain.items.submitOpaqueEntityGeometry(preview.itemBatch, vertices);
    }

    public static void submitFishingLine(WorldRenderer mesh) {
        VulkanTerrainPreview preview = active;
        if (preview == null || preview.itemBatch == null || mesh.getVertexCount() < 2) return;
        preview.ensureAtlas(Minecraft.get());
        int[] vertices = mesh.getVertexState().getRawBuffer();
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(vertices, DefaultVertexFormats.POSITION_COLOR, mesh.getDrawMode());
        }
        preview.terrain.items.submitFishingLine(preview.itemBatch, vertices);
    }

    public static GizmoLines collectGizmoLines(boolean outline) {
        VulkanTerrainPreview preview = active;
        return preview == null || preview.itemBatch == null ? null : new GizmoLines(preview, outline);
    }

    public static void drawDebugCrosshair(Consumer<Consumer<WorldRenderer>> draw) {
        VulkanTerrainPreview preview = active;
        if (preview == null || !preview.frameStarted) {
            draw.accept(null);
            return;
        }
        List<GizmoLineMesh> meshes = new ArrayList<>();
        draw.accept(mesh -> meshes.add(new GizmoLineMesh(mesh.getVertexState().getRawBuffer(), mesh.getDrawMode())));
        preview.ensureAtlas(Minecraft.get());
        preview.terrain.items.submitDebugCrosshair(meshes);
        if (preview.comparison != null && preview.comparison.active()) {
            for (GizmoLineMesh mesh : meshes) {
                preview.comparison.drawOverlay(mesh.vertices(), DefaultVertexFormats.POSITION_COLOR, mesh.mode());
            }
        }
    }

    /** Ordered line primitives for one debug entity, with the legacy draw state still active. */
    public static final class GizmoLines implements Consumer<WorldRenderer> {
        private final VulkanTerrainPreview preview;
        private final boolean outline;
        private final List<GizmoLineMesh> meshes = new ArrayList<>();

        private GizmoLines(VulkanTerrainPreview preview, boolean outline) {
            this.preview = preview;
            this.outline = outline;
        }

        @Override
        public void accept(WorldRenderer mesh) {
            meshes.add(new GizmoLineMesh(mesh.getVertexState().getRawBuffer(), mesh.getDrawMode()));
        }

        public void submit() {
            preview.ensureAtlas(Minecraft.get());
            var items = preview.terrain.items;
            items.submitGizmoLines(outline ? items.entityOutlines : preview.itemBatch, meshes);
            if (!outline && preview.comparison != null && preview.comparison.active()) {
                for (GizmoLineMesh mesh : meshes) {
                    preview.comparison.drawOverlay(mesh.vertices(), DefaultVertexFormats.POSITION_COLOR, mesh.mode());
                }
            }
        }
    }

    record GizmoLineMesh(int[] vertices, int mode) {
        int segmentCount() {
            return mode == GL_LINE_STRIP ? vertices.length / 4 - 1 : vertices.length / 8;
        }
    }

    public static void submitLeash(WorldRenderer mesh) {
        VulkanTerrainPreview preview = active;
        if (preview == null || preview.itemBatch == null || mesh.getVertexCount() < 3) return;
        preview.ensureAtlas(Minecraft.get());
        int[] vertices = mesh.getVertexState().getRawBuffer();
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(vertices, DefaultVertexFormats.POSITION_COLOR, GL_TRIANGLE_STRIP);
        }
        preview.terrain.items.submitLeash(preview.itemBatch, vertices);
    }

    public static LightningGeometry beginLightning(int segments) {
        VulkanTerrainPreview preview = active;
        if (preview == null || preview.itemBatch == null) return null;
        preview.ensureAtlas(Minecraft.get());
        return new LightningGeometry(preview, segments);
    }

    public static final class LightningGeometry {
        private static final int STRIP_WORDS = 10 * 4; // Five pairs of position-color vertices.
        private final VulkanTerrainPreview preview;
        private final int[] strips;
        private int offset;

        private LightningGeometry(VulkanTerrainPreview preview, int segments) {
            this.preview = preview;
            strips = new int[segments * STRIP_WORDS];
        }

        public void addSegment(WorldRenderer mesh) {
            int[] vertices = mesh.getVertexState().getRawBuffer();
            if (preview.comparison != null && preview.comparison.active()) {
                preview.comparison.drawOverlay(vertices, DefaultVertexFormats.POSITION_COLOR, GL_TRIANGLE_STRIP);
            }
            System.arraycopy(vertices, 0, strips, offset, STRIP_WORDS);
            offset += STRIP_WORDS;
        }

        public void submit() {
            preview.terrain.items.submitLightning(preview.itemBatch, strips, STRIP_WORDS);
        }
    }

    public static void submitEntityFire(WorldRenderer mesh) {
        submitPositionTex(mesh, true);
    }

    private static void submitPositionTex(WorldRenderer mesh, boolean flame) {
        VulkanTerrainPreview preview = active;
        if (preview == null || preview.itemBatch == null || mesh.getVertexCount() == 0) return;
        preview.ensureAtlas(Minecraft.get());
        int[] vertices = mesh.getVertexState().getRawBuffer();
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(vertices, DefaultVertexFormats.POSITION_TEX);
        }
        if (flame) {
            preview.terrain.items.submitFire(preview.itemBatch, vertices);
        } else {
            preview.terrain.items.submitArrow(preview.itemBatch, vertices);
        }
    }

    public static void submitDragonEffect(WorldRenderer mesh, boolean beam) {
        VulkanTerrainPreview preview = active;
        if (preview == null || preview.itemBatch == null || mesh.getVertexCount() == 0) return;
        preview.ensureAtlas(Minecraft.get());
        int[] vertices = mesh.getVertexState().getRawBuffer();
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(vertices, mesh.getVertexFormat(), mesh.getDrawMode());
        }
        preview.terrain.items.submitDragonEffect(preview.itemBatch, vertices, beam);
    }

    public static void submitGuardianBeam(WorldRenderer mesh) {
        VulkanTerrainPreview preview = active;
        if (preview == null || preview.itemBatch == null || mesh.getVertexCount() == 0) return;
        preview.ensureAtlas(Minecraft.get());
        int[] vertices = mesh.getVertexState().getRawBuffer();
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(vertices, DefaultVertexFormats.POSITION_TEX_COLOR);
        }
        preview.terrain.items.submitGuardianBeam(preview.itemBatch, vertices);
    }

    public static void submitBeaconBeam(WorldRenderer mesh, boolean glow) {
        VulkanTerrainPreview preview = active;
        if (preview == null || preview.itemBatch == null || mesh.getVertexCount() == 0) return;
        preview.ensureAtlas(Minecraft.get());
        int[] vertices = mesh.getVertexState().getRawBuffer();
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(vertices, DefaultVertexFormats.POSITION_TEX_COLOR);
        }
        preview.terrain.items.submitBeaconBeam(preview.itemBatch, vertices, glow);
    }

    public static void submitMovingBlock(WorldRenderer mesh) {
        VulkanTerrainPreview preview = active;
        if (preview == null || preview.itemBatch == null || mesh.getVertexCount() == 0) return;
        preview.ensureAtlas(Minecraft.get());
        int[] vertices = mesh.getVertexState().getRawBuffer();
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(vertices, DefaultVertexFormats.BLOCK);
        }
        preview.terrain.items.submitMovingBlock(preview.itemBatch, vertices);
    }

    public static void submitEndPortal(WorldRenderer mesh, boolean additive) {
        VulkanTerrainPreview preview = active;
        if (preview == null || preview.itemBatch == null || mesh.getVertexCount() == 0) return;
        preview.ensureAtlas(Minecraft.get());
        int[] vertices = mesh.getVertexState().getRawBuffer();
        preview.terrain.items.submitEndPortal(preview.itemBatch, vertices, additive);
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(vertices, DefaultVertexFormats.POSITION_COLOR);
        }
    }

    public static void submitEntityShadow(WorldRenderer mesh) {
        VulkanTerrainPreview preview = active;
        if (preview == null || preview.itemBatch == null || mesh.getVertexCount() == 0) return;
        preview.ensureAtlas(Minecraft.get());
        int[] vertices = mesh.getVertexState().getRawBuffer();
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(vertices, DefaultVertexFormats.POSITION_TEX_COLOR);
        }
        preview.terrain.items.submitShadow(preview.itemBatch, vertices);
    }

    public static void submitMap(WorldRenderer mesh) {
        VulkanTerrainPreview preview = active;
        if (!capturingTransformedItems()) return;
        preview.ensureAtlas(Minecraft.get());
        int[] vertices = mesh.getVertexState().getRawBuffer();
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(vertices, DefaultVertexFormats.POSITION_TEX);
        }
        preview.terrain.items.submitMap(preview.itemBatch, vertices);
    }

    public static void submitScreenEffect(WorldRenderer mesh, ScreenEffect effect) {
        VulkanTerrainPreview preview = active;
        if (preview == null || !preview.frameStarted) return;
        preview.ensureAtlas(Minecraft.get());
        int[] vertices = mesh.getVertexState().getRawBuffer();
        preview.terrain.items.submitScreenEffect(vertices, effect);
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(vertices, DefaultVertexFormats.POSITION_TEX);
        }
    }

    public static void submitItemModel(WorldRenderer mesh, boolean glint) {
        VulkanTerrainPreview preview = active;
        if (preview == null || preview.itemBatch == null || mesh.getVertexCount() == 0) return;
        preview.ensureAtlas(Minecraft.get());
        int[] vertices = mesh.getVertexState().getRawBuffer();
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(vertices, DefaultVertexFormats.ITEM);
        }
        if (!glint && preview.framedItem != null && preview.framedItem.getItem() == Items.COMPASS
                && Minecraft.get().getTextureMapBlocks().getAtlasSprite(TextureCompass.locationSprite) instanceof TextureCompass compass
                && compass.getFrameCount() > 0) {
            preview.terrain.items.submitFramedCompass(preview.itemBatch, vertices, compass);
        } else {
            preview.terrain.items.submitTransformedItem(preview.itemBatch, vertices, glint, preview.guiItem);
        }
    }

    public static void submitThrownItem(WorldRenderer mesh) {
        submitThrownItem(mesh, false);
    }

    public static void submitThrownItem(WorldRenderer mesh, boolean glint) {
        VulkanTerrainPreview preview = active;
        if (preview == null || preview.itemBatch == null || mesh.getVertexCount() == 0) return;
        preview.ensureAtlas(Minecraft.get());
        int[] vertices = mesh.getVertexState().getRawBuffer();
        var format = mesh.getVertexFormat();
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(vertices, format);
        }
        preview.terrain.items.submitThrownItem(preview.itemBatch, vertices, format.equals(DefaultVertexFormats.ITEM), glint);
    }

    public static void withBlockModel(Runnable render) {
        VulkanTerrainPreview preview = active;
        if (preview == null || preview.itemBatch == null) {
            render.run();
            return;
        }
        boolean previous = preview.blockModel;
        preview.blockModel = true;
        try {
            render.run();
        } finally {
            preview.blockModel = previous;
        }
    }

    public static void submitBlockModel(WorldRenderer mesh) {
        VulkanTerrainPreview preview = active;
        if (preview == null || !preview.blockModel) return;
        preview.ensureAtlas(Minecraft.get());
        int[] vertices = mesh.getVertexState().getRawBuffer();
        preview.terrain.items.submitBlockModel(preview.itemBatch, vertices.clone());
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(vertices, DefaultVertexFormats.ITEM);
        }
    }

    public static void submitParticles(boolean blockAtlas, boolean depthWrite, WorldRenderer mesh) {
        VulkanTerrainPreview preview = active;
        if (preview == null || !preview.frameStarted || mesh.getVertexCount() == 0) return;
        preview.ensureAtlas(Minecraft.get());
        int[] vertices = mesh.getVertexState().getRawBuffer();
        preview.terrain.particles.add(blockAtlas, depthWrite, vertices);
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(vertices, DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP);
        }
    }

    public static void worldBorder(WorldRenderer mesh) {
        VulkanTerrainPreview preview = active;
        if (preview == null || !preview.frameStarted || mesh.getVertexCount() == 0) return;
        int[] vertices = mesh.getVertexState().getRawBuffer();
        preview.terrain.border.capture(vertices);
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawOverlay(vertices, DefaultVertexFormats.POSITION_TEX);
        }
    }

    public static void precipitation(int texture, WorldRenderer mesh) {
        VulkanTerrainPreview preview = active;
        if (preview == null || !preview.frameStarted || mesh.getVertexCount() == 0) return;
        int[] vertices = mesh.getVertexState().getRawBuffer();
        preview.terrain.weather.add(texture, vertices);
        if (preview.comparison != null && preview.comparison.active()) preview.comparison.drawOverlay(vertices, DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP);
    }

    public static void beginClouds(boolean afterTerrain) {
        if (active != null) active.terrain.clouds.afterTerrain = afterTerrain;
    }

    public static void clouds(byte[] vertices, boolean fancy, int colorPass, Runnable reference) {
        VulkanTerrainPreview preview = active;
        if (preview == null || !preview.frameStarted) return;
        if (colorPass >= 0) preview.terrain.clouds.capture(vertices, fancy, colorPass);
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.drawClouds(reference, preview.terrain.clouds.afterTerrain);
        }
    }

    public static void stars(byte[] positions, float brightness, Runnable drawReference) {
        if (active == null || !active.frameStarted) return;
        active.terrain.stars = VulkanSkyBackground.captureStars(positions, brightness);
        replaySky(drawReference);
    }

    public static void captureCelestialBody(boolean sun, ByteBuffer vertices) {
        if (active != null && active.frameStarted) {
            (sun ? active.terrain.sun : active.terrain.moon).capture(vertices);
        }
    }

    public static void captureTwilight(ByteBuffer vertices) {
        if (active != null && active.frameStarted) active.terrain.twilight = VulkanSkyBackground.captureTwilight(vertices);
    }

    public static void replaySky(Runnable drawReference) {
        if (active != null && active.frameStarted && active.comparison != null && active.comparison.active()) {
            active.comparison.drawSky(drawReference);
        }
    }

    static void drawLayer(Minecraft mc, double x, double y, double z, RenderLayer layer, List<RenderChunk> sections,
                          TerrainDrawSubmitter reference) {
        VulkanTerrainPreview preview = active;
        if (preview == null || !preview.windowActive) return;
        if (preview.frame == null) {
            preview.frame = preview.extract(mc, x, y, z);
        }
        int filter = glGetTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER);
        boolean mipmapped = filter != GL_NEAREST && filter != GL_LINEAR;
        for (RenderChunk chunk : sections) preview.frame.add(chunk, layer, mipmapped);
        if (preview.comparison != null && preview.comparison.active()) {
            preview.comparison.draw(reference, layer, sections);
        }
    }

    private void ensureAtlas(Minecraft mc) {
        if (atlasDirty) {
            terrain.setAtlas(captureAtlas(mc.getTextureMapBlocks()));
            atlasDirty = false;
        }
    }

    private Extraction extract(Minecraft mc, double x, double y, double z) {
        ensureAtlas(mc);
        return new Extraction(this, x, y, z, mc.entityRenderer.copyTerrainLightmap(), captureFog(mc),
                Config.isRenderRegions());
    }

    private static VulkanTerrainScene.Fog captureFog(Minecraft mc) {
        var renderer = mc.entityRenderer;
        int mode = 0;
        if (glIsEnabled(GL_FOG) && !(renderer.fogStandard && Config.isFogOff())) {
            mode = switch (glGetInteger(GL_FOG_MODE)) {
                case GL_LINEAR -> 1;
                case GL_EXP -> 2;
                case GL_EXP2 -> 3;
                default -> 0;
            };
        }
        return new VulkanTerrainScene.Fog(renderer.fogColorRed, renderer.fogColorGreen, renderer.fogColorBlue,
                mode, glGetFloat(GL_FOG_START), glGetFloat(GL_FOG_END), glGetFloat(GL_FOG_DENSITY));
    }

    private static VulkanTerrainScene.Atlas captureAtlas(TextureMap texture) {
        int activeUnit = glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        int previous = glGetInteger(GL_TEXTURE_BINDING_2D);
        List<ByteBuffer> levels = new ArrayList<>();
        try {
            GlStateManager.bindTexture(texture.getGlTextureId());
            int width = glGetTexLevelParameteri(GL_TEXTURE_2D, 0, GL_TEXTURE_WIDTH);
            int height = glGetTexLevelParameteri(GL_TEXTURE_2D, 0, GL_TEXTURE_HEIGHT);
            if (width <= 0 || height <= 0) {
                throw new IllegalStateException("Block atlas has not been loaded");
            }
            int maximumLevels = 32 - Integer.numberOfLeadingZeros(Math.max(width, height));
            for (int level = 0; level < maximumLevels; level++) {
                int w = glGetTexLevelParameteri(GL_TEXTURE_2D, level, GL_TEXTURE_WIDTH);
                int h = glGetTexLevelParameteri(GL_TEXTURE_2D, level, GL_TEXTURE_HEIGHT);
                if (w == 0 || h == 0) {
                    break;
                }
                ByteBuffer pixels = memAlloc(Math.multiplyExact(Math.multiplyExact(w, h), 4));
                levels.add(pixels);
                glGetTexImage(GL_TEXTURE_2D, level, GL_RGBA, GL_UNSIGNED_BYTE, pixels);
            }
            return new VulkanTerrainScene.Atlas(width, height, levels.toArray(ByteBuffer[]::new),
                    OpenGlMipmapFilter.measure(width, height, levels.size()));
        } catch (RuntimeException | Error e) {
            levels.forEach(pixels -> memFree(pixels));
            throw e;
        } finally {
            GlStateManager.bindTexture(previous);
            GlStateManager.setActiveTexture(activeUnit);
        }
    }

    public static void present() {
        VulkanTerrainPreview preview = active;
        if (preview == null) {
            return;
        }
        if (glfwWindowShouldClose(preview.window)) {
            manuallyClosed = true;
            shutdown();
            return;
        }
        if (!preview.frameStarted) return;
        preview.frameStarted = false;
        VulkanTerrainScene.Frame frame = preview.frame == null ? null : preview.frame.finish();
        preview.frame = null;
        var compare = preview.comparison;
        var capture = compare != null && compare.active()
                ? new VulkanPresenter.FrameCapture(preview.sourceWidth, preview.sourceHeight, compare::compare) : null;
        int screenFramebuffer = preview.screenFramebuffer;
        if (screenFramebuffer >= 0) {
            capture = new VulkanPresenter.FrameCapture(preview.sourceWidth, preview.sourceHeight,
                    image -> compare.compareScreen(image, screenFramebuffer));
        }
        int[] itemLightmap = frame == null && !preview.terrain.items.isEmpty()
                ? Minecraft.get().entityRenderer.copyTerrainLightmap() : null;
        preview.terrain.setFrame(frame, itemLightmap);
        var retainedColor = preview.terrain.gui.panorama != null && OpenGlHelper.isFramebufferEnabled()
                ? Minecraft.get().getFramebuffer().getLastClearColor() : null;
        try {
            if (preview.presenter.present(preview.clearRed, preview.clearGreen, preview.clearBlue,
                    preview.presentationWidth, preview.presentationHeight, capture, preview.auxiliaryFramebuffer, retainedColor)) {
                preview.frames++;
                preview.drawCalls += preview.terrain.drawCalls();
            }
        } finally {
            if (compare != null) compare.end();
            preview.terrain.setFrame(null, null);
        }
    }

    public static void shutdown() {
        VulkanTerrainPreview preview = active;
        active = null;
        if (preview != null) {
            preview.close();
        }
    }

    @Override
    public void close() {
        try {
            if (comparison != null) comparison.close();
            presenter.close();
        } finally {
            glfwDestroyWindow(window);
            LOGGER.info("Vulkan terrain preview presented {} frames and {} terrain draws with {} validation errors",
                    frames, drawCalls, presenter.validationErrors());
        }
    }

    private static final class Extraction {
        private final VulkanTerrainPreview preview;
        private final double x;
        private final double y;
        private final double z;

        private final int[] lightmap;
        private final VulkanTerrainScene.Fog fog;
        private final boolean renderRegions;
        private final List<VulkanTerrainScene.Draw> opaque = new ArrayList<>();
        private final List<VulkanTerrainScene.Draw> translucent = new ArrayList<>();

        private Extraction(VulkanTerrainPreview preview, double x, double y, double z,
                           int[] lightmap, VulkanTerrainScene.Fog fog, boolean renderRegions) {
            this.preview = preview;
            this.x = x;
            this.y = y;
            this.z = z;

            this.lightmap = lightmap;
            this.fog = fog;
            this.renderRegions = renderRegions;
        }

        void add(RenderChunk chunk, RenderLayer layer, boolean mipmapped) {
            // The shared submission selects visible layers. Each GL layer starts using its
            // uploaded vertices immediately, even while other layers of the section are rebuilding.
            VulkanTerrainMeshes.Slice[] layers = preview.sections.get(chunk);
            VulkanTerrainMeshes.Slice mesh = layers == null ? null : layers[layer.ordinal()];
            if (mesh == null) return;
            BlockPos origin = chunk.getPosition();
            float offsetX = (float) ((renderRegions ? chunk.regionX : origin.getX()) - x);
            float offsetY = (float) ((renderRegions ? 0 : origin.getY()) - y);
            float offsetZ = (float) ((renderRegions ? chunk.regionZ : origin.getZ()) - z);
            var draws = layer == RenderLayer.TRANSLUCENT ? translucent : opaque;
            Vector4f eyeZ = new Vector4f();
            Matrix4f transform = captureTransform(chunk, offsetX, offsetY, offsetZ, eyeZ);
            draws.add(new VulkanTerrainScene.Draw(mesh, transform, eyeZ, layer.ordinal(), mipmapped));
        }

        // A float-rounded translation before projection moves texture and coverage boundaries,
        // particularly for region-relative coordinates. Use the same stack operations as the draw.
        private Matrix4f captureTransform(RenderChunk chunk, float x, float y, float z, Vector4f eyeZ) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                FloatBuffer matrix = stack.mallocFloat(16);
                glPushMatrix();
                try {
                    glTranslatef(x, y, z);
                    if (!renderRegions || !OpenGlHelper.useVbo()) {
                        chunk.multModelviewMatrix();
                    }
                    glGetFloatv(GL_MODELVIEW_MATRIX, matrix);
                    eyeZ.set(matrix.get(2), matrix.get(6), matrix.get(10), matrix.get(14));
                } finally {
                    glPopMatrix();
                }
                glMatrixMode(GL_PROJECTION);
                glPushMatrix();
                try {
                    glMultMatrixf(matrix);
                    glGetFloatv(GL_PROJECTION_MATRIX, matrix);
                    return new Matrix4f().set(matrix);
                } finally {
                    glPopMatrix();
                    glMatrixMode(GL_MODELVIEW);
                }
            }
        }

        VulkanTerrainScene.Frame finish() {
            return new VulkanTerrainScene.Frame(lightmap, fog, opaque, translucent);
        }
    }
}
