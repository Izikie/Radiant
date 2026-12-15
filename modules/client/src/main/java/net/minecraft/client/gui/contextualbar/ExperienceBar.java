package net.minecraft.client.gui.contextualbar;

import net.minecraft.client.entity.EntityPlayerSP;

public final class ExperienceBar implements ContextualBar {
    @Override
    public void extractBackground(EntityPlayerSP player, SpriteOutput output) {
        if (player.xpBarCap() > 0) {
            int progress = (int) (player.experience * (WIDTH + 1));
            output.blit(64, WIDTH);
            if (progress > 0) {
                output.blit(69, progress);
            }
        }
    }
}
