package net.minecraft.client.gui;

import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.resources.I18n;
import net.minecraft.network.packet.impl.play.client.C00PacketKeepAlive;
import net.optifine.CustomLoadingScreen;
import net.optifine.CustomLoadingScreens;
import net.radiant.render.vulkan.VulkanTerrainPreview;

import java.io.IOException;

public class GuiDownloadTerrain extends GuiScreen {
    private final NetHandlerPlayClient netHandlerPlayClient;
    private int progress;
    private final CustomLoadingScreen customLoadingScreen = CustomLoadingScreens.getCustomLoadingScreen();

    public GuiDownloadTerrain(NetHandlerPlayClient netHandler) {
        this.netHandlerPlayClient = netHandler;
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
    }

    @Override
    public void initGui() {
        this.buttonList.clear();
    }

    @Override
    public void updateScreen() {
        ++this.progress;

        if (this.progress % 20 == 0) {
            this.netHandlerPlayClient.addToSendQueue(new C00PacketKeepAlive());
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        VulkanTerrainPreview.extractScreenBackgroundWidget(this::extractBackground);
        VulkanTerrainPreview.extractScreenContent(() -> {
            this.drawCenteredString(this.fontRendererObj, I18n.format("multiplayer.downloadingTerrain"),
                    this.width / 2, this.height / 2 - 50, 0xFFFFFF);
            super.drawScreen(mouseX, mouseY, partialTicks);
        });
    }

    private void extractBackground() {
        if (this.customLoadingScreen != null) {
            this.customLoadingScreen.drawBackground(this.width, this.height);
        } else {
            this.drawBackground(0);
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
