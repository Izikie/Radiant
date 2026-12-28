package net.minecraft.client.gui.inventory;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.ContainerFurnace;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.util.ResourceLocation;
import net.radiant.render.vulkan.VulkanTerrainPreview;

public class GuiFurnace extends GuiContainer {
    private static final ResourceLocation FURNACE_GUI_TEXTURES = new ResourceLocation("textures/gui/container/furnace.png");
    private final InventoryPlayer playerInventory;
    private final IInventory tileFurnace;

    public GuiFurnace(InventoryPlayer playerInv, IInventory furnaceInv) {
        super(new ContainerFurnace(playerInv, furnaceInv));
        this.playerInventory = playerInv;
        this.tileFurnace = furnaceInv;
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        VulkanTerrainPreview.extractLabels(this.guiLeft, this.guiTop, () -> {
            String title = this.tileFurnace.displayName().getUnformattedText();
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
        this.mc.getTextureManager().bindTexture(FURNACE_GUI_TEXTURES);
        this.drawBackgroundSprite(0, 0, 0, 0, this.xSize, this.ySize);

        if (TileEntityFurnace.isBurning(this.tileFurnace)) {
            int litOffset = 12 - this.getBurnLeftScaled(13);
            this.drawBackgroundSprite(56, 36 + litOffset, 176, litOffset, 14, 13 - litOffset);
        }

        int cookWidth = this.getCookProgressScaled(24) + 1;
        this.drawBackgroundSprite(79, 34, 176, 14, cookWidth, 16);
    }

    private void drawBackgroundSprite(int left, int top, int u, int v, int width, int height) {
        int x = this.guiLeft + left;
        int y = this.guiTop + top;
        this.drawTexturedModalRect(x, y, u, v, width, height);
        VulkanTerrainPreview.submitScreenBackgroundSprite(x, y, u, v, width, height,
                () -> this.drawTexturedModalRect(x, y, u, v, width, height));
    }

    private int getCookProgressScaled(int pixels) {
        int i = this.tileFurnace.getField(2);
        int j = this.tileFurnace.getField(3);
        return j != 0 && i != 0 ? i * pixels / j : 0;
    }

    private int getBurnLeftScaled(int pixels) {
        int i = this.tileFurnace.getField(1);

        if (i == 0) {
            i = 200;
        }

        return this.tileFurnace.getField(0) * pixels / i;
    }

    public IInventory getTileFurnace() {
        return tileFurnace;
    }
}
