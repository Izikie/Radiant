package net.minecraft.client.gui.inventory;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.ContainerBrewingStand;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.util.ResourceLocation;
import net.radiant.render.vulkan.VulkanTerrainPreview;

public class GuiBrewingStand extends GuiContainer {
    private static final ResourceLocation BREWING_STAND_GUI_TEXTURES = new ResourceLocation("textures/gui/container/brewing_stand.png");
    private static final int[] BUBBLE_HEIGHTS = {29, 24, 20, 16, 11, 6, 0};
    private final InventoryPlayer playerInventory;
    private final IInventory tileBrewingStand;

    public GuiBrewingStand(InventoryPlayer playerInv, IInventory p_i45506_2_) {
        super(new ContainerBrewingStand(playerInv, p_i45506_2_));
        this.playerInventory = playerInv;
        this.tileBrewingStand = p_i45506_2_;
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        VulkanTerrainPreview.extractLabels(this.guiLeft, this.guiTop, () -> {
            String title = this.tileBrewingStand.displayName().getUnformattedText();
            this.fontRendererObj.drawString(title, this.xSize / 2 - this.fontRendererObj.getStringWidth(title) / 2, 6, 4210752);
            this.fontRendererObj.drawString(this.playerInventory.displayName().getUnformattedText(), 8, this.ySize - 94, 4210752);
        });
    }

    @Override
    protected boolean extractsContainerOverlays() {
        return true;
    }

    @Override
    protected void drawSlot(Slot slot) {
        VulkanTerrainPreview.extractSlot(this.guiLeft, this.guiTop, () -> super.drawSlot(slot));
    }

    @Override
    protected void drawSlotHighlight(int x, int y, int color) {
        VulkanTerrainPreview.extractSlotHighlightFront(this.guiLeft, this.guiTop, x, y, color,
                () -> super.drawSlotHighlight(x, y, color));
        super.drawSlotHighlight(x, y, color);
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        this.mc.getTextureManager().bindTexture(BREWING_STAND_GUI_TEXTURES);
        this.drawBackgroundSprite(0, 0, 0, 0, this.xSize, this.ySize);
        int brewTime = this.tileBrewingStand.getField(0);
        if (brewTime > 0) {
            int progressHeight = (int) (28.0F * (1.0F - brewTime / 400.0F));
            if (progressHeight > 0) {
                this.drawBackgroundSprite(97, 16, 176, 0, 9, progressHeight);
            }

            int bubbleHeight = BUBBLE_HEIGHTS[brewTime / 2 % 7];
            if (bubbleHeight > 0) {
                int bubbleOffset = 29 - bubbleHeight;
                this.drawBackgroundSprite(65, 14 + bubbleOffset, 185, bubbleOffset, 12, bubbleHeight);
            }
        }
    }

    private void drawBackgroundSprite(int left, int top, int u, int v, int width, int height) {
        int x = this.guiLeft + left;
        int y = this.guiTop + top;
        this.drawTexturedModalRect(x, y, u, v, width, height);
        VulkanTerrainPreview.submitScreenBackgroundSprite(x, y, u, v, width, height,
                () -> this.drawTexturedModalRect(x, y, u, v, width, height));
    }

    public IInventory getTileBrewingStand() {
        return tileBrewingStand;
    }
}
