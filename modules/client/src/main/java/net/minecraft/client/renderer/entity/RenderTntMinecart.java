package net.minecraft.client.renderer.entity;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.item.EntityMinecartTNT;
import net.minecraft.init.Blocks;
import net.radiant.render.vulkan.VulkanTerrainPreview;
import org.lwjgl.opengl.GL11;

public class RenderTntMinecart extends RenderMinecart<EntityMinecartTNT> {
    public RenderTntMinecart(RenderManager renderManagerIn) {
        super(renderManagerIn);
    }

    @Override
    protected void func_180560_a(EntityMinecartTNT minecart, float partialTicks, IBlockState state) {
        int i = minecart.getFuseTicks();

        if (i > -1 && i - partialTicks + 1.0F < 10.0F) {
            float f = 1.0F - (i - partialTicks + 1.0F) / 10.0F;
            f = Math.clamp(f, 0.0F, 1.0F);
            f = f * f;
            f = f * f;
            float f1 = 1.0F + f * 0.3F;
            GlStateManager.scale(f1, f1, f1);
        }

        super.func_180560_a(minecart, partialTicks, state);

        if (i > -1 && i / 5 % 2 == 0) {
            BlockRendererDispatcher blockrendererdispatcher = Minecraft.get().getBlockRendererDispatcher();
            GlStateManager.disableTexture2D();
            GlStateManager.disableLighting();
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_DST_ALPHA);
            GlStateManager.color(1.0F, 1.0F, 1.0F, (1.0F - (i - partialTicks + 1.0F) / 100.0F) * 0.8F);
            GlStateManager.pushMatrix();
            VulkanTerrainPreview.withMinecartContents(() ->
                    blockrendererdispatcher.renderBlockBrightness(Blocks.TNT.getDefaultState(), 1.0F));
            GlStateManager.popMatrix();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.disableBlend();
            GlStateManager.enableLighting();
            GlStateManager.enableTexture2D();
        }
    }
}
