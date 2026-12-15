package net.minecraft.client.gui.contextualbar;

import net.minecraft.client.entity.EntityPlayerSP;

public interface ContextualBar {
    int WIDTH = 182;
    int HEIGHT = 5;
    int MARGIN_BOTTOM = 24;

    void extractBackground(EntityPlayerSP player, SpriteOutput output);

    @FunctionalInterface
    interface SpriteOutput {
        void blit(int textureY, int width);
    }
}
