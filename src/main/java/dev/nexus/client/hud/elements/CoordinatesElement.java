package dev.nexus.client.hud.elements;

import dev.nexus.client.hud.AbstractHudElement;
import dev.nexus.client.hud.HudRenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class CoordinatesElement extends AbstractHudElement {
    public CoordinatesElement(int x, int y) { super("coordinates", "Coordinates", false, x, y); }
    @Override public int getWidth(Minecraft mc) {
        if (mc.player == null) return 90;
        var p = mc.player.blockPosition();
        return HudRenderUtil.width(mc, "X: " + p.getX() + " Y: " + p.getY() + " Z: " + p.getZ());
    }
    @Override public int getHeight(Minecraft mc) { return 10; }
    @Override public void render(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                                 float scale, float opacity) {
        if (mc.player == null) return;
        var p = mc.player.blockPosition();
        String sx = "X: " + p.getX() + " ";
        String sy = "Y: " + p.getY() + " ";
        String sz = "Z: " + p.getZ();
        HudRenderUtil.text(gfx, mc, sx, x, y, 0xFFFF7777, opacity);
        int x2 = x + HudRenderUtil.width(mc, sx);
        HudRenderUtil.text(gfx, mc, sy, x2, y, 0xFF7CDE91, opacity);
        int x3 = x2 + HudRenderUtil.width(mc, sy);
        HudRenderUtil.text(gfx, mc, sz, x3, y, 0xFF75B8FF, opacity);
    }
}
