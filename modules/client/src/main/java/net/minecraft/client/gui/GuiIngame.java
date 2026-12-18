package net.minecraft.client.gui;

import com.google.common.collect.Iterables;
import com.google.common.collect.Lists;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.contextualbar.ContextualBar;
import net.minecraft.client.gui.contextualbar.ExperienceBar;
import net.minecraft.client.gui.contextualbar.JumpableVehicleBar;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.FoodStats;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.chat.Formatting;
import net.minecraft.util.chat.IChatComponent;
import net.minecraft.util.input.MovingObjectPosition;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.border.WorldBorder;
import net.optifine.Config;
import net.optifine.CustomColors;
import net.radiant.render.vulkan.VulkanTerrainPreview;
import org.lwjgl.opengl.GL11;

import java.util.Collection;
import java.util.List;
import java.util.Random;

public class GuiIngame extends Gui {
    private static final ResourceLocation VIGNETTE_TEX_PATH = new ResourceLocation("textures/misc/vignette.png");
    private static final ResourceLocation WIDGETS_TEX_PATH = new ResourceLocation("textures/gui/widgets.png");
    private static final ResourceLocation PUMPKIN_BLUR_TEX_PATH = new ResourceLocation("textures/misc/pumpkinblur.png");
    private static final ContextualBar EXPERIENCE_BAR = new ExperienceBar();
    private static final ContextualBar JUMPABLE_VEHICLE_BAR = new JumpableVehicleBar();
    private final Random rand = new Random();
    private final Minecraft mc;
    private final RenderItem itemRenderer;
    private final GuiNewChat persistantChatGUI;
    private int updateCounter;
    private String recordPlaying = "";
    private int recordPlayingUpFor;
    private boolean recordIsPlaying;
    public float prevVignetteBrightness = 1.0F;
    private int remainingHighlightTicks;
    private ItemStack highlightingItemStack;
    private final GuiOverlayDebug overlayDebug;
    private final GuiSpectator spectatorGui;
    private final GuiPlayerTabOverlay overlayPlayerList;
    private final BossHealthOverlay bossOverlay;
    private int titlesTimer;
    private String displayedTitle = "";
    private String displayedSubTitle = "";
    private int titleFadeIn;
    private int titleDisplayTime;
    private int titleFadeOut;
    private int playerHealth = 0;
    private int lastPlayerHealth = 0;
    private long lastSystemTime = 0L;
    private long healthUpdateCounter = 0L;

    public GuiIngame(Minecraft mcIn) {
        this.mc = mcIn;
        this.itemRenderer = mcIn.getRenderItem();
        this.overlayDebug = new GuiOverlayDebug(mcIn);
        this.spectatorGui = new GuiSpectator(mcIn);
        this.persistantChatGUI = new GuiNewChat(mcIn);
        this.overlayPlayerList = new GuiPlayerTabOverlay(mcIn, this);
        this.bossOverlay = new BossHealthOverlay(mcIn);
        this.setDefaultTitlesTimes();
    }

    public void setDefaultTitlesTimes() {
        this.titleFadeIn = 10;
        this.titleDisplayTime = 70;
        this.titleFadeOut = 20;
    }

    public void renderGameOverlay(float partialTicks) {
        ScaledResolution scaledresolution = new ScaledResolution(this.mc);
        int i = scaledresolution.getScaledWidth();
        int j = scaledresolution.getScaledHeight();
        this.mc.entityRenderer.setupOverlayRendering();
        VulkanTerrainPreview.clearReferenceDepth();
        GlStateManager.enableBlend();

        if (Config.isVignetteEnabled()) {
            this.renderVignette(this.mc.player.getBrightness(partialTicks), scaledresolution);
        } else {
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        }

        ItemStack itemstack = this.mc.player.inventory.armorItemInSlot(3);

        if (this.mc.gameSettings.thirdPersonView == GameSettings.Perspective.FIRST_PERSON && itemstack != null && itemstack.getItem() == Item.getItemFromBlock(Blocks.PUMPKIN)) {
            this.renderPumpkinOverlay(scaledresolution);
        }

        if (!this.mc.player.isPotionActive(Potion.CONFUSION)) {
            float f = this.mc.player.prevTimeInPortal + (this.mc.player.timeInPortal - this.mc.player.prevTimeInPortal) * partialTicks;

            if (f > 0.0F) {
                this.renderPortal(f, scaledresolution);
            }
        }

        if (this.mc.playerController.isSpectator()) {
            this.spectatorGui.renderTooltip(scaledresolution, partialTicks);
        } else {
            this.renderTooltip(scaledresolution, partialTicks);
        }

        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        this.mc.getTextureManager().bindTexture(ICONS);
        GlStateManager.enableBlend();

        if (this.showCrosshair()) {
            GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE_MINUS_DST_COLOR, GL11.GL_ONE_MINUS_SRC_COLOR, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.enableAlpha();
            int x = i / 2 - 7;
            int y = j / 2 - 7;
            Runnable crosshair = () -> this.drawTexturedModalRect(x, y, 0, 0, 16, 16);
            VulkanTerrainPreview.submitCrosshair(scaledresolution, x, y, crosshair);
            crosshair.run();
        }

        GlStateManager.enableAlpha();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        this.extractBossOverlay(scaledresolution);

        if (this.mc.playerController.shouldDrawHUD()) {
            this.renderPlayerStats(scaledresolution);
        }

        GlStateManager.disableBlend();

        this.extractSleepOverlay(scaledresolution);

        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        int k1 = i / 2 - ContextualBar.WIDTH / 2;

        if (this.mc.player.isRidingHorse()) {
            this.renderHorseJumpBar(scaledresolution, k1);
        } else if (this.mc.playerController.gameIsSurvivalOrAdventure()) {
            this.renderExpBar(scaledresolution, k1);
        }

        if (this.mc.gameSettings.heldItemTooltips && !this.mc.playerController.isSpectator()) {
            this.renderSelectedItem(scaledresolution);
        } else if (this.mc.player.isSpectator()) {
            this.spectatorGui.renderSelectedItem(scaledresolution);
        }

        this.extractDebugOverlay(scaledresolution);

        this.extractOverlayMessage(scaledresolution, partialTicks);
        this.extractTitle(scaledresolution, partialTicks);

        Scoreboard scoreboard = this.mc.world.getScoreboard();
        this.extractScoreboardSidebar(scoreboard, scaledresolution);

        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.disableAlpha();
        this.extractChat(scaledresolution);
        this.extractTabList(scaledresolution, scoreboard);

        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.disableLighting();
        GlStateManager.enableAlpha();
    }

    private void extractDebugOverlay(ScaledResolution size) {
        if (this.mc.gameSettings.showDebugInfo) {
            this.overlayDebug.extractRenderState(size);
        }
    }

    private void extractChat(ScaledResolution size) {
        this.persistantChatGUI.drawChat(size, this.updateCounter);
    }

    private void extractTabList(ScaledResolution size, Scoreboard scoreboard) {
        ScoreObjective objective = scoreboard.getObjectiveInDisplaySlot(0);
        boolean visible = this.mc.gameSettings.keyBindPlayerList.isKeyDown()
                && (!this.mc.isIntegratedServerRunning() || this.mc.player.sendQueue.getPlayerInfoMap().size() > 1 || objective != null);
        this.overlayPlayerList.updatePlayerList(visible);
        if (visible) {
            VulkanTerrainPreview.tabList(size,
                    () -> this.overlayPlayerList.renderPlayerlist(size.getScaledWidth(), scoreboard, objective));
        }
    }

    private void extractOverlayMessage(ScaledResolution size, float partialTicks) {
        if (this.recordPlayingUpFor <= 0) return;

        float remaining = this.recordPlayingUpFor - partialTicks;
        int alpha = Math.min(255, (int) (remaining * 255.0F / 20.0F));
        if (alpha <= 8) return;

        FontRenderer font = this.getFontRenderer();
        int x = size.getScaledWidth() / 2 - font.getStringWidth(this.recordPlaying) / 2;
        int y = size.getScaledHeight() - 72;
        int rgb = this.recordIsPlaying ? MathHelper.hsvToRGB(remaining / 50.0F, 0.7F, 0.6F) : 0xffffff;
        int color = (alpha << 24) | (rgb & 0xffffff);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        VulkanTerrainPreview.overlayMessageText(size, () -> font.drawString(this.recordPlaying, x, y, color));
        GlStateManager.disableBlend();
    }

    private void extractTitle(ScaledResolution size, float partialTicks) {
        if (this.titlesTimer <= 0) return;

        float remaining = this.titlesTimer - partialTicks;
        int alpha = 255;
        if (this.titlesTimer > this.titleFadeOut + this.titleDisplayTime) {
            float elapsed = (this.titleFadeIn + this.titleDisplayTime + this.titleFadeOut) - remaining;
            alpha = (int) (elapsed * 255.0F / this.titleFadeIn);
        }
        if (this.titlesTimer <= this.titleFadeOut) {
            alpha = (int) (remaining * 255.0F / this.titleFadeOut);
        }
        alpha = Math.clamp(alpha, 0, 255);
        if (alpha <= 8) return;

        int centerX = size.getScaledWidth() / 2;
        int centerY = size.getScaledHeight() / 2;
        int color = (alpha << 24) | 0xffffff;
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        this.extractTitleLine(size, centerX, centerY, 4, this.displayedTitle, -10, color);
        this.extractTitleLine(size, centerX, centerY, 2, this.displayedSubTitle, 5, color);
        GlStateManager.disableBlend();
    }

    private void extractTitleLine(ScaledResolution size, int centerX, int centerY, int scale, String text, int y, int color) {
        FontRenderer font = this.getFontRenderer();
        int x = -font.getStringWidth(text) / 2;
        GlStateManager.pushMatrix();
        GlStateManager.translate(centerX, centerY, 0.0F);
        GlStateManager.scale(scale, scale, scale);
        VulkanTerrainPreview.titleText(size, centerX, centerY, scale, () -> font.drawString(text, x, y, color, true));
        GlStateManager.popMatrix();
    }

    protected void renderTooltip(ScaledResolution sr, float partialTicks) {
        if (this.mc.getRenderViewEntity() instanceof EntityPlayer entityplayer) {
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            this.mc.getTextureManager().bindTexture(WIDGETS_TEX_PATH);
            int i = sr.getScaledWidth() / 2;
            float f = this.zLevel;
            this.zLevel = -90.0F;
            int x = i - 91;
            int y = sr.getScaledHeight() - 22;
            int selectionX = x - 1 + entityplayer.inventory.currentItem * 20;
            Runnable background = () -> this.drawTexturedModalRect(x, y, 0, 0, 182, 22);
            Runnable selection = () -> this.drawTexturedModalRect(selectionX, y - 1, 0, 22, 24, 22);
            VulkanTerrainPreview.submitHotbar(sr, x, y, selectionX, background, selection);
            background.run();
            selection.run();
            this.zLevel = f;
            GlStateManager.enableRescaleNormal();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            RenderHelper.enableGUIStandardItemLighting();

            for (int j = 0; j < 9; ++j) {
                int k = sr.getScaledWidth() / 2 - 90 + j * 20 + 2;
                int l = sr.getScaledHeight() - 16 - 3;
                this.renderHotbarItem(j, k, l, partialTicks, entityplayer, sr);
            }

            RenderHelper.disableStandardItemLighting();
            GlStateManager.disableRescaleNormal();
            GlStateManager.disableBlend();
        }
    }

    public void renderHorseJumpBar(ScaledResolution scaledRes, int x) {
        this.renderContextualBar(JUMPABLE_VEHICLE_BAR, scaledRes, x);
    }

    public void renderExpBar(ScaledResolution scaledRes, int x) {
        this.renderContextualBar(EXPERIENCE_BAR, scaledRes, x);

        if (this.mc.player.experienceLevel > 0) {
            int defaultColor = 0x80ff20;
            int color = Config.isCustomColors() ? CustomColors.getExpBarTextColor(defaultColor) : defaultColor;
            int level = this.mc.player.experienceLevel;
            VulkanTerrainPreview.experienceLevelText(scaledRes,
                    () -> ContextualBar.extractExperienceLevel(scaledRes, this.getFontRenderer(), level, color));
        }
    }

    private void renderContextualBar(ContextualBar bar, ScaledResolution size, int x) {
        this.mc.getTextureManager().bindTexture(Gui.ICONS);
        int y = size.getScaledHeight() - ContextualBar.MARGIN_BOTTOM - ContextualBar.HEIGHT;
        bar.extractBackground(this.mc.player, (textureY, width) -> {
            Runnable reference = () -> this.drawTexturedModalRect(x, y, 0, textureY, width, ContextualBar.HEIGHT);
            VulkanTerrainPreview.submitContextualBarSprite(size, x, y, textureY, width, ContextualBar.HEIGHT, reference);
            reference.run();
        });
    }

    public void renderSelectedItem(ScaledResolution scaledRes) {
        if (this.remainingHighlightTicks > 0 && this.highlightingItemStack != null) {
            String displayName = this.highlightingItemStack.getDisplayName();
            String name = this.highlightingItemStack.hasDisplayName() ? Formatting.ITALIC + displayName : displayName;
            int x = (scaledRes.getScaledWidth() - this.getFontRenderer().getStringWidth(name)) / 2;
            int y = scaledRes.getScaledHeight() - (this.mc.playerController.shouldDrawHUD() ? 59 : 45);
            int alpha = Math.min(255, (int) (this.remainingHighlightTicks * 256.0F / 10.0F));

            if (alpha > 0) {
                GlStateManager.pushMatrix();
                GlStateManager.enableBlend();
                GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
                int color = 0xffffff | (alpha << 24);
                VulkanTerrainPreview.selectedItemNameText(scaledRes,
                        () -> this.getFontRenderer().drawStringWithShadow(name, x, y, color));
                GlStateManager.disableBlend();
                GlStateManager.popMatrix();
            }
        }
    }

    protected boolean showCrosshair() {
        if (this.mc.gameSettings.showDebugInfo && !this.mc.player.hasReducedDebug() && !this.mc.gameSettings.reducedDebugInfo) {
            return false;
        } else if (this.mc.playerController.isSpectator()) {
            if (this.mc.pointedEntity != null) {
                return true;
            } else {
                if (this.mc.objectMouseOver != null && this.mc.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
                    BlockPos blockpos = this.mc.objectMouseOver.getBlockPos();

                    return this.mc.world.getTileEntity(blockpos) instanceof IInventory;
                }

                return false;
            }
        } else {
            return true;
        }
    }

    private void extractScoreboardSidebar(Scoreboard scoreboard, ScaledResolution scaledRes) {
        ScoreObjective teamObjective = null;
        ScorePlayerTeam team = scoreboard.getPlayersTeam(this.mc.player.getName());
        if (team != null) {
            int color = team.getChatFormat().getColorIndex();
            if (color >= 0) {
                teamObjective = scoreboard.getObjectiveInDisplaySlot(3 + color);
            }
        }

        ScoreObjective objective = teamObjective != null ? teamObjective : scoreboard.getObjectiveInDisplaySlot(1);
        if (objective != null) {
            VulkanTerrainPreview.scoreboardSidebar(scaledRes, () -> this.renderScoreboard(objective, scaledRes));
        }
    }

    private void renderScoreboard(ScoreObjective objective, ScaledResolution scaledRes) {
        Scoreboard scoreboard = objective.getScoreboard();
        Collection<Score> collection = scoreboard.getSortedScores(objective);
        List<Score> list = Lists.newArrayList(Iterables.filter(collection, p_apply_1_ -> p_apply_1_.getPlayerName() != null && !p_apply_1_.getPlayerName().startsWith("#")));

        if (list.size() > 15) {
            collection = Lists.newArrayList(Iterables.skip(list, collection.size() - 15));
        } else {
            collection = list;
        }

        int i = this.getFontRenderer().getStringWidth(objective.getDisplayName());

        for (Score score : collection) {
            ScorePlayerTeam scoreplayerteam = scoreboard.getPlayersTeam(score.getPlayerName());
            String s = ScorePlayerTeam.formatPlayerName(scoreplayerteam, score.getPlayerName()) + ": " + Formatting.RED + score.getScorePoints();
            i = Math.max(i, this.getFontRenderer().getStringWidth(s));
        }

        int i1 = collection.size() * this.getFontRenderer().FONT_HEIGHT;
        int j1 = scaledRes.getScaledHeight() / 2 + i1 / 3;
        int k1 = 3;
        int l1 = scaledRes.getScaledWidth() - i - k1;
        int j = 0;

        for (Score score1 : collection) {
            ++j;
            ScorePlayerTeam scoreplayerteam1 = scoreboard.getPlayersTeam(score1.getPlayerName());
            String s1 = ScorePlayerTeam.formatPlayerName(scoreplayerteam1, score1.getPlayerName());
            String s2 = Formatting.RED + "" + score1.getScorePoints();
            int k = j1 - j * this.getFontRenderer().FONT_HEIGHT;
            int l = scaledRes.getScaledWidth() - k1 + 2;
            drawScoreboardBackground(l1 - 2, k, l, k + this.getFontRenderer().FONT_HEIGHT, 0x50000000);
            this.getFontRenderer().drawString(s1, l1, k, 553648127);
            this.getFontRenderer().drawString(s2, l - this.getFontRenderer().getStringWidth(s2), k, 553648127);

            if (j == collection.size()) {
                String s3 = objective.getDisplayName();
                drawScoreboardBackground(l1 - 2, k - this.getFontRenderer().FONT_HEIGHT - 1, l, k - 1, 0x60000000);
                drawScoreboardBackground(l1 - 2, k - 1, l, k, 0x50000000);
                this.getFontRenderer().drawString(s3, l1 + i / 2 - this.getFontRenderer().getStringWidth(s3) / 2, k - this.getFontRenderer().FONT_HEIGHT, 553648127);
            }
        }
    }

    private static void drawScoreboardBackground(int left, int top, int right, int bottom, int color) {
        drawRect(left, top, right, bottom, color);
        VulkanTerrainPreview.submitHudFill(left, top, right, bottom, color,
                () -> drawRect(left, top, right, bottom, color));
    }

    private void renderPlayerStats(ScaledResolution scaledRes) {
        if (this.mc.getRenderViewEntity() instanceof EntityPlayer entityplayer) {
            int i = MathHelper.ceil(entityplayer.getHealth());
            boolean flag = this.healthUpdateCounter > this.updateCounter && (this.healthUpdateCounter - this.updateCounter) / 3L % 2L == 1L;

            if (i < this.playerHealth && entityplayer.hurtResistantTime > 0) {
                this.lastSystemTime = Minecraft.getSystemTime();
                this.healthUpdateCounter = (this.updateCounter + 20);
            } else if (i > this.playerHealth && entityplayer.hurtResistantTime > 0) {
                this.lastSystemTime = Minecraft.getSystemTime();
                this.healthUpdateCounter = (this.updateCounter + 10);
            }

            if (Minecraft.getSystemTime() - this.lastSystemTime > 1000L) {
                this.playerHealth = i;
                this.lastPlayerHealth = i;
                this.lastSystemTime = Minecraft.getSystemTime();
            }

            this.playerHealth = i;
            int j = this.lastPlayerHealth;
            this.rand.setSeed((this.updateCounter * 312871L));
            boolean flag1 = false;
            FoodStats foodstats = entityplayer.getFoodStats();
            int k = foodstats.getFoodLevel();
            int l = foodstats.getPrevFoodLevel();
            IAttributeInstance iattributeinstance = entityplayer.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH);
            int i1 = scaledRes.getScaledWidth() / 2 - 91;
            int j1 = scaledRes.getScaledWidth() / 2 + 91;
            int k1 = scaledRes.getScaledHeight() - 39;
            float f = (float) iattributeinstance.getAttributeValue();
            float f1 = entityplayer.getAbsorptionAmount();
            int l1 = MathHelper.ceil((f + f1) / 2.0F / 10.0F);
            int i2 = Math.max(10 - (l1 - 2), 3);
            int j2 = k1 - (l1 - 1) * i2 - 10;
            float f2 = f1;
            int k2 = entityplayer.getTotalArmorValue();
            int l2 = -1;

            if (entityplayer.isPotionActive(Potion.REGENERATION)) {
                l2 = this.updateCounter % MathHelper.ceil(f + 5.0F);
            }

            for (int i3 = 0; i3 < 10; ++i3) {
                if (k2 > 0) {
                    int j3 = i1 + i3 * 8;

                    if (i3 * 2 + 1 < k2) {
                        this.drawPlayerStat(scaledRes, j3, j2, 34, 9);
                    }

                    if (i3 * 2 + 1 == k2) {
                        this.drawPlayerStat(scaledRes, j3, j2, 25, 9);
                    }

                    if (i3 * 2 + 1 > k2) {
                        this.drawPlayerStat(scaledRes, j3, j2, 16, 9);
                    }
                }
            }

            for (int i6 = MathHelper.ceil((f + f1) / 2.0F) - 1; i6 >= 0; --i6) {
                int j6 = 16;

                if (entityplayer.isPotionActive(Potion.POISON)) {
                    j6 += 36;
                } else if (entityplayer.isPotionActive(Potion.WITHER)) {
                    j6 += 72;
                }

                int k3 = 0;

                if (flag) {
                    k3 = 1;
                }

                int l3 = MathHelper.ceil((i6 + 1) / 10.0F) - 1;
                int i4 = i1 + i6 % 10 * 8;
                int j4 = k1 - l3 * i2;

                if (i <= 4) {
                    j4 += this.rand.nextInt(2);
                }

                if (i6 == l2) {
                    j4 -= 2;
                }

                int k4 = 0;

                if (entityplayer.worldObj.getWorldInfo().isHardcoreModeEnabled()) {
                    k4 = 5;
                }

                this.drawPlayerStat(scaledRes, i4, j4, 16 + k3 * 9, 9 * k4);

                if (flag) {
                    if (i6 * 2 + 1 < j) {
                        this.drawPlayerStat(scaledRes, i4, j4, j6 + 54, 9 * k4);
                    }

                    if (i6 * 2 + 1 == j) {
                        this.drawPlayerStat(scaledRes, i4, j4, j6 + 63, 9 * k4);
                    }
                }

                if (f2 <= 0.0F) {
                    if (i6 * 2 + 1 < i) {
                        this.drawPlayerStat(scaledRes, i4, j4, j6 + 36, 9 * k4);
                    }

                    if (i6 * 2 + 1 == i) {
                        this.drawPlayerStat(scaledRes, i4, j4, j6 + 45, 9 * k4);
                    }
                } else {
                    if (f2 == f1 && f1 % 2.0F == 1.0F) {
                        this.drawPlayerStat(scaledRes, i4, j4, j6 + 153, 9 * k4);
                    } else {
                        this.drawPlayerStat(scaledRes, i4, j4, j6 + 144, 9 * k4);
                    }

                    f2 -= 2.0F;
                }
            }

            Entity entity = entityplayer.ridingEntity;

            if (entity == null) {
                for (int k6 = 0; k6 < 10; ++k6) {
                    int j7 = k1;
                    int l7 = 16;
                    int k8 = 0;

                    if (entityplayer.isPotionActive(Potion.HUNGER)) {
                        l7 += 36;
                        k8 = 13;
                    }

                    if (entityplayer.getFoodStats().getSaturationLevel() <= 0.0F && this.updateCounter % (k * 3 + 1) == 0) {
                        j7 = k1 + (this.rand.nextInt(3) - 1);
                    }

                    if (flag1) {
                        k8 = 1;
                    }

                    int j9 = j1 - k6 * 8 - 9;
                    this.drawPlayerStat(scaledRes, j9, j7, 16 + k8 * 9, 27);

                    if (flag1) {
                        if (k6 * 2 + 1 < l) {
                            this.drawPlayerStat(scaledRes, j9, j7, l7 + 54, 27);
                        }

                        if (k6 * 2 + 1 == l) {
                            this.drawPlayerStat(scaledRes, j9, j7, l7 + 63, 27);
                        }
                    }

                    if (k6 * 2 + 1 < k) {
                        this.drawPlayerStat(scaledRes, j9, j7, l7 + 36, 27);
                    }

                    if (k6 * 2 + 1 == k) {
                        this.drawPlayerStat(scaledRes, j9, j7, l7 + 45, 27);
                    }
                }
            } else if (entity instanceof EntityLivingBase entitylivingbase) {
                this.renderVehicleHealth(scaledRes, entitylivingbase, j1, k1);
            }

            if (entityplayer.isInsideOfMaterial(Material.WATER)) {
                int l6 = this.mc.player.getAir();
                int k7 = MathHelper.ceil((l6 - 2) * 10.0D / 300.0D);
                int i8 = MathHelper.ceil(l6 * 10.0D / 300.0D) - k7;

                for (int l8 = 0; l8 < k7 + i8; ++l8) {
                    if (l8 < k7) {
                        this.drawPlayerStat(scaledRes, j1 - l8 * 8 - 9, j2, 16, 18);
                    } else {
                        this.drawPlayerStat(scaledRes, j1 - l8 * 8 - 9, j2, 25, 18);
                    }
                }
            }
        }
    }

    private void renderVehicleHealth(ScaledResolution size, EntityLivingBase vehicle, int right, int y) {
        int health = (int) Math.ceil(vehicle.getHealth());
        int hearts = Math.min((int) (vehicle.getMaxHealth() + 0.5F) / 2, 30);

        for (int baseHealth = 0; hearts > 0; baseHealth += 20) {
            int rowHearts = Math.min(hearts, 10);
            hearts -= rowHearts;

            for (int i = 0; i < rowHearts; ++i) {
                int x = right - i * 8 - 9;
                this.drawPlayerStat(size, x, y, 52, 9);

                int halfHeartHealth = i * 2 + 1 + baseHealth;
                if (halfHeartHealth < health) {
                    this.drawPlayerStat(size, x, y, 88, 9);
                } else if (halfHeartHealth == health) {
                    this.drawPlayerStat(size, x, y, 97, 9);
                }
            }

            y -= 10;
        }
    }

    private void drawPlayerStat(ScaledResolution size, int x, int y, int u, int v) {
        VulkanTerrainPreview.submitPlayerStat(size, x, y, u, v, () -> this.drawTexturedModalRect(x, y, u, v, 9, 9));
        this.drawTexturedModalRect(x, y, u, v, 9, 9);
    }

    private void extractBossOverlay(ScaledResolution size) {
        this.bossOverlay.extractRenderState(size);
    }

    private void extractSleepOverlay(ScaledResolution size) {
        int sleepTimer = this.mc.player.getSleepTimer();
        if (sleepTimer <= 0) return;

        float amount = sleepTimer / 100.0F;
        if (amount > 1.0F) {
            amount = 1.0F - (sleepTimer - 100) / 10.0F;
        }

        int color = (int) (220.0F * amount) << 24 | 0x101020;
        GlStateManager.disableDepth();
        GlStateManager.disableAlpha();
        Runnable fill = () -> drawRect(0, 0, size.getScaledWidth(), size.getScaledHeight(), color);
        VulkanTerrainPreview.submitSleepOverlay(size, color, fill);
        fill.run();
        GlStateManager.enableAlpha();
        GlStateManager.enableDepth();
    }

    private void renderPumpkinOverlay(ScaledResolution scaledRes) {
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.disableAlpha();
        this.mc.getTextureManager().bindTexture(PUMPKIN_BLUR_TEX_PATH);
        Tessellator tessellator = Tessellator.get();
        WorldRenderer worldrenderer = tessellator.getWorldRenderer();
        worldrenderer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        worldrenderer.pos(0.0D, scaledRes.getScaledHeight(), -90.0D).tex(0.0D, 1.0D).endVertex();
        worldrenderer.pos(scaledRes.getScaledWidth(), scaledRes.getScaledHeight(), -90.0D).tex(1.0D, 1.0D).endVertex();
        worldrenderer.pos(scaledRes.getScaledWidth(), 0.0D, -90.0D).tex(1.0D, 0.0D).endVertex();
        worldrenderer.pos(0.0D, 0.0D, -90.0D).tex(0.0D, 0.0D).endVertex();
        VulkanTerrainPreview.submitPumpkinOverlay(scaledRes, worldrenderer);
        tessellator.draw();
        GlStateManager.depthMask(true);
        GlStateManager.enableDepth();
        GlStateManager.enableAlpha();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private void renderVignette(float lightLevel, ScaledResolution scaledRes) {
        if (!Config.isVignetteEnabled()) {
            GlStateManager.enableDepth();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        } else {
            lightLevel = 1.0F - lightLevel;
            lightLevel = Math.clamp(lightLevel, 0.0F, 1.0F);
            WorldBorder worldborder = this.mc.world.getWorldBorder();
            float f = (float) worldborder.getClosestDistance(this.mc.player);
            double d0 = Math.min(worldborder.getResizeSpeed() * worldborder.getWarningTime() * 1000.0D, Math.abs(worldborder.getTargetSize() - worldborder.getDiameter()));
            double d1 = Math.max(worldborder.getWarningDistance(), d0);

            if (f < d1) {
                f = 1.0F - (float) (f / d1);
            } else {
                f = 0.0F;
            }

            this.prevVignetteBrightness = (float) (this.prevVignetteBrightness + (lightLevel - this.prevVignetteBrightness) * 0.01D);
            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
            GlStateManager.tryBlendFuncSeparate(GL11.GL_ZERO, GL11.GL_ONE_MINUS_SRC_COLOR, GL11.GL_ONE, GL11.GL_ZERO);

            float red = f > 0.0F ? 0.0F : this.prevVignetteBrightness;
            float greenBlue = f > 0.0F ? f : this.prevVignetteBrightness;
            GlStateManager.color(red, greenBlue, greenBlue, 1.0F);

            this.mc.getTextureManager().bindTexture(VIGNETTE_TEX_PATH);
            Tessellator tessellator = Tessellator.get();
            WorldRenderer worldrenderer = tessellator.getWorldRenderer();
            worldrenderer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
            worldrenderer.pos(0.0D, scaledRes.getScaledHeight(), -90.0D).tex(0.0D, 1.0D).endVertex();
            worldrenderer.pos(scaledRes.getScaledWidth(), scaledRes.getScaledHeight(), -90.0D).tex(1.0D, 1.0D).endVertex();
            worldrenderer.pos(scaledRes.getScaledWidth(), 0.0D, -90.0D).tex(1.0D, 0.0D).endVertex();
            worldrenderer.pos(0.0D, 0.0D, -90.0D).tex(0.0D, 0.0D).endVertex();
            VulkanTerrainPreview.submitVignette(scaledRes, red, greenBlue, worldrenderer);
            tessellator.draw();
            GlStateManager.depthMask(true);
            GlStateManager.enableDepth();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        }
    }

    private void renderPortal(float timeInPortal, ScaledResolution scaledRes) {
        if (timeInPortal < 1.0F) {
            timeInPortal = timeInPortal * timeInPortal;
            timeInPortal = timeInPortal * timeInPortal;
            timeInPortal = timeInPortal * 0.8F + 0.2F;
        }

        GlStateManager.disableAlpha();
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.color(1.0F, 1.0F, 1.0F, timeInPortal);
        this.mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        TextureAtlasSprite textureatlassprite = this.mc.getBlockRendererDispatcher().getBlockModelShapes().getTexture(Blocks.PORTAL.getDefaultState());
        float f = textureatlassprite.getMinU();
        float f1 = textureatlassprite.getMinV();
        float f2 = textureatlassprite.getMaxU();
        float f3 = textureatlassprite.getMaxV();
        Tessellator tessellator = Tessellator.get();
        WorldRenderer worldrenderer = tessellator.getWorldRenderer();
        worldrenderer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        worldrenderer.pos(0.0D, scaledRes.getScaledHeight(), -90.0D).tex(f, f3).endVertex();
        worldrenderer.pos(scaledRes.getScaledWidth(), scaledRes.getScaledHeight(), -90.0D).tex(f2, f3).endVertex();
        worldrenderer.pos(scaledRes.getScaledWidth(), 0.0D, -90.0D).tex(f2, f1).endVertex();
        worldrenderer.pos(0.0D, 0.0D, -90.0D).tex(f, f1).endVertex();
        VulkanTerrainPreview.submitPortalOverlay(scaledRes, textureatlassprite, timeInPortal, worldrenderer);
        tessellator.draw();
        GlStateManager.depthMask(true);
        GlStateManager.enableDepth();
        GlStateManager.enableAlpha();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private void renderHotbarItem(int index, int xPos, int yPos, float partialTicks, EntityPlayer player, ScaledResolution size) {
        ItemStack itemstack = player.inventory.mainInventory[index];

        if (itemstack != null) {
            float f = itemstack.animationsToGo - partialTicks;

            if (f > 0.0F) {
                GlStateManager.pushMatrix();
                float f1 = 1.0F + f / 5.0F;
                GlStateManager.translate((xPos + 8), (yPos + 12), 0.0F);
                GlStateManager.scale(1.0F / f1, (f1 + 1.0F) / 2.0F, 1.0F);
                GlStateManager.translate((-(xPos + 8)), (-(yPos + 12)), 0.0F);
            }

            VulkanTerrainPreview.withHotbarItem(() -> this.itemRenderer.renderItemAndEffectIntoGUI(itemstack, xPos, yPos));

            if (f > 0.0F) {
                GlStateManager.popMatrix();
            }

            VulkanTerrainPreview.itemDecorations(size,
                    () -> this.itemRenderer.renderItemOverlays(this.mc.fontRendererObj, itemstack, xPos, yPos));
        }
    }

    public void updateTick() {
        if (this.recordPlayingUpFor > 0) {
            --this.recordPlayingUpFor;
        }

        if (this.titlesTimer > 0) {
            --this.titlesTimer;

            if (this.titlesTimer <= 0) {
                this.displayedTitle = "";
                this.displayedSubTitle = "";
            }
        }

        ++this.updateCounter;

        if (this.mc.player != null) {
            ItemStack itemstack = this.mc.player.inventory.getCurrentItem();

            if (itemstack == null) {
                this.remainingHighlightTicks = 0;
            } else if (this.highlightingItemStack != null && itemstack.getItem() == this.highlightingItemStack.getItem() && ItemStack.areItemStackTagsEqual(itemstack, this.highlightingItemStack) && (itemstack.isItemStackDamageable() || itemstack.getMetadata() == this.highlightingItemStack.getMetadata())) {
                if (this.remainingHighlightTicks > 0) {
                    --this.remainingHighlightTicks;
                }
            } else {
                this.remainingHighlightTicks = 40;
            }

            this.highlightingItemStack = itemstack;
        }
    }

    public void setRecordPlayingMessage(String recordName) {
        this.setRecordPlaying(I18n.format("record.nowPlaying", recordName), true);
    }

    public void setRecordPlaying(String message, boolean isPlaying) {
        this.recordPlaying = message;
        this.recordPlayingUpFor = 60;
        this.recordIsPlaying = isPlaying;
    }

    public void displayTitle(String title, String subTitle, int timeFadeIn, int displayTime, int timeFadeOut) {
        if (title == null && subTitle == null && timeFadeIn < 0 && displayTime < 0 && timeFadeOut < 0) {
            this.displayedTitle = "";
            this.displayedSubTitle = "";
            this.titlesTimer = 0;
        } else if (title != null) {
            this.displayedTitle = title;
            this.titlesTimer = this.titleFadeIn + this.titleDisplayTime + this.titleFadeOut;
        } else if (subTitle != null) {
            this.displayedSubTitle = subTitle;
        } else {
            if (timeFadeIn >= 0) {
                this.titleFadeIn = timeFadeIn;
            }

            if (displayTime >= 0) {
                this.titleDisplayTime = displayTime;
            }

            if (timeFadeOut >= 0) {
                this.titleFadeOut = timeFadeOut;
            }

            if (this.titlesTimer > 0) {
                this.titlesTimer = this.titleFadeIn + this.titleDisplayTime + this.titleFadeOut;
            }
        }
    }

    public void setRecordPlaying(IChatComponent component, boolean isPlaying) {
        this.setRecordPlaying(component.getUnformattedText(), isPlaying);
    }

    public GuiNewChat getChatGUI() {
        return this.persistantChatGUI;
    }

    public int getUpdateCounter() {
        return this.updateCounter;
    }

    public FontRenderer getFontRenderer() {
        return this.mc.fontRendererObj;
    }

    public GuiSpectator getSpectatorGui() {
        return this.spectatorGui;
    }

    public GuiPlayerTabOverlay getTabList() {
        return this.overlayPlayerList;
    }

    public void resetPlayersOverlayFooterHeader() {
        this.overlayPlayerList.resetFooterHeader();
    }
}
