package net.minecraft.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.ContainerHopper;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.util.ResourceLocation;
import net.radiant.render.vulkan.VulkanTerrainPreview;

public class GuiHopper extends GuiContainer {
    private static final ResourceLocation HOPPER_GUI_TEXTURE = new ResourceLocation("textures/gui/container/hopper.png");
    private final IInventory playerInventory;
    private final IInventory hopperInventory;

    public GuiHopper(InventoryPlayer playerInv, IInventory hopperInv) {
        super(new ContainerHopper(playerInv, hopperInv, Minecraft.get().player));
        this.playerInventory = playerInv;
        this.hopperInventory = hopperInv;
        this.allowUserInput = false;
        this.ySize = 133;
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        VulkanTerrainPreview.extractLabels(this.guiLeft, this.guiTop, () -> {
            this.fontRendererObj.drawString(this.hopperInventory.displayName().getUnformattedText(), 8, 6, 4210752);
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
        this.mc.getTextureManager().bindTexture(HOPPER_GUI_TEXTURE);
        this.drawTexturedModalRect(this.guiLeft, this.guiTop, 0, 0, this.xSize, this.ySize);
        VulkanTerrainPreview.submitScreenBackgroundSprite(this.guiLeft, this.guiTop, 0, 0, this.xSize, this.ySize,
                () -> this.drawTexturedModalRect(this.guiLeft, this.guiTop, 0, 0, this.xSize, this.ySize));
    }

    public IInventory getHopperInventory() {
        return hopperInventory;
    }
}
