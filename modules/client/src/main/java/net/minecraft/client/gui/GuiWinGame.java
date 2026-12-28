package net.minecraft.client.gui;

import net.minecraft.client.audio.MusicTicker;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.network.packet.impl.play.client.C16PacketClientStatus;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.chat.Formatting;
import net.radiant.render.vulkan.VulkanTerrainPreview;
import org.lwjgl.opengl.GL11;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class GuiWinGame extends GuiScreen {
    private static final Logger LOGGER = LoggerFactory.getLogger(GuiWinGame.class);
    private static final ResourceLocation MINECRAFT_LOGO = new ResourceLocation("textures/gui/title/minecraft.png");
    private static final int TEXT_WIDTH = 274;
    private static final ResourceLocation VIGNETTE_TEXTURE = new ResourceLocation("textures/misc/vignette.png");
    private int field_146581_h;
    private List<String> field_146582_i;
    private int field_146579_r;
    private final float field_146578_s = 0.5F;

    @Override
    public void updateScreen() {
        MusicTicker musicticker = this.mc.getMusicTicker();
        SoundHandler soundhandler = this.mc.getSoundHandler();

        if (this.field_146581_h == 0) {
            musicticker.func_181557_a();
            musicticker.func_181558_a(MusicTicker.MusicType.CREDITS);
            soundhandler.resumeSounds();
        }

        soundhandler.update();
        ++this.field_146581_h;
        float f = (this.field_146579_r + this.height + this.height + 24) / this.field_146578_s;

        if (this.field_146581_h > f) {
            this.sendRespawnPacket();
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == 1) {
            this.sendRespawnPacket();
        }
    }

    private void sendRespawnPacket() {
        this.mc.player.sendQueue.addToSendQueue(new C16PacketClientStatus(C16PacketClientStatus.EnumState.PERFORM_RESPAWN));
        this.mc.displayGuiScreen(null);
    }

    @Override
    public void initGui() {
        if (this.field_146582_i == null) {
            this.field_146582_i = new ArrayList<>();

            try {
                String s;
                String s1 = "" + Formatting.WHITE + Formatting.OBFUSCATED + Formatting.GREEN + Formatting.AQUA;
                InputStream inputstream = this.mc.getResourceManager().getResource(new ResourceLocation("texts/end.txt")).getInputStream();
                BufferedReader bufferedreader = new BufferedReader(new InputStreamReader(inputstream, StandardCharsets.UTF_8));
                Random random = new Random(8124371L);

                while ((s = bufferedreader.readLine()) != null) {
                    String s2;
                    String s3;

                    for (s = s.replaceAll("PLAYERNAME", this.mc.getSession().username()); s.contains(s1); s = s2 + Formatting.WHITE + Formatting.OBFUSCATED + "XXXXXXXX".substring(0, random.nextInt(4) + 3) + s3) {
                        int j = s.indexOf(s1);
                        s2 = s.substring(0, j);
                        s3 = s.substring(j + s1.length());
                    }

                    this.field_146582_i.addAll(this.mc.fontRendererObj.listFormattedStringToWidth(s, TEXT_WIDTH));
                    this.field_146582_i.add("");
                }

                inputstream.close();

                for (int k = 0; k < 8; ++k) {
                    this.field_146582_i.add("");
                }

                inputstream = this.mc.getResourceManager().getResource(new ResourceLocation("texts/credits.txt")).getInputStream();
                bufferedreader = new BufferedReader(new InputStreamReader(inputstream, StandardCharsets.UTF_8));

                while ((s = bufferedreader.readLine()) != null) {
                    s = s.replaceAll("PLAYERNAME", this.mc.getSession().username());
                    s = s.replace("\t", "    ");
                    this.field_146582_i.addAll(this.mc.fontRendererObj.listFormattedStringToWidth(s, TEXT_WIDTH));
                    this.field_146582_i.add("");
                }

                inputstream.close();
                this.field_146579_r = this.field_146582_i.size() * 12;
            } catch (Exception exception) {
                LOGGER.error("Couldn't load credits", exception);
            }
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        float time = this.field_146581_h + partialTicks;
        float scroll = time * this.field_146578_s;
        VulkanTerrainPreview.extractScreenBackgroundWidget(() -> this.extractBackground(time, scroll));

        int left = this.width / 2 - TEXT_WIDTH / 2;
        int logoY = this.height + 50;
        GlStateManager.pushMatrix();
        GlStateManager.translate(0.0F, -scroll, 0.0F);
        VulkanTerrainPreview.extractScreenContent(-scroll, 1.0F, () -> {
            this.extractLogo(left, logoY);
            this.extractLines(left, logoY + 200, -scroll);
        });
        GlStateManager.popMatrix();

        this.extractVignette();
        VulkanTerrainPreview.extractScreenContent(() -> super.drawScreen(mouseX, mouseY, partialTicks));
    }

    private void extractBackground(float time, float scroll) {
        this.mc.getTextureManager().bindTexture(Gui.OPTIONS_BACKGROUND);
        float offset = -scroll * 0.5F;
        float maxU = this.width / 64.0F;
        float topV = (this.height + offset) / 64.0F;
        float bottomV = offset / 64.0F;
        float duration = (this.field_146579_r + this.height + this.height + 24) / this.field_146578_s;
        float fade = Math.min(1.0F, Math.min(time * 0.02F, (duration - 20.0F - time) * 0.005F));
        int shade = (int) (fade * fade * 96.0F / 255.0F * 255.0F) & 255;

        Tessellator tessellator = Tessellator.get();
        WorldRenderer mesh = tessellator.getWorldRenderer();
        mesh.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        mesh.pos(0, this.height, this.zLevel).tex(0, bottomV).color(shade, shade, shade, 255).endVertex();
        mesh.pos(this.width, this.height, this.zLevel).tex(maxU, bottomV).color(shade, shade, shade, 255).endVertex();
        mesh.pos(this.width, 0, this.zLevel).tex(maxU, topV).color(shade, shade, shade, 255).endVertex();
        mesh.pos(0, 0, this.zLevel).tex(0, topV).color(shade, shade, shade, 255).endVertex();
        VulkanTerrainPreview.submitScreenBackgroundQuad(mesh, this.width, this.height, 0, topV, maxU, bottomV,
                0xFF000000 | shade << 16 | shade << 8 | shade);
        tessellator.draw();
    }

    private void extractLogo(int left, int y) {
        this.mc.getTextureManager().bindTexture(MINECRAFT_LOGO);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        drawModalRectWithCustomSizedTexture(left, y, 0, 0, 155, 44, 256, 256);
        drawModalRectWithCustomSizedTexture(left + 155, y, 0, 45, 155, 44, 256, 256);
    }

    private void extractLines(int left, int y, float offset) {
        for (int line = 0; line < this.field_146582_i.size(); ++line, y += 12) {
            float visibleY = y + offset;
            if (visibleY + 12.0F + 8.0F <= 0.0F || visibleY >= this.height) continue;

            if (line == this.field_146582_i.size() - 1) {
                float diff = visibleY - (this.height / 2 - 6);
                if (diff < 0.0F) {
                    GlStateManager.translate(0.0F, -diff, 0.0F);
                    int lastLine = line;
                    int lastY = y;
                    VulkanTerrainPreview.extractScreenContent(offset - diff, 1.0F,
                            () -> this.drawCreditsLine(lastLine, left, lastY));
                    return;
                }
            }
            this.drawCreditsLine(line, left, y);
        }
    }

    private void drawCreditsLine(int line, int left, int y) {
        String text = this.field_146582_i.get(line);
        if (text.startsWith("[C]")) {
            String centered = text.substring(3);
            this.fontRendererObj.drawStringWithShadow(centered,
                    left + (TEXT_WIDTH - this.fontRendererObj.getStringWidth(centered)) / 2, y, 16777215);
        } else {
            this.fontRendererObj.fontRandom.setSeed(line * 4238972211L + this.field_146581_h / 4);
            this.fontRendererObj.drawStringWithShadow(text, left, y, 16777215);
        }
    }

    private void extractVignette() {
        this.mc.getTextureManager().bindTexture(VIGNETTE_TEXTURE);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_ZERO, GL11.GL_ONE_MINUS_SRC_COLOR);
        Tessellator tessellator = Tessellator.get();
        WorldRenderer mesh = tessellator.getWorldRenderer();
        mesh.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        mesh.pos(0, this.height, this.zLevel).tex(0, 1).color(255, 255, 255, 255).endVertex();
        mesh.pos(this.width, this.height, this.zLevel).tex(1, 1).color(255, 255, 255, 255).endVertex();
        mesh.pos(this.width, 0, this.zLevel).tex(1, 0).color(255, 255, 255, 255).endVertex();
        mesh.pos(0, 0, this.zLevel).tex(0, 0).color(255, 255, 255, 255).endVertex();
        VulkanTerrainPreview.submitCreditsVignette(mesh, this.width, this.height);
        tessellator.draw();
        GlStateManager.disableBlend();
    }
}
