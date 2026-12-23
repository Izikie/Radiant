package net.minecraft.client.gui.achievement;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiOptionButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.IProgressMeter;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.Blocks;
import net.minecraft.network.packet.impl.play.client.C16PacketClientStatus;
import net.minecraft.stats.Achievement;
import net.minecraft.stats.AchievementList;
import net.minecraft.stats.StatFileWriter;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.chat.ChatComponentTranslation;
import net.minecraft.util.math.MathHelper;
import net.radiant.lwjgl.input.Mouse;
import net.radiant.render.vulkan.VulkanTerrainPreview;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.util.Random;

public class GuiAchievements extends GuiScreen implements IProgressMeter {
    private static final int field_146572_y = AchievementList.minDisplayColumn * 24 - 112;
    private static final int field_146571_z = AchievementList.minDisplayRow * 24 - 112;
    private static final int field_146559_A = AchievementList.maxDisplayColumn * 24 - 77;
    private static final int field_146560_B = AchievementList.maxDisplayRow * 24 - 77;
    private static final ResourceLocation ACHIEVEMENT_BACKGROUND = new ResourceLocation("textures/gui/achievement/achievement_background.png");
    protected final GuiScreen parentScreen;
    protected final int field_146555_f = 256;
    protected final int field_146557_g = 202;
    protected int field_146563_h;
    protected int field_146564_i;
    protected float field_146570_r = 1.0F;
    protected double field_146569_s;
    protected double field_146568_t;
    protected double field_146567_u;
    protected double field_146566_v;
    protected double field_146565_w;
    protected double field_146573_x;
    private int field_146554_D;
    private final StatFileWriter statFileWriter;
    private boolean loadingAchievements = true;

    public GuiAchievements(GuiScreen parentScreenIn, StatFileWriter statFileWriterIn) {
        this.parentScreen = parentScreenIn;
        this.statFileWriter = statFileWriterIn;
        int i = 141;
        int j = 141;
        this.field_146569_s = this.field_146567_u = this.field_146565_w = (AchievementList.OPEN_INVENTORY.displayColumn * 24 - i / 2 - 12);
        this.field_146568_t = this.field_146566_v = this.field_146573_x = (AchievementList.OPEN_INVENTORY.displayRow * 24 - j / 2);
    }

    @Override
    public void initGui() {
        this.mc.getNetHandler().addToSendQueue(new C16PacketClientStatus(C16PacketClientStatus.EnumState.REQUEST_STATS));
        this.buttonList.clear();
        this.buttonList.add(new GuiOptionButton(1, this.width / 2 + 24, this.height / 2 + 74, 80, 20, I18n.format("gui.done")));
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (!this.loadingAchievements && button.id == 1) {
            if (button.id == 1) {
                this.mc.displayGuiScreen(this.parentScreen);
            }
        }
    }


    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == this.mc.gameSettings.keyBindInventory.getKeyCode()) {
            this.mc.displayGuiScreen(null);
            this.mc.setIngameFocus();
        } else {
            super.keyTyped(typedChar, keyCode);
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        if (this.loadingAchievements) {
            this.drawDefaultBackground();
            VulkanTerrainPreview.extractScreenContent(this::extractLoading);
            return;
        }

        this.updateTreeInput(mouseX, mouseY);
        this.drawDefaultBackground();
        this.extractAchievements(mouseX, mouseY, partialTicks);
    }

    private void extractLoading() {
        this.drawCenteredString(this.fontRendererObj, I18n.format("multiplayer.downloadingStats"), this.width / 2, this.height / 2, 16777215);
        this.drawCenteredString(this.fontRendererObj, lanSearchStates[(int) (Minecraft.getSystemTime() / 150L % lanSearchStates.length)], this.width / 2, this.height / 2 + this.fontRendererObj.FONT_HEIGHT * 2, 16777215);
    }

    private void updateTreeInput(int mouseX, int mouseY) {
        if (Mouse.isButtonDown(0)) {
            int i = (this.width - this.field_146555_f) / 2;
            int j = (this.height - this.field_146557_g) / 2;
            int k = i + 8;
            int l = j + 17;

            if ((this.field_146554_D == 0 || this.field_146554_D == 1) && mouseX >= k && mouseX < k + 224 && mouseY >= l && mouseY < l + 155) {
                if (this.field_146554_D == 0) {
                    this.field_146554_D = 1;
                } else {
                    this.field_146567_u -= ((mouseX - this.field_146563_h) * this.field_146570_r);
                    this.field_146566_v -= ((mouseY - this.field_146564_i) * this.field_146570_r);
                    this.field_146565_w = this.field_146569_s = this.field_146567_u;
                    this.field_146573_x = this.field_146568_t = this.field_146566_v;
                }

                this.field_146563_h = mouseX;
                this.field_146564_i = mouseY;
            }
        } else {
            this.field_146554_D = 0;
        }

        int i1 = Mouse.getDWheel();
        float f3 = this.field_146570_r;

        if (i1 < 0) {
            this.field_146570_r += 0.25F;
        } else if (i1 > 0) {
            this.field_146570_r -= 0.25F;
        }

        this.field_146570_r = Math.clamp(this.field_146570_r, 1.0F, 2.0F);

        if (this.field_146570_r != f3) {
            float f4 = f3 * this.field_146555_f;
            float f = f3 * this.field_146557_g;
            float f1 = this.field_146570_r * this.field_146555_f;
            float f2 = this.field_146570_r * this.field_146557_g;
            this.field_146567_u -= ((f1 - f4) * 0.5F);
            this.field_146566_v -= ((f2 - f) * 0.5F);
            this.field_146565_w = this.field_146569_s = this.field_146567_u;
            this.field_146573_x = this.field_146568_t = this.field_146566_v;
        }

        if (this.field_146565_w < field_146572_y) {
            this.field_146565_w = field_146572_y;
        }

        if (this.field_146573_x < field_146571_z) {
            this.field_146573_x = field_146571_z;
        }

        if (this.field_146565_w >= field_146559_A) {
            this.field_146565_w = (field_146559_A - 1);
        }

        if (this.field_146573_x >= field_146560_B) {
            this.field_146573_x = (field_146560_B - 1);
        }
    }

    @Override
    public void doneLoading() {
        if (this.loadingAchievements) {
            this.loadingAchievements = false;
        }
    }

    @Override
    public void updateScreen() {
        if (!this.loadingAchievements) {
            this.field_146569_s = this.field_146567_u;
            this.field_146568_t = this.field_146566_v;
            double d0 = this.field_146565_w - this.field_146567_u;
            double d1 = this.field_146573_x - this.field_146566_v;

            if (d0 * d0 + d1 * d1 < 4.0D) {
                this.field_146567_u += d0;
                this.field_146566_v += d1;
            } else {
                this.field_146567_u += d0 * 0.85D;
                this.field_146566_v += d1 * 0.85D;
            }
        }
    }

    private void extractTitle() {
        int i = (this.width - this.field_146555_f) / 2;
        int j = (this.height - this.field_146557_g) / 2;
        this.fontRendererObj.drawString(I18n.format("gui.achievements"), i + 15, j + 5, 4210752);
    }

    private void extractAchievements(int mouseX, int mouseY, float partialTicks) {
        int scrollX = Math.clamp(MathHelper.floor(this.field_146569_s + (this.field_146567_u - this.field_146569_s) * partialTicks),
                field_146572_y, field_146559_A - 1);
        int scrollY = Math.clamp(MathHelper.floor(this.field_146568_t + (this.field_146566_v - this.field_146568_t) * partialTicks),
                field_146571_z, field_146560_B - 1);
        int left = (this.width - this.field_146555_f) / 2;
        int top = (this.height - this.field_146557_g) / 2;
        int treeX = left + 16;
        int treeY = top + 17;
        float scale = 1.0F / this.field_146570_r;
        int tileX = (scrollX + 288) % 16;
        int tileY = (scrollY + 288) % 16;
        float tileSize = 16.0F / this.field_146570_r;
        int columns = (int) Math.ceil((224 + tileX) / tileSize);
        int rows = (int) Math.ceil((155 + tileY) / tileSize);

        this.zLevel = 0.0F;
        GlStateManager.depthFunc(GL11.GL_GEQUAL);
        GlStateManager.pushMatrix();
        GlStateManager.translate(treeX, treeY, -200.0F);
        GlStateManager.scale(scale, scale, 0.0F);
        GlStateManager.enableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.enableRescaleNormal();
        GlStateManager.enableColorMaterial();
        // The legacy tiles write depth before the tree, limiting its draws to the tiled area.
        VulkanTerrainPreview.extractClippedScreenContent(treeX, treeY, scale,
                -tileX, -tileY, columns * 16 - tileX, rows * 16 - tileY, () -> {
                    this.extractTreeBackground(scrollX, scrollY, tileX, tileY, columns, rows);
                    this.extractConnections(scrollX, scrollY);
                    this.extractNodes(scrollX, scrollY);
                });
        GlStateManager.disableDepth();
        GlStateManager.enableBlend();
        GlStateManager.popMatrix();

        VulkanTerrainPreview.extractScreenContent(() -> this.extractWindow(left, top, mouseX, mouseY, partialTicks));

        Achievement hovered = this.findHoveredNode(scrollX, scrollY,
                (mouseX - treeX) * this.field_146570_r, (mouseY - treeY) * this.field_146570_r);
        VulkanTerrainPreview.extractTooltip(() -> {
            if (hovered != null) {
                this.extractAchievementTooltip(hovered, mouseX, mouseY);
            }
            GlStateManager.enableDepth();
            GlStateManager.enableLighting();
            RenderHelper.disableStandardItemLighting();
            // The legacy title is drawn after the tooltip.
            GlStateManager.disableLighting();
            GlStateManager.disableDepth();
            this.extractTitle();
        });
        GlStateManager.enableLighting();
        GlStateManager.enableDepth();
    }

    private void extractTreeBackground(int scrollX, int scrollY, int tileX, int tileY, int columns, int rows) {
        int k1 = scrollX + 288 >> 4;
        int l1 = scrollY + 288 >> 4;
        Random random = new Random();

        for (int l3 = 0; l3 < rows; ++l3) {
            float f2 = 0.6F - (l1 + l3) / 25.0F * 0.3F;
            GlStateManager.color(f2, f2, f2, 1.0F);

            for (int i4 = 0; i4 < columns; ++i4) {
                random.setSeed((this.mc.getSession().playerID().hashCode() + k1 + i4 + (l1 + l3) * 16L));
                int j4 = random.nextInt(1 + l1 + l3) + (l1 + l3) / 2;
                TextureAtlasSprite textureatlassprite = this.func_175371_a(Blocks.SAND);

                if (j4 <= 37 && l1 + l3 != 35) {
                    if (j4 == 22) {
                        if (random.nextInt(2) == 0) {
                            textureatlassprite = this.func_175371_a(Blocks.DIAMOND_ORE);
                        } else {
                            textureatlassprite = this.func_175371_a(Blocks.REDSTONE_ORE);
                        }
                    } else if (j4 == 10) {
                        textureatlassprite = this.func_175371_a(Blocks.IRON_ORE);
                    } else if (j4 == 8) {
                        textureatlassprite = this.func_175371_a(Blocks.COAL_ORE);
                    } else if (j4 > 4) {
                        textureatlassprite = this.func_175371_a(Blocks.STONE);
                    } else if (j4 > 0) {
                        textureatlassprite = this.func_175371_a(Blocks.DIRT);
                    }
                } else {
                    Block block = Blocks.BEDROCK;
                    textureatlassprite = this.func_175371_a(block);
                }

                this.mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
                drawGuiBlit(i4 * 16 - tileX, l3 * 16 - tileY, 16, 16,
                        textureatlassprite.getMinU(), textureatlassprite.getMinV(),
                        textureatlassprite.getMaxU(), textureatlassprite.getMaxV());
            }
        }
    }

    private void extractConnections(int i, int j) {
        GlStateManager.enableDepth();
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        this.mc.getTextureManager().bindTexture(ACHIEVEMENT_BACKGROUND);

        for (int j5 = 0; j5 < AchievementList.ACHIEVEMENT_LIST.size(); ++j5) {
            Achievement achievement1 = AchievementList.ACHIEVEMENT_LIST.get(j5);

            if (achievement1.parentAchievement != null) {
                int k5 = achievement1.displayColumn * 24 - i + 11;
                int l5 = achievement1.displayRow * 24 - j + 11;
                int j6 = achievement1.parentAchievement.displayColumn * 24 - i + 11;
                int k6 = achievement1.parentAchievement.displayRow * 24 - j + 11;
                boolean flag = this.statFileWriter.hasAchievementUnlocked(achievement1);
                boolean flag1 = this.statFileWriter.canUnlockAchievement(achievement1);
                int k4 = this.statFileWriter.func_150874_c(achievement1);

                if (k4 <= 4) {
                    int l4 = -16777216;

                    if (flag) {
                        l4 = -6250336;
                    } else if (flag1) {
                        l4 = -16711936;
                    }

                    this.drawHorizontalLine(k5, j6, l5, l4);
                    this.drawVerticalLine(j6, l5, k6, l4);

                    if (k5 > j6) {
                        this.extractAchievementSprite(k5 - 11 - 7, l5 - 5, 114, 234, 7, 11);
                    } else if (k5 < j6) {
                        this.extractAchievementSprite(k5 + 11, l5 - 5, 107, 234, 7, 11);
                    } else if (l5 > k6) {
                        this.extractAchievementSprite(k5 - 5, l5 - 11 - 7, 96, 234, 11, 7);
                    } else if (l5 < k6) {
                        this.extractAchievementSprite(k5 - 5, l5 + 11, 96, 241, 11, 7);
                    }
                }
            }
        }
    }

    private void extractNodes(int i, int j) {
        RenderHelper.enableGUIStandardItemLighting();
        GlStateManager.disableLighting();
        GlStateManager.enableRescaleNormal();
        GlStateManager.enableColorMaterial();

        for (int i6 = 0; i6 < AchievementList.ACHIEVEMENT_LIST.size(); ++i6) {
            Achievement achievement2 = AchievementList.ACHIEVEMENT_LIST.get(i6);
            int l6 = achievement2.displayColumn * 24 - i;
            int j7 = achievement2.displayRow * 24 - j;

            if (this.isNodeVisible(l6, j7)) {
                int l7 = this.statFileWriter.func_150874_c(achievement2);

                if (this.statFileWriter.hasAchievementUnlocked(achievement2)) {
                    float f5 = 0.75F;
                    GlStateManager.color(f5, f5, f5, 1.0F);
                } else if (this.statFileWriter.canUnlockAchievement(achievement2)) {
                    float f6 = 1.0F;
                    GlStateManager.color(f6, f6, f6, 1.0F);
                } else if (l7 < 3) {
                    float f7 = 0.3F;
                    GlStateManager.color(f7, f7, f7, 1.0F);
                } else if (l7 == 3) {
                    float f8 = 0.2F;
                    GlStateManager.color(f8, f8, f8, 1.0F);
                } else {
                    if (l7 != 4) {
                        continue;
                    }

                    float f9 = 0.1F;
                    GlStateManager.color(f9, f9, f9, 1.0F);
                }

                this.mc.getTextureManager().bindTexture(ACHIEVEMENT_BACKGROUND);

                if (achievement2.getSpecial()) {
                    this.extractAchievementSprite(l6 - 2, j7 - 2, 26, 202, 26, 26);
                } else {
                    this.extractAchievementSprite(l6 - 2, j7 - 2, 0, 202, 26, 26);
                }

                if (!this.statFileWriter.canUnlockAchievement(achievement2)) {
                    float f10 = 0.1F;
                    GlStateManager.color(f10, f10, f10, 1.0F);
                    this.itemRender.isNotRenderingEffectsInGUI(false);
                }

                GlStateManager.enableLighting();
                GlStateManager.enableCull();
                VulkanTerrainPreview.extractGuiItem(() ->
                        this.itemRender.renderItemAndEffectIntoGUI(achievement2.theItemStack, l6 + 3, j7 + 3));
                GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                GlStateManager.disableLighting();

                if (!this.statFileWriter.canUnlockAchievement(achievement2)) {
                    this.itemRender.isNotRenderingEffectsInGUI(true);
                }

                GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            }
        }
    }

    private boolean isNodeVisible(int x, int y) {
        return x >= -24 && y >= -24 && x <= 224.0F * this.field_146570_r && y <= 155.0F * this.field_146570_r;
    }

    private Achievement findHoveredNode(int scrollX, int scrollY, float mouseX, float mouseY) {
        Achievement hovered = null;
        for (Achievement achievement : AchievementList.ACHIEVEMENT_LIST) {
            int x = achievement.displayColumn * 24 - scrollX;
            int y = achievement.displayRow * 24 - scrollY;
            if (mouseX >= x && mouseX <= x + 22 && mouseY >= y && mouseY <= y + 22
                    && this.isNodeVisible(x, y)
                    && (this.statFileWriter.canUnlockAchievement(achievement) || this.statFileWriter.func_150874_c(achievement) <= 4)) {
                hovered = achievement;
            }
        }
        return hovered;
    }

    private void extractWindow(int left, int top, int mouseX, int mouseY, float partialTicks) {
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        this.mc.getTextureManager().bindTexture(ACHIEVEMENT_BACKGROUND);
        this.extractAchievementSprite(left, top, 0, 0, this.field_146555_f, this.field_146557_g);
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.disableDepth();
        GlStateManager.enableTexture2D();
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void extractAchievementSprite(int x, int y, int u, int v, int width, int height) {
        drawModalRectWithCustomSizedTexture(x, y, u, v, width, height, 256, 256);
    }

    private void extractAchievementTooltip(Achievement achievement, int mouseX, int mouseY) {
        String s = achievement.getStatName().getUnformattedText();
        String s1 = achievement.getDescription();
        int i7 = mouseX + 12;
        int k7 = mouseY - 4;
        int i8 = this.statFileWriter.func_150874_c(achievement);

        if (this.statFileWriter.canUnlockAchievement(achievement)) {
            int j8 = Math.max(this.fontRendererObj.getStringWidth(s), 120);
            int i9 = this.fontRendererObj.splitStringWidth(s1, j8);

            if (this.statFileWriter.hasAchievementUnlocked(achievement)) {
                i9 += 12;
            }

            this.drawGradientRect(i7 - 3, k7 - 3, i7 + j8 + 3, k7 + i9 + 3 + 12, -1073741824, -1073741824);
            this.fontRendererObj.drawSplitString(s1, i7, k7 + 12, j8, -6250336);

            if (this.statFileWriter.hasAchievementUnlocked(achievement)) {
                this.fontRendererObj.drawStringWithShadow(I18n.format("achievement.taken"), i7, (k7 + i9 + 4), -7302913);
            }
        } else if (i8 == 3) {
            s = I18n.format("achievement.unknown");
            int k8 = Math.max(this.fontRendererObj.getStringWidth(s), 120);
            String s2 = (new ChatComponentTranslation("achievement.requires", achievement.parentAchievement.getStatName())).getUnformattedText();
            int i5 = this.fontRendererObj.splitStringWidth(s2, k8);
            this.drawGradientRect(i7 - 3, k7 - 3, i7 + k8 + 3, k7 + i5 + 12 + 3, -1073741824, -1073741824);
            this.fontRendererObj.drawSplitString(s2, i7, k7 + 12, k8, -9416624);
        } else if (i8 < 3) {
            int l8 = Math.max(this.fontRendererObj.getStringWidth(s), 120);
            String s3 = (new ChatComponentTranslation("achievement.requires", achievement.parentAchievement.getStatName())).getUnformattedText();
            int j9 = this.fontRendererObj.splitStringWidth(s3, l8);
            this.drawGradientRect(i7 - 3, k7 - 3, i7 + l8 + 3, k7 + j9 + 12 + 3, -1073741824, -1073741824);
            this.fontRendererObj.drawSplitString(s3, i7, k7 + 12, l8, -9416624);
        } else {
            s = null;
        }

        if (s != null) {
            this.fontRendererObj.drawStringWithShadow(s, i7, k7, this.statFileWriter.canUnlockAchievement(achievement) ? (achievement.getSpecial() ? -128 : -1) : (achievement.getSpecial() ? -8355776 : -8355712));
        }
    }

    private TextureAtlasSprite func_175371_a(Block p_175371_1_) {
        return Minecraft.get().getBlockRendererDispatcher().getBlockModelShapes().getTexture(p_175371_1_.getDefaultState());
    }

    @Override
    public boolean doesGuiPauseGame() {
        return !this.loadingAchievements;
    }
}
