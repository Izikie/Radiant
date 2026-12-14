package net.minecraft.client.renderer;

import net.minecraft.util.math.AxisAlignedBB;
import net.radiant.render.vulkan.VulkanTerrainPreview;

import java.util.function.Consumer;

final class DebugCrosshairRenderer {
    private static final double THICKNESS = 1.0E-4D;
    private static final AxisAlignedBB X_AXIS = new AxisAlignedBB(0, 0, 0, 0.005D, THICKNESS, THICKNESS);
    private static final AxisAlignedBB Y_AXIS = new AxisAlignedBB(0, 0, 0, THICKNESS, 0.0033D, THICKNESS);
    private static final AxisAlignedBB Z_AXIS = new AxisAlignedBB(0, 0, 0, THICKNESS, THICKNESS, 0.005D);

    static void render() {
        VulkanTerrainPreview.drawDebugCrosshair(DebugCrosshairRenderer::drawAxes);
    }

    private static void drawAxes(Consumer<WorldRenderer> lines) {
        RenderGlobal.drawOutlinedBoundingBox(X_AXIS, 255, 0, 0, 255, lines);
        RenderGlobal.drawOutlinedBoundingBox(Z_AXIS, 0, 0, 255, 255, lines);
        RenderGlobal.drawOutlinedBoundingBox(Y_AXIS, 0, 255, 0, 255, lines);
    }
}
