package net.minecraft.client;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.util.IProgressUpdate;
import net.minecraft.util.MinecraftError;
import net.optifine.CustomLoadingScreen;
import net.optifine.CustomLoadingScreens;
import net.radiant.render.vulkan.VulkanTerrainPreview;
import org.lwjgl.opengl.GL11;

public class LoadingScreenRenderer implements IProgressUpdate {
    private String message = "";
    private final Minecraft mc;
    private String currentlyDisplayedText = "";
    private long systemTime = Minecraft.getSystemTime();
    private boolean loadingSuccess;
    private final ScaledResolution scaledResolution;
    private final Framebuffer framebuffer;

    public LoadingScreenRenderer(Minecraft mcIn) {
        this.mc = mcIn;
        this.scaledResolution = new ScaledResolution(mcIn);
        this.framebuffer = new Framebuffer(mcIn.displayWidth, mcIn.displayHeight, false);
        this.framebuffer.setFramebufferFilter(9728);
    }

    @Override
    public void resetProgressAndMessage(String message) {
        this.loadingSuccess = false;
        this.displayString(message);
    }

    @Override
    public void displaySavingString(String message) {
        this.loadingSuccess = true;
        this.displayString(message);
    }

    private void displayString(String message) {
        this.currentlyDisplayedText = message;

        if (!this.mc.running) {
            if (!this.loadingSuccess) {
                throw new MinecraftError();
            }
        } else {
            GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.loadIdentity();

            if (OpenGlHelper.isFramebufferEnabled()) {
                int i = this.scaledResolution.getScaleFactor();
                GlStateManager.ortho(0.0D, (this.scaledResolution.getScaledWidth() * i), (this.scaledResolution.getScaledHeight() * i), 0.0D, 100.0D, 300.0D);
            } else {
                ScaledResolution scaledresolution = new ScaledResolution(this.mc);
                GlStateManager.ortho(0.0D, scaledresolution.getScaledWidth_double(), scaledresolution.getScaledHeight_double(), 0.0D, 100.0D, 300.0D);
            }

            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.loadIdentity();
            GlStateManager.translate(0.0F, 0.0F, -200.0F);
        }
    }

    @Override
    public void displayLoadingString(String message) {
        if (!this.mc.running) {
            if (!this.loadingSuccess) {
                throw new MinecraftError();
            }
        } else {
            this.systemTime = 0L;
            this.message = message;
            this.setLoadingProgress(-1);
            this.systemTime = 0L;
        }
    }

    @Override
    public void setLoadingProgress(int progress) {
        if (!this.mc.running) {
            if (!this.loadingSuccess) {
                throw new MinecraftError();
            }
        } else {
            long i = Minecraft.getSystemTime();

            if (i - this.systemTime >= 100L) {
                this.systemTime = i;
                ScaledResolution scaledresolution = new ScaledResolution(this.mc);
                int j = scaledresolution.getScaleFactor();
                int k = scaledresolution.getScaledWidth();
                int l = scaledresolution.getScaledHeight();

                if (OpenGlHelper.isFramebufferEnabled()) {
                    this.framebuffer.framebufferClear();
                } else {
                    GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
                }

                this.framebuffer.bindFramebuffer(false);
                GlStateManager.matrixMode(GL11.GL_PROJECTION);
                GlStateManager.loadIdentity();
                GlStateManager.ortho(0.0D, scaledresolution.getScaledWidth_double(), scaledresolution.getScaledHeight_double(), 0.0D, 100.0D, 300.0D);
                GlStateManager.matrixMode(GL11.GL_MODELVIEW);
                GlStateManager.loadIdentity();
                GlStateManager.translate(0.0F, 0.0F, -200.0F);

                if (!OpenGlHelper.isFramebufferEnabled()) {
                    GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
                }

                if (VulkanTerrainPreview.ENABLED) {
                    VulkanTerrainPreview.beginLoadingScreen(this.mc, this.framebuffer, k * j, l * j);
                }
                VulkanTerrainPreview.extractScreenBackgroundWidget(() -> this.drawBackground(k, l));

                if (progress >= 0) {
                    this.drawProgressBar(scaledresolution, k / 2 - 50, l / 2 + 16, progress);
                }

                GlStateManager.enableBlend();
                GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
                VulkanTerrainPreview.extractScreenContent(() -> {
                    this.drawCenteredText(this.currentlyDisplayedText, k, l / 2 - 20);
                    this.drawCenteredText(this.message, k, l / 2 + 4);
                });

                this.framebuffer.unbindFramebuffer();

                if (OpenGlHelper.isFramebufferEnabled()) {
                    this.framebuffer.framebufferRender(k * j, l * j);
                }

                if (VulkanTerrainPreview.ENABLED) VulkanTerrainPreview.present();
                this.mc.updateDisplay();

                try {
                    Thread.yield();
                } catch (Exception _) {
                }
            }
        }
    }

    private void drawBackground(int width, int height) {
        CustomLoadingScreen custom = CustomLoadingScreens.getCustomLoadingScreen();
        if (custom != null) {
            custom.drawBackground(width, height);
            return;
        }

        this.mc.getTextureManager().bindTexture(Gui.OPTIONS_BACKGROUND);
        float maxU = width / 32.0F;
        float maxV = height / 32.0F;
        Tessellator tessellator = Tessellator.get();
        WorldRenderer mesh = tessellator.getWorldRenderer();
        mesh.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        mesh.pos(0, height, 0).tex(0, maxV).color(64, 64, 64, 255).endVertex();
        mesh.pos(width, height, 0).tex(maxU, maxV).color(64, 64, 64, 255).endVertex();
        mesh.pos(width, 0, 0).tex(maxU, 0).color(64, 64, 64, 255).endVertex();
        mesh.pos(0, 0, 0).tex(0, 0).color(64, 64, 64, 255).endVertex();
        VulkanTerrainPreview.submitScreenBackgroundQuad(mesh, width, height, 0, 0, maxU, maxV, 0xFF404040);
        tessellator.draw();
    }

    private void drawProgressBar(ScaledResolution size, int left, int top, int progress) {
        Tessellator tessellator = Tessellator.get();
        WorldRenderer mesh = tessellator.getWorldRenderer();
        GlStateManager.disableTexture2D();
        mesh.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        drawBarQuad(mesh, size, left, top, 100, 128);
        drawBarQuad(mesh, size, left, top, progress, 255);
        tessellator.draw();
        GlStateManager.enableTexture2D();
    }

    private static void drawBarQuad(WorldRenderer mesh, ScaledResolution size, int left, int top, int width, int green) {
        mesh.pos(left, top, 0).color(128, green, 128, 255).endVertex();
        mesh.pos(left, top + 2, 0).color(128, green, 128, 255).endVertex();
        mesh.pos(left + width, top + 2, 0).color(128, green, 128, 255).endVertex();
        mesh.pos(left + width, top, 0).color(128, green, 128, 255).endVertex();
        VulkanTerrainPreview.submitLoadingBarQuad(size, left, top, left + width, top + 2, 0xFF800080 | (green << 8));
    }

    private void drawCenteredText(String text, int width, int y) {
        var font = this.mc.fontRendererObj;
        font.drawStringWithShadow(text, (width - font.getStringWidth(text)) / 2, y, 0xFFFFFF);
    }

    @Override
    public void setDoneWorking() {
    }
}
