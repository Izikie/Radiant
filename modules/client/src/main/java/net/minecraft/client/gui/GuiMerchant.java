package net.minecraft.client.gui;

import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.IMerchant;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.ContainerMerchant;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.api.PacketBuffer;
import net.minecraft.network.packet.impl.play.client.C17PacketCustomPayload;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.chat.IChatComponent;
import net.minecraft.world.World;
import net.minecraft.world.village.MerchantRecipe;
import net.minecraft.world.village.MerchantRecipeList;
import net.radiant.render.vulkan.VulkanTerrainPreview;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

public class GuiMerchant extends GuiContainer {
    private static final Logger LOGGER = LoggerFactory.getLogger(GuiMerchant.class);
    private static final ResourceLocation MERCHANT_GUI_TEXTURE = new ResourceLocation("textures/gui/container/villager.png");
    private final IMerchant merchant;
    private MerchantButton nextButton;
    private MerchantButton previousButton;
    private int selectedMerchantRecipe;
    private final IChatComponent chatComponent;

    public GuiMerchant(InventoryPlayer p_i45500_1_, IMerchant p_i45500_2_, World worldIn) {
        super(new ContainerMerchant(p_i45500_1_, p_i45500_2_, worldIn));
        this.merchant = p_i45500_2_;
        this.chatComponent = p_i45500_2_.getDisplayName();
    }

    @Override
    public void initGui() {
        super.initGui();
        int i = (this.width - this.xSize) / 2;
        int j = (this.height - this.ySize) / 2;
        this.buttonList.add(this.nextButton = new MerchantButton(1, i + 120 + 27, j + 24 - 1, true));
        this.buttonList.add(this.previousButton = new MerchantButton(2, i + 36 - 19, j + 24 - 1, false));
        this.nextButton.enabled = false;
        this.previousButton.enabled = false;
    }

    @Override
    protected void drawButtons(int mouseX, int mouseY) {
        VulkanTerrainPreview.extractScreenContent(() -> super.drawButtons(mouseX, mouseY));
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
            String title = this.chatComponent.getUnformattedText();
            this.fontRendererObj.drawString(title, this.xSize / 2 - this.fontRendererObj.getStringWidth(title) / 2, 6, 4210752);
            this.fontRendererObj.drawString(I18n.format("container.inventory"), 8, this.ySize - 96 + 2, 4210752);
        });
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        MerchantRecipeList merchantrecipelist = this.merchant.getRecipes(this.mc.player);

        if (merchantrecipelist != null) {
            this.nextButton.enabled = this.selectedMerchantRecipe < merchantrecipelist.size() - 1;
            this.previousButton.enabled = this.selectedMerchantRecipe > 0;
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        boolean flag = false;

        if (button == this.nextButton) {
            ++this.selectedMerchantRecipe;
            MerchantRecipeList merchantrecipelist = this.merchant.getRecipes(this.mc.player);

            if (merchantrecipelist != null && this.selectedMerchantRecipe >= merchantrecipelist.size()) {
                this.selectedMerchantRecipe = merchantrecipelist.size() - 1;
            }

            flag = true;
        } else if (button == this.previousButton) {
            --this.selectedMerchantRecipe;

            if (this.selectedMerchantRecipe < 0) {
                this.selectedMerchantRecipe = 0;
            }

            flag = true;
        }

        if (flag) {
            ((ContainerMerchant) this.inventorySlots).setCurrentRecipeIndex(this.selectedMerchantRecipe);
            PacketBuffer buffer = new PacketBuffer(Unpooled.buffer());
            buffer.writeInt(this.selectedMerchantRecipe);
            this.mc.getNetHandler().addToSendQueue(new C17PacketCustomPayload("MC|TrSel", buffer));
        }
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        VulkanTerrainPreview.extractScreenBackgroundWidget(() -> {
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            this.mc.getTextureManager().bindTexture(MERCHANT_GUI_TEXTURE);
            drawModalRectWithCustomSizedTexture(this.guiLeft, this.guiTop, 0, 0, this.xSize, this.ySize, 256, 256);
            MerchantRecipe recipe = this.getSelectedRecipe();
            if (recipe != null && recipe.isRecipeDisabled()) {
                GlStateManager.disableLighting();
                drawModalRectWithCustomSizedTexture(this.guiLeft + 83, this.guiTop + 21, 212, 0, 28, 21, 256, 256);
                drawModalRectWithCustomSizedTexture(this.guiLeft + 83, this.guiTop + 51, 212, 0, 28, 21, 256, 256);
            }
        });
    }

    private MerchantRecipe getSelectedRecipe() {
        MerchantRecipeList recipes = this.merchant.getRecipes(this.mc.player);
        int index = this.selectedMerchantRecipe;
        return recipes != null && index >= 0 && index < recipes.size() ? recipes.get(index) : null;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        super.drawScreen(mouseX, mouseY, partialTicks);
        MerchantRecipe recipe = this.getSelectedRecipe();

        if (recipe != null) {
            GlStateManager.pushMatrix();
            RenderHelper.enableGUIStandardItemLighting();
            GlStateManager.disableLighting();
            GlStateManager.enableRescaleNormal();
            GlStateManager.enableColorMaterial();
            GlStateManager.enableLighting();
            this.itemRender.zLevel = 100.0F;
            VulkanTerrainPreview.extractContentAfterSlotTooltip(() -> {
                this.drawOfferItem(recipe.getItemToBuy(), 36);
                if (recipe.hasSecondItemToBuy()) {
                    this.drawOfferItem(recipe.getSecondItemToBuy(), 62);
                }
                this.drawOfferItem(recipe.getItemToSell(), 120);
            });
            this.itemRender.zLevel = 0.0F;
            GlStateManager.disableLighting();

            VulkanTerrainPreview.extractTooltip(() -> this.drawOfferTooltip(recipe, mouseX, mouseY));

            GlStateManager.popMatrix();
            GlStateManager.enableLighting();
            GlStateManager.enableDepth();
            RenderHelper.enableStandardItemLighting();
        }
    }

    private void drawOfferItem(ItemStack stack, int relativeX) {
        int x = this.guiLeft + relativeX;
        int y = this.guiTop + 24;
        VulkanTerrainPreview.extractGuiItem(() -> this.itemRender.renderItemAndEffectIntoGUI(stack, x, y));
        // The legacy offer model depth-tests against the carried item. Its decorations draw over it.
        VulkanTerrainPreview.extractTooltip(() -> VulkanTerrainPreview.extractGuiItemDecorations(
                () -> this.itemRender.renderItemOverlays(this.fontRendererObj, stack, x, y)));
    }

    private void drawOfferTooltip(MerchantRecipe recipe, int mouseX, int mouseY) {
        if (this.isPointInRegion(36, 24, 16, 16, mouseX, mouseY) && recipe.getItemToBuy() != null) {
            this.renderToolTip(recipe.getItemToBuy(), mouseX, mouseY);
        } else if (recipe.hasSecondItemToBuy() && this.isPointInRegion(62, 24, 16, 16, mouseX, mouseY)) {
            this.renderToolTip(recipe.getSecondItemToBuy(), mouseX, mouseY);
        } else if (recipe.getItemToSell() != null && this.isPointInRegion(120, 24, 16, 16, mouseX, mouseY)) {
            this.renderToolTip(recipe.getItemToSell(), mouseX, mouseY);
        } else if (recipe.isRecipeDisabled()
                && (this.isPointInRegion(83, 21, 28, 21, mouseX, mouseY)
                || this.isPointInRegion(83, 51, 28, 21, mouseX, mouseY))) {
            this.drawCreativeTabHoveringText(I18n.format("merchant.deprecated"), mouseX, mouseY);
        }
    }

    public IMerchant getMerchant() {
        return this.merchant;
    }

    static class MerchantButton extends GuiButton {
        private final boolean field_146157_o;

        public MerchantButton(int buttonID, int x, int y, boolean p_i1095_4_) {
            super(buttonID, x, y, 12, 19, "");
            this.field_146157_o = p_i1095_4_;
        }

        @Override
        public void drawButton(Minecraft mc, int mouseX, int mouseY) {
            if (this.visible) {
                mc.getTextureManager().bindTexture(GuiMerchant.MERCHANT_GUI_TEXTURE);
                GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                boolean flag = mouseX >= this.xPosition && mouseY >= this.yPosition && mouseX < this.xPosition + this.width && mouseY < this.yPosition + this.height;
                int i = 0;
                int j = 176;

                if (!this.enabled) {
                    j += this.width * 2;
                } else if (flag) {
                    j += this.width;
                }

                if (!this.field_146157_o) {
                    i += this.height;
                }

                drawModalRectWithCustomSizedTexture(this.xPosition, this.yPosition, j, i, this.width, this.height, 256, 256);
            }
        }
    }
}
