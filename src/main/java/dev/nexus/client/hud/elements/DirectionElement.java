package dev.nexus.client.hud.elements;

import dev.nexus.client.hud.AbstractHudElement;
import dev.nexus.client.hud.HudRenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.Locale;

public final class DirectionElement extends AbstractHudElement {
    private static final String[] DIRECTIONS = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
    public DirectionElement(int x, int y) { super("direction", "Direction", false, x, y); }
    private String value(Minecraft mc) {
        if (mc.player == null) return "DIR: --";
        float yaw = mc.player.getYRot();
        int direction = Math.floorMod(Math.round(yaw / 45.0F), 8);
        int degrees = Math.floorMod(Math.round(yaw), 360);
        return String.format(Locale.ROOT, "%s  %d°", DIRECTIONS[direction], degrees);
    }
    @Override public int getWidth(Minecraft mc) { return HudRenderUtil.width(mc, value(mc)); }
    @Override public int getHeight(Minecraft mc) { return 10; }
    @Override public void render(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                                 float scale, float opacity) {
        HudRenderUtil.text(gfx, mc, value(mc), x, y, 0xFFFFD166, opacity);
    }
}
