package net.minecraft.client.gui.contextualbar;

import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;

public interface ContextualBar {
    int WIDTH = 182;
    int HEIGHT = 5;
    int MARGIN_BOTTOM = 24;

    void extractBackground(EntityPlayerSP player, SpriteOutput output);

    static void extractExperienceLevel(ScaledResolution size, FontRenderer font, int level, int color) {
        String text = Integer.toString(level);
        int x = (size.getScaledWidth() - font.getStringWidth(text)) / 2;
        int y = size.getScaledHeight() - MARGIN_BOTTOM - 9 - 2;
        font.drawString(text, x + 1, y, 0);
        font.drawString(text, x - 1, y, 0);
        font.drawString(text, x, y + 1, 0);
        font.drawString(text, x, y - 1, 0);
        font.drawString(text, x, y, color);
    }

    @FunctionalInterface
    interface SpriteOutput {
        void blit(int textureY, int width);
    }
}
