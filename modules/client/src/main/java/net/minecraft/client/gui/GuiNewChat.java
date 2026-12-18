package net.minecraft.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.chat.ChatComponentText;
import net.minecraft.util.chat.IChatComponent;
import net.minecraft.util.math.MathHelper;
import net.radiant.render.vulkan.VulkanTerrainPreview;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class GuiNewChat extends Gui {
    private static final Logger LOGGER = LoggerFactory.getLogger(GuiNewChat.class);
    private final Minecraft mc;
    private final List<String> sentMessages = new ArrayList<>();
    private final List<ChatLine> chatLines = new ArrayList<>();
    private final List<ChatLine> drawnChatLines = new ArrayList<>();
    private int scrollPos;
    private boolean isScrolled;

    public GuiNewChat(Minecraft mcIn) {
        this.mc = mcIn;
    }

    public void drawChat(ScaledResolution size, int updateCounter) {
        if (this.mc.gameSettings.chatVisibility == EntityPlayer.ChatVisibility.HIDDEN || this.drawnChatLines.isEmpty()) {
            return;
        }

        float scale = this.getChatScale();
        int bottom = size.getScaledHeight() - 28;
        GlStateManager.pushMatrix();
        GlStateManager.translate(2.0F, bottom, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);
        try {
            VulkanTerrainPreview.chat(size, 2.0F, bottom, scale, () -> {
                boolean focused = this.getChatOpen();
                int visibleLines = this.drawChatLines(updateCounter, focused, scale);
                if (focused) this.drawScrollbar(size, bottom, scale, visibleLines);
            });
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private int drawChatLines(int updateCounter, boolean focused, float scale) {
        int lineLimit = this.getLineCount();
        int width = MathHelper.ceil(this.getChatWidth() / scale);
        float opacity = this.mc.gameSettings.chatOpacity * 0.9F + 0.1F;
        int visibleLines = 0;

        for (int row = 0; row < lineLimit && row + this.scrollPos < this.drawnChatLines.size(); row++) {
            ChatLine line = this.drawnChatLines.get(row + this.scrollPos);
            if (line == null) continue;

            int age = updateCounter - line.getUpdatedCounter();
            if (age >= 200 && !focused) continue;

            double fade = Math.clamp((1.0D - age / 200.0D) * 10.0D, 0.0D, 1.0D);
            int alpha = focused ? 255 : (int) (255.0D * (fade * fade));
            alpha = (int) (alpha * opacity);
            visibleLines++;
            if (alpha <= 3) continue;

            int y = -row * 9;
            drawChatFill(0, y - 9, width + 4, y, alpha / 2 << 24);
            GlStateManager.enableBlend();
            this.mc.fontRendererObj.drawStringWithShadow(line.getChatComponent().getFormattedText(),
                    0, y - 8, 0x00ffffff | (alpha << 24));
            GlStateManager.disableAlpha();
            GlStateManager.disableBlend();
        }
        return visibleLines;
    }

    private void drawScrollbar(ScaledResolution size, int bottom, float scale, int visibleLines) {
        int totalLines = this.drawnChatLines.size();
        if (totalLines == visibleLines) return;

        int heightPerLine = this.mc.fontRendererObj.FONT_HEIGHT + 1;
        int visibleHeight = visibleLines * heightPerLine;
        int offset = this.scrollPos * visibleHeight / totalLines;
        int height = visibleHeight * visibleHeight / (totalLines * heightPerLine);
        int alpha = (offset > 0 ? 170 : 96) << 24;
        int color = this.isScrolled ? 13382451 : 3355562;
        GlStateManager.translate(-3.0F, 0.0F, 0.0F);
        VulkanTerrainPreview.chat(size, 2.0F - 3.0F * scale, bottom, scale, () -> {
            drawChatFill(0, -offset, 2, -offset - height, color | alpha);
            drawChatFill(2, -offset, 1, -offset - height, 13421772 | alpha);
        });
    }

    private static void drawChatFill(int left, int top, int right, int bottom, int color) {
        drawRect(left, top, right, bottom, color);
        VulkanTerrainPreview.submitHudFill(left, top, right, bottom, color,
                () -> drawRect(left, top, right, bottom, color));
    }

    public void clearChatMessages() {
        this.drawnChatLines.clear();
        this.chatLines.clear();
        this.sentMessages.clear();
    }

    public void printChatMessage(IChatComponent chatComponent) {
        this.printChatMessageWithOptionalDeletion(chatComponent, 0);
    }

    public void printChatMessageWithOptionalDeletion(IChatComponent chatComponent, int chatLineId) {
        this.setChatLine(chatComponent, chatLineId, this.mc.ingameGUI.getUpdateCounter(), false);
        LOGGER.info("[CHAT] {}", chatComponent.getUnformattedText());
    }

    private void setChatLine(IChatComponent chatComponent, int chatLineId, int updateCounter, boolean displayOnly) {
        if (chatLineId != 0) {
            this.deleteChatLine(chatLineId);
        }

        int i = MathHelper.floor(this.getChatWidth() / this.getChatScale());
        List<IChatComponent> list = GuiUtilRenderComponents.splitText(chatComponent, i, this.mc.fontRendererObj, false, false);
        boolean flag = this.getChatOpen();

        for (IChatComponent ichatcomponent : list) {
            if (flag && this.scrollPos > 0) {
                this.isScrolled = true;
                this.scroll(1);
            }

            this.drawnChatLines.addFirst(new ChatLine(updateCounter, ichatcomponent, chatLineId));
        }

        while (this.drawnChatLines.size() > 100) {
            this.drawnChatLines.removeLast();
        }

        if (!displayOnly) {
            this.chatLines.addFirst(new ChatLine(updateCounter, chatComponent, chatLineId));

            while (this.chatLines.size() > 100) {
                this.chatLines.removeLast();
            }
        }
    }

    public void refreshChat() {
        this.drawnChatLines.clear();
        this.resetScroll();

        for (int i = this.chatLines.size() - 1; i >= 0; --i) {
            ChatLine chatline = this.chatLines.get(i);
            this.setChatLine(chatline.getChatComponent(), chatline.getChatLineID(), chatline.getUpdatedCounter(), true);
        }
    }

    public List<String> getSentMessages() {
        return this.sentMessages;
    }

    public void addToSentMessages(String message) {
        if (this.sentMessages.isEmpty() || !this.sentMessages.getLast().equals(message)) {
            this.sentMessages.add(message);
        }
    }

    public void resetScroll() {
        this.scrollPos = 0;
        this.isScrolled = false;
    }

    public void scroll(int amount) {
        this.scrollPos += amount;
        int i = this.drawnChatLines.size();

        if (this.scrollPos > i - this.getLineCount()) {
            this.scrollPos = i - this.getLineCount();
        }

        if (this.scrollPos <= 0) {
            this.scrollPos = 0;
            this.isScrolled = false;
        }
    }

    public IChatComponent getChatComponent(int mouseX, int mouseY) {
        if (this.getChatOpen()) {
            ScaledResolution scaledRes = new ScaledResolution(this.mc);
            int i = scaledRes.getScaleFactor();
            float f = this.getChatScale();
            int j = mouseX / i - 3;
            int k = mouseY / i - 27;
            j = MathHelper.floor(j / f);
            k = MathHelper.floor(k / f);

            if (j >= 0 && k >= 0) {
                int l = Math.min(this.getLineCount(), this.drawnChatLines.size());

                if (j <= MathHelper.floor(this.getChatWidth() / this.getChatScale()) && k < this.mc.fontRendererObj.FONT_HEIGHT * l + l) {
                    int i1 = k / this.mc.fontRendererObj.FONT_HEIGHT + this.scrollPos;

                    if (i1 >= 0 && i1 < this.drawnChatLines.size()) {
                        ChatLine chatline = this.drawnChatLines.get(i1);
                        int j1 = 0;

                        for (IChatComponent chatComponent : chatline.getChatComponent()) {
                            if (chatComponent instanceof ChatComponentText textComponent) {
                                j1 += this.mc.fontRendererObj.getStringWidth(GuiUtilRenderComponents.func_178909_a(textComponent.getChatComponentText_TextValue(), false));

                                if (j1 > j) {
                                    return chatComponent;
                                }
                            }
                        }
                    }

                }
            }
        }

        return null;
    }

    public boolean getChatOpen() {
        return this.mc.currentScreen instanceof GuiChat;
    }

    public void deleteChatLine(int id) {
        Iterator<ChatLine> iterator = this.drawnChatLines.iterator();

        while (iterator.hasNext()) {
            ChatLine chatline = iterator.next();

            if (chatline.getChatLineID() == id) {
                iterator.remove();
            }
        }

        iterator = this.chatLines.iterator();

        while (iterator.hasNext()) {
            ChatLine chatline1 = iterator.next();

            if (chatline1.getChatLineID() == id) {
                iterator.remove();
                break;
            }
        }
    }

    public int getChatWidth() {
        return calculateChatboxWidth(this.mc.gameSettings.chatWidth);
    }

    public int getChatHeight() {
        return calculateChatboxHeight(this.getChatOpen() ? this.mc.gameSettings.chatHeightFocused : this.mc.gameSettings.chatHeightUnfocused);
    }

    public float getChatScale() {
        return this.mc.gameSettings.chatScale;
    }

    public static int calculateChatboxWidth(float scale) {
        int i = 320;
        int j = 40;
        return MathHelper.floor(scale * (i - j) + j);
    }

    public static int calculateChatboxHeight(float scale) {
        int i = 180;
        int j = 20;
        return MathHelper.floor(scale * (i - j) + j);
    }

    public int getLineCount() {
        return this.getChatHeight() / 9;
    }
}
