package net.minecraft.client.gui.inventory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.util.ResourceLocation;
import net.radiant.render.vulkan.VulkanTerrainPreview;

public class GuiChest extends GuiContainer {
    private static final ResourceLocation CHEST_GUI_TEXTURE = new ResourceLocation("textures/gui/container/generic_54.png");
    private final IInventory upperChestInventory;
    private final IInventory lowerChestInventory;
    private final int inventoryRows;

    public GuiChest(IInventory upperInv, IInventory lowerInv) {
        super(new ContainerChest(upperInv, lowerInv, Minecraft.get().player));
        this.upperChestInventory = upperInv;
        this.lowerChestInventory = lowerInv;
        this.allowUserInput = false;
        int i = 222;
        int j = i - 108;
        this.inventoryRows = lowerInv.getSizeInventory() / 9;
        this.ySize = j + this.inventoryRows * 18;
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        VulkanTerrainPreview.extractLabels(this.guiLeft, this.guiTop, () -> {
            this.fontRendererObj.drawString(this.lowerChestInventory.displayName().getUnformattedText(), 8, 6, 4210752);
            this.fontRendererObj.drawString(this.upperChestInventory.displayName().getUnformattedText(), 8, this.ySize - 94, 4210752);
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
        this.mc.getTextureManager().bindTexture(CHEST_GUI_TEXTURE);
        int chestHeight = this.inventoryRows * 18 + 17;
        this.drawChestBackgroundSection(this.guiTop, 0, chestHeight);
        this.drawChestBackgroundSection(this.guiTop + chestHeight, 126, 96);
    }

    private void drawChestBackgroundSection(int y, int textureY, int height) {
        this.drawTexturedModalRect(this.guiLeft, y, 0, textureY, this.xSize, height);
        VulkanTerrainPreview.submitScreenBackgroundSprite(this.guiLeft, y, 0, textureY, this.xSize, height,
                () -> this.drawTexturedModalRect(this.guiLeft, y, 0, textureY, this.xSize, height));
    }

    public IInventory getLowerChestInventory() {
        return lowerChestInventory;
    }
}
