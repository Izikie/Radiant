package net.minecraft.client.gui.inventory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.inventory.ContainerHorseInventory;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.util.ResourceLocation;
import net.radiant.render.vulkan.VulkanTerrainPreview;

public class GuiScreenHorseInventory extends GuiContainer {
    private static final ResourceLocation HORSE_GUI_TEXTURES = new ResourceLocation("textures/gui/container/horse.png");
    private final IInventory playerInventory;
    private final IInventory horseInventory;
    private final EntityHorse horseEntity;

    public GuiScreenHorseInventory(IInventory playerInv, IInventory horseInv, EntityHorse horse) {
        super(new ContainerHorseInventory(playerInv, horseInv, horse, Minecraft.get().player));
        this.playerInventory = playerInv;
        this.horseInventory = horseInv;
        this.horseEntity = horse;
        this.allowUserInput = false;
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
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        VulkanTerrainPreview.extractLabels(this.guiLeft, this.guiTop, () -> {
            this.fontRendererObj.drawString(this.horseInventory.displayName().getUnformattedText(), 8, 6, 4210752);
            this.fontRendererObj.drawString(this.playerInventory.displayName().getUnformattedText(), 8, this.ySize - 96 + 2, 4210752);
        });
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        int left = this.guiLeft;
        int top = this.guiTop;
        VulkanTerrainPreview.extractScreenBackgroundWidget(() -> {
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            this.mc.getTextureManager().bindTexture(HORSE_GUI_TEXTURES);
            drawModalRectWithCustomSizedTexture(left, top, 0, 0, this.xSize, this.ySize, 256, 256);

            if (this.horseEntity.isChested()) {
                drawModalRectWithCustomSizedTexture(left + 79, top + 17, 0, this.ySize, 90, 54, 256, 256);
            }

            if (this.horseEntity.canWearArmor()) {
                drawModalRectWithCustomSizedTexture(left + 7, top + 35, 0, this.ySize + 54, 18, 18, 256, 256);
            }
        });

        int x = left + 51;
        int y = top + 60;
        VulkanTerrainPreview.extractEntityInInventoryFollowsMouse(
                () -> GuiInventory.drawEntityOnScreen(x, y, 17, x - mouseX, top + 25 - mouseY, this.horseEntity));
    }
}
