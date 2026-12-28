package net.minecraft.client.gui.inventory;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.ContainerDispenser;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.util.ResourceLocation;
import net.radiant.render.vulkan.VulkanTerrainPreview;

public class GuiDispenser extends GuiContainer {
    private static final ResourceLocation DISPENSER_GUI_TEXTURES = new ResourceLocation("textures/gui/container/dispenser.png");
    private final InventoryPlayer playerInventory;
    public final IInventory dispenserInventory;

    public GuiDispenser(InventoryPlayer playerInv, IInventory dispenserInv) {
        super(new ContainerDispenser(playerInv, dispenserInv));
        this.playerInventory = playerInv;
        this.dispenserInventory = dispenserInv;
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        VulkanTerrainPreview.extractLabels(this.guiLeft, this.guiTop, () -> {
            String title = this.dispenserInventory.displayName().getUnformattedText();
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
        this.mc.getTextureManager().bindTexture(DISPENSER_GUI_TEXTURES);
        this.drawTexturedModalRect(this.guiLeft, this.guiTop, 0, 0, this.xSize, this.ySize);
        VulkanTerrainPreview.submitScreenBackgroundSprite(this.guiLeft, this.guiTop, 0, 0, this.xSize, this.ySize,
                () -> this.drawTexturedModalRect(this.guiLeft, this.guiTop, 0, 0, this.xSize, this.ySize));
    }
}
