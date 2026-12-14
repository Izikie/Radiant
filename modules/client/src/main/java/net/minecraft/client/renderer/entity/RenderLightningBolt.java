package net.minecraft.client.renderer.entity;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.util.ResourceLocation;
import net.radiant.render.vulkan.VulkanTerrainPreview;
import org.lwjgl.opengl.GL11;

import java.util.Random;

public class RenderLightningBolt extends Render<EntityLightningBolt> {
    private static final int TRUNK_SEGMENTS = 8;
    private static final int BRANCH_COUNT = 3;
    private static final int BRANCH_SEGMENTS = 3;
    private static final int LAYER_COUNT = 4;

    public RenderLightningBolt(RenderManager renderManagerIn) {
        super(renderManagerIn);
    }

    @Override
    public void doRender(EntityLightningBolt entity, double x, double y, double z, float entityYaw, float partialTicks) {
        Tessellator tessellator = Tessellator.get();
        WorldRenderer worldrenderer = tessellator.getWorldRenderer();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        var lightning = VulkanTerrainPreview.beginLightning(LAYER_COUNT * (TRUNK_SEGMENTS + (BRANCH_COUNT - 1) * BRANCH_SEGMENTS));
        double[] adouble = new double[TRUNK_SEGMENTS];
        double[] adouble1 = new double[TRUNK_SEGMENTS];
        double d0 = 0.0D;
        double d1 = 0.0D;
        Random random = new Random(entity.boltVertex);

        for (int i = TRUNK_SEGMENTS - 1; i >= 0; --i) {
            adouble[i] = d0;
            adouble1[i] = d1;
            d0 += (random.nextInt(11) - 5);
            d1 += (random.nextInt(11) - 5);
        }

        for (int k1 = 0; k1 < LAYER_COUNT; ++k1) {
            Random random1 = new Random(entity.boltVertex);

            for (int j = 0; j < BRANCH_COUNT; ++j) {
                int k = TRUNK_SEGMENTS - 1 - j;
                int l = j == 0 ? 0 : k - BRANCH_SEGMENTS + 1;

                double d2 = adouble[k] - d0;
                double d3 = adouble1[k] - d1;

                for (int i1 = k; i1 >= l; --i1) {
                    double d4 = d2;
                    double d5 = d3;

                    if (j == 0) {
                        d2 += (random1.nextInt(11) - 5);
                        d3 += (random1.nextInt(11) - 5);
                    } else {
                        d2 += (random1.nextInt(31) - 15);
                        d3 += (random1.nextInt(31) - 15);
                    }

                    worldrenderer.begin(GL11.GL_TRIANGLE_STRIP, DefaultVertexFormats.POSITION_COLOR);
                    double d6 = 0.1D + k1 * 0.2D;

                    if (j == 0) {
                        d6 *= i1 * 0.1D + 1.0D;
                    }

                    double d7 = 0.1D + k1 * 0.2D;

                    if (j == 0) {
                        d7 *= (i1 - 1) * 0.1D + 1.0D;
                    }

                    for (int j1 = 0; j1 < 5; ++j1) {
                        double d8 = x + 0.5D - d6;
                        double d9 = z + 0.5D - d6;

                        if (j1 == 1 || j1 == 2) {
                            d8 += d6 * 2.0D;
                        }

                        if (j1 == 2 || j1 == 3) {
                            d9 += d6 * 2.0D;
                        }

                        double d10 = x + 0.5D - d7;
                        double d11 = z + 0.5D - d7;

                        if (j1 == 1 || j1 == 2) {
                            d10 += d7 * 2.0D;
                        }

                        if (j1 == 2 || j1 == 3) {
                            d11 += d7 * 2.0D;
                        }

                        worldrenderer.pos(d10 + d2, y + (i1 * 16), d11 + d3).color(0.45F, 0.45F, 0.5F, 0.3F).endVertex();
                        worldrenderer.pos(d8 + d4, y + ((i1 + 1) * 16), d9 + d5).color(0.45F, 0.45F, 0.5F, 0.3F).endVertex();
                    }

                    if (lightning != null) lightning.addSegment(worldrenderer);
                    tessellator.draw();
                }
            }
        }

        if (lightning != null) lightning.submit();
        GlStateManager.disableBlend();
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityLightningBolt entity) {
        return null;
    }
}
