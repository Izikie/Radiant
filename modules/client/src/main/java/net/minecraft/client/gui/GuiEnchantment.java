package net.minecraft.client.gui;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.model.ModelBook;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentNameParts;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.ContainerEnchantment;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.chat.Formatting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.IWorldNameable;
import net.minecraft.world.World;
import net.radiant.render.vulkan.VulkanTerrainPreview;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class GuiEnchantment extends GuiContainer {
    private static final ResourceLocation ENCHANTMENT_TABLE_GUI_TEXTURE = new ResourceLocation("textures/gui/container/enchanting_table.png");
    private static final ResourceLocation ENCHANTMENT_TABLE_BOOK_TEXTURE = new ResourceLocation("textures/entity/enchanting_table_book.png");
    private static final ModelBook MODEL_BOOK = new ModelBook();
    private final InventoryPlayer playerInventory;
    private final Random random = new Random();
    private final ContainerEnchantment container;
    public int field_147073_u;
    public float field_147071_v;
    public float field_147069_w;
    public float field_147082_x;
    public float field_147081_y;
    public float field_147080_z;
    public float field_147076_A;
    ItemStack field_147077_B;
    private final IWorldNameable nameable;

    public GuiEnchantment(InventoryPlayer inventory, World worldIn, IWorldNameable nameable) {
        super(new ContainerEnchantment(inventory, worldIn));
        this.playerInventory = inventory;
        this.container = (ContainerEnchantment) this.inventorySlots;
        this.nameable = nameable;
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
            this.fontRendererObj.drawString(this.nameable.displayName().getUnformattedText(), 12, 5, 4210752);
            this.fontRendererObj.drawString(this.playerInventory.displayName().getUnformattedText(), 8, this.ySize - 96 + 2, 4210752);
        });
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        this.func_147068_g();
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        int i = (this.width - this.xSize) / 2;
        int j = (this.height - this.ySize) / 2;

        for (int k = 0; k < 3; ++k) {
            int l = mouseX - (i + 60);
            int i1 = mouseY - (j + 14 + 19 * k);

            if (l >= 0 && i1 >= 0 && l < 108 && i1 < 19 && this.container.enchantItem(this.mc.player, k)) {
                this.mc.playerController.sendEnchantPacket(this.container.windowId, k);
            }
        }
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        VulkanTerrainPreview.extractScreenBackgroundWidget(() -> {
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            this.mc.getTextureManager().bindTexture(ENCHANTMENT_TABLE_GUI_TEXTURE);
            drawModalRectWithCustomSizedTexture(this.guiLeft, this.guiTop, 0, 0, this.xSize, this.ySize, 256, 256);
        });

        ScaledResolution size = new ScaledResolution(this.mc);
        int scale = size.getScaleFactor();
        int viewportX = (size.getScaledWidth() - 320) / 2 * scale;
        int viewportY = (size.getScaledHeight() - 240) / 2 * scale;
        VulkanTerrainPreview.extractEnchantmentBook(viewportX, viewportY, 320 * scale, 240 * scale,
                () -> this.drawBook(partialTicks, viewportX, viewportY, scale));
        VulkanTerrainPreview.extractScreenBackgroundWidget(() -> this.drawOffers(mouseX, mouseY));
    }

    private void drawBook(float partialTicks, int viewportX, int viewportY, int scale) {
        GlStateManager.pushMatrix();
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.viewport(viewportX, viewportY, 320 * scale, 240 * scale);
        GlStateManager.translate(-0.34F, 0.23F, 0.0F);

        Matrix4f projectionMatrix = new Matrix4f().perspective(
                (float) Math.toRadians(90.0F),
                1.3333334F,
                9.0F,
                80.0F
        );
        FloatBuffer projectionBuffer = BufferUtils.createFloatBuffer(16);
        projectionMatrix.get(projectionBuffer);
        GlStateManager.multMatrix(projectionBuffer);

        float f = 1.0F;
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.loadIdentity();
        RenderHelper.enableStandardItemLighting();
        GlStateManager.translate(0.0F, 3.3F, -16.0F);
        GlStateManager.scale(f, f, f);
        float f1 = 5.0F;
        GlStateManager.scale(f1, f1, f1);
        GlStateManager.rotate(180.0F, 0.0F, 0.0F, 1.0F);
        this.mc.getTextureManager().bindTexture(ENCHANTMENT_TABLE_BOOK_TEXTURE);
        GlStateManager.rotate(20.0F, 1.0F, 0.0F, 0.0F);
        float f2 = this.field_147076_A + (this.field_147080_z - this.field_147076_A) * partialTicks;
        GlStateManager.translate((1.0F - f2) * 0.2F, (1.0F - f2) * 0.1F, (1.0F - f2) * 0.25F);
        GlStateManager.rotate(-(1.0F - f2) * 90.0F - 90.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(180.0F, 1.0F, 0.0F, 0.0F);
        float f3 = this.field_147069_w + (this.field_147071_v - this.field_147069_w) * partialTicks + 0.25F;
        float f4 = this.field_147069_w + (this.field_147071_v - this.field_147069_w) * partialTicks + 0.75F;
        f3 = (f3 - MathHelper.truncateDoubleToInt(f3)) * 1.6F - 0.3F;
        f4 = (f4 - MathHelper.truncateDoubleToInt(f4)) * 1.6F - 0.3F;

        if (f3 < 0.0F) {
            f3 = 0.0F;
        }

        if (f4 < 0.0F) {
            f4 = 0.0F;
        }

        if (f3 > 1.0F) {
            f3 = 1.0F;
        }

        if (f4 > 1.0F) {
            f4 = 1.0F;
        }

        GlStateManager.enableRescaleNormal();
        MODEL_BOOK.render(null, 0.0F, f3, f4, f2, 0.0F, 0.0625F);
        GlStateManager.disableRescaleNormal();
        RenderHelper.disableStandardItemLighting();
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.viewport(0, 0, this.mc.displayWidth, this.mc.displayHeight);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.popMatrix();
        RenderHelper.disableStandardItemLighting();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private void drawOffers(int mouseX, int mouseY) {
        EnchantmentNameParts.get().reseedRandomGenerator(this.container.xpSeed);
        int lapis = this.container.getLapisAmount();
        int left = this.guiLeft + 60;
        for (int offer = 0; offer < 3; offer++) {
            int top = this.guiTop + 14 + 19 * offer;
            // The legacy name generator advances for every row, including empty ones.
            String name = EnchantmentNameParts.get().generateNewRandomName();
            int cost = this.container.enchantLevels[offer];
            this.mc.getTextureManager().bindTexture(ENCHANTMENT_TABLE_GUI_TEXTURE);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            if (cost == 0) {
                drawModalRectWithCustomSizedTexture(left, top, 0, 185, 108, 19, 256, 256);
                continue;
            }

            boolean available = this.mc.player.capabilities.isCreativeMode
                    || (lapis >= offer + 1 && this.mc.player.experienceLevel >= cost);
            boolean hovered = mouseX >= left && mouseX < left + 108 && mouseY >= top && mouseY < top + 19;
            int rowV = available ? (hovered ? 204 : 166) : 185;
            int iconV = available ? 223 : 239;
            drawModalRectWithCustomSizedTexture(left, top, 0, rowV, 108, 19, 256, 256);
            drawModalRectWithCustomSizedTexture(left + 1, top + 1, 16 * offer, iconV, 16, 16, 256, 256);

            int nameColor = available ? (hovered ? 0xFFFF80 : 0x685E4A) : (0x685E4A & 0xFEFEFE) >> 1;
            this.mc.standardGalacticFontRenderer.drawSplitString(name, left + 20, top + 2, 86, nameColor);
            String costText = Integer.toString(cost);
            int costX = left + 106 - this.fontRendererObj.getStringWidth(costText);
            this.fontRendererObj.drawStringWithShadow(costText, costX, top + 9, available ? 0x80FF20 : 0x407F10);
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        super.drawScreen(mouseX, mouseY, partialTicks);
        boolean flag = this.mc.player.capabilities.isCreativeMode;
        int i = this.container.getLapisAmount();

        for (int j = 0; j < 3; ++j) {
            int k = this.container.enchantLevels[j];
            int l = this.container.enchantmentIds[j];
            int i1 = j + 1;

            if (this.isPointInRegion(60, 14 + 19 * j, 108, 17, mouseX, mouseY) && k > 0 && l >= 0) {
                List<String> list = new ArrayList<>();

                if (l >= 0 && Enchantment.getEnchantmentById(l & 255) != null) {
                    String s = Enchantment.getEnchantmentById(l & 255).getTranslatedName((l & 65280) >> 8);
                    list.add(Formatting.WHITE.toString() + Formatting.ITALIC + I18n.format("container.enchant.clue", s));
                }

                if (!flag) {
                    if (l >= 0) {
                        list.add("");
                    }

                    if (this.mc.player.experienceLevel < k) {
                        list.add(Formatting.RED + "Level Requirement: " + this.container.enchantLevels[j]);
                    } else {
                        String s1;

                        if (i1 == 1) {
                            s1 = I18n.format("container.enchant.lapis.one");
                        } else {
                            s1 = I18n.format("container.enchant.lapis.many", i1);
                        }

                        if (i >= i1) {
                            list.add(Formatting.GRAY + s1);
                        } else {
                            list.add(Formatting.RED + s1);
                        }

                        if (i1 == 1) {
                            s1 = I18n.format("container.enchant.level.one");
                        } else {
                            s1 = I18n.format("container.enchant.level.many", i1);
                        }

                        list.add(Formatting.GRAY + s1);
                    }
                }

                VulkanTerrainPreview.extractTooltip(() -> this.drawHoveringText(list, mouseX, mouseY));
                break;
            }
        }
    }

    public void func_147068_g() {
        ItemStack itemstack = this.inventorySlots.getSlot(0).getStack();

        if (!ItemStack.areItemStacksEqual(itemstack, this.field_147077_B)) {
            this.field_147077_B = itemstack;

            do {
                this.field_147082_x += (this.random.nextInt(4) - this.random.nextInt(4));

            } while (!(this.field_147071_v > this.field_147082_x + 1.0F) && !(this.field_147071_v < this.field_147082_x - 1.0F));
        }

        ++this.field_147073_u;
        this.field_147069_w = this.field_147071_v;
        this.field_147076_A = this.field_147080_z;
        boolean flag = false;

        for (int i = 0; i < 3; ++i) {
            if (this.container.enchantLevels[i] != 0) {
                flag = true;
                break;
            }
        }

        if (flag) {
            this.field_147080_z += 0.2F;
        } else {
            this.field_147080_z -= 0.2F;
        }

        this.field_147080_z = Math.clamp(this.field_147080_z, 0.0F, 1.0F);
        float f1 = (this.field_147082_x - this.field_147071_v) * 0.4F;
        float f = 0.2F;
        f1 = Math.clamp(f1, -f, f);
        this.field_147081_y += (f1 - this.field_147081_y) * 0.9F;
        this.field_147071_v += this.field_147081_y;
    }

    public IWorldNameable getNameable() {
        return nameable;
    }
}
