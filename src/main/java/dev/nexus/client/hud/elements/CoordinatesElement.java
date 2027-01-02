package dev.nexus.client.hud.elements;

import dev.nexus.client.hud.AbstractHudElement;
import dev.nexus.client.hud.HudRenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class CoordinatesElement extends AbstractHudElement {
    private String xValue = "X: -- ";
    private String yValue = "Y: -- ";
    private String zValue = "Z: --";
    public CoordinatesElement(int x, int y) { super("coordinates", "Coordinates", false, x, y); }
    @Override public void update(Minecraft mc) {
        if (mc.player == null) {
            xValue = "X: -- "; yValue = "Y: -- "; zValue = "Z: --";
        } else {
            var p = mc.player.blockPosition();
            xValue = "X: " + p.getX() + " ";
            yValue = "Y: " + p.getY() + " ";
            zValue = "Z: " + p.getZ();
        }
    }
    @Override public int getWidth(Minecraft mc) {
        return HudRenderUtil.width(mc, xValue) + HudRenderUtil.width(mc, yValue) + HudRenderUtil.width(mc, zValue);
    }
    @Override public int getHeight(Minecraft mc) { return 10; }
    @Override public void render(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                                 float scale, float opacity) {
        HudRenderUtil.text(gfx, mc, xValue, x, y, 0xFFFF7777, opacity);
        int x2 = x + HudRenderUtil.width(mc, xValue);
        HudRenderUtil.text(gfx, mc, yValue, x2, y, 0xFF7CDE91, opacity);
        int x3 = x2 + HudRenderUtil.width(mc, yValue);
        HudRenderUtil.text(gfx, mc, zValue, x3, y, 0xFF75B8FF, opacity);
    }
}
