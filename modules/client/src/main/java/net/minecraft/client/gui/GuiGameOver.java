package net.minecraft.client.gui;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.chat.Formatting;
import net.radiant.render.vulkan.VulkanTerrainPreview;

import java.io.IOException;

public class GuiGameOver extends GuiScreen implements GuiYesNoCallback {
    private static final int TITLE_SCALE = 2;
    private int enableButtonsTimer;
    private final boolean field_146346_f = false;

    @Override
    public void initGui() {
        this.buttonList.clear();

        if (this.mc.world.getWorldInfo().isHardcoreModeEnabled()) {
            if (this.mc.isIntegratedServerRunning()) {
                this.buttonList.add(new GuiButton(1, this.width / 2 - 100, this.height / 4 + 96, I18n.format("deathScreen.deleteWorld")));
            } else {
                this.buttonList.add(new GuiButton(1, this.width / 2 - 100, this.height / 4 + 96, I18n.format("deathScreen.leaveServer")));
            }
        } else {
            this.buttonList.add(new GuiButton(0, this.width / 2 - 100, this.height / 4 + 72, I18n.format("deathScreen.respawn")));
            this.buttonList.add(new GuiButton(1, this.width / 2 - 100, this.height / 4 + 96, I18n.format("deathScreen.titleScreen")));

            if (this.mc.getSession() == null) {
                this.buttonList.get(1).enabled = false;
            }
        }

        for (GuiButton guibutton : this.buttonList) {
            guibutton.enabled = false;
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        switch (button.id) {
            case 0:
                this.mc.player.respawnPlayer();
                this.mc.displayGuiScreen(null);
                break;

            case 1:
                if (this.mc.world.getWorldInfo().isHardcoreModeEnabled()) {
                    this.mc.displayGuiScreen(new GuiMainMenu());
                } else {
                    TitleConfirmScreen confirmation = new TitleConfirmScreen(this);
                    this.mc.displayGuiScreen(confirmation);
                    confirmation.setButtonDelay(20);
                }
        }
    }

    @Override
    public void confirmClicked(boolean result, int id) {
        if (result) {
            this.mc.world.sendQuittingDisconnectingPacket();
            this.mc.loadWorld(null);
            this.mc.displayGuiScreen(new GuiMainMenu());
        } else {
            this.mc.player.respawnPlayer();
            this.mc.displayGuiScreen(null);
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.drawScreenGradient(1615855616, -1602211792);
        this.drawDeathText();
        VulkanTerrainPreview.extractScreenContent(() -> super.drawScreen(mouseX, mouseY, partialTicks));
    }

    private void drawDeathText() {
        boolean hardcore = this.mc.world.getWorldInfo().isHardcoreModeEnabled();
        int center = this.width / 2;
        String title = I18n.format(hardcore ? "deathScreen.title.hardcore" : "deathScreen.title");
        GlStateManager.pushMatrix();
        GlStateManager.scale(TITLE_SCALE, TITLE_SCALE, TITLE_SCALE);
        VulkanTerrainPreview.extractScreenContent(TITLE_SCALE, () ->
                drawCenteredString(this.fontRendererObj, title, center / TITLE_SCALE, 30, 16777215));
        GlStateManager.popMatrix();

        VulkanTerrainPreview.extractScreenContent(() -> {
            if (hardcore) {
                drawCenteredString(this.fontRendererObj, I18n.format("deathScreen.hardcoreInfo"), center, 144, 16777215);
            }
            String score = I18n.format("deathScreen.score") + ": " + Formatting.YELLOW + this.mc.player.getScore();
            drawCenteredString(this.fontRendererObj, score, center, 100, 16777215);
        });
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        ++this.enableButtonsTimer;

        if (this.enableButtonsTimer == 20) {
            for (GuiButton guibutton : this.buttonList) {
                guibutton.enabled = true;
            }
        }
    }

    private static final class TitleConfirmScreen extends GuiYesNo {
        private TitleConfirmScreen(GuiGameOver parent) {
            super(parent, I18n.format("deathScreen.quit.confirm"), "",
                    I18n.format("deathScreen.titleScreen"), I18n.format("deathScreen.respawn"), 0);
        }

        @Override
        protected void drawConfirmationContents(int mouseX, int mouseY, float partialTicks) {
            VulkanTerrainPreview.extractScreenContent(() -> super.drawConfirmationContents(mouseX, mouseY, partialTicks));
        }
    }
}
