package net.minecraft.client.gui.contextualbar;

import net.minecraft.client.entity.EntityPlayerSP;

public final class JumpableVehicleBar implements ContextualBar {
    @Override
    public void extractBackground(EntityPlayerSP player, SpriteOutput output) {
        int progress = (int) (player.getHorseJumpPower() * (WIDTH + 1));
        output.blit(84, WIDTH);
        if (progress > 0) {
            output.blit(89, progress);
        }
    }
}
