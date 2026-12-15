package net.minecraft.client.gui.components;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.boss.BossStatus;
import net.radiant.render.vulkan.VulkanTerrainPreview;

public final class BossHealthOverlay extends Gui {
    private static final int BAR_WIDTH = 182;
    private static final int BAR_HEIGHT = 5;
    private static final int BAR_Y = 12;
    private static final int BACKGROUND_V = 74;
    private static final int PROGRESS_V = 79;

    private final Minecraft minecraft;

    public BossHealthOverlay(Minecraft minecraft) {
        this.minecraft = minecraft;
    }

    public void extractRenderState(ScaledResolution size) {
        String title = BossStatus.bossName;
        if (title == null || BossStatus.statusBarTime <= 0) return;

        --BossStatus.statusBarTime;
        int center = size.getScaledWidth() / 2;
        extractBar(size, center - BAR_WIDTH / 2, BossStatus.healthScale);

        FontRenderer font = minecraft.fontRendererObj;
        int x = center - font.getStringWidth(title) / 2;
        VulkanTerrainPreview.bossTitleText(size, () -> font.drawStringWithShadow(title, x, BAR_Y - 10, 0xffffff));
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        minecraft.getTextureManager().bindTexture(ICONS);
    }

    private void extractBar(ScaledResolution size, int x, float health) {
        // The legacy background blends twice, including with translucent resource-pack sprites.
        extractSprite(size, x, BACKGROUND_V, BAR_WIDTH);
        extractSprite(size, x, BACKGROUND_V, BAR_WIDTH);

        int progress = (int) (health * (BAR_WIDTH + 1));
        if (progress > 0) {
            extractSprite(size, x, PROGRESS_V, progress);
        }
    }

    private void extractSprite(ScaledResolution size, int x, int v, int width) {
        Runnable draw = () -> drawTexturedModalRect(x, BAR_Y, 0, v, width, BAR_HEIGHT);
        VulkanTerrainPreview.submitBossBarSprite(size, x, BAR_Y, v, width, BAR_HEIGHT, draw);
        draw.run();
    }
}
