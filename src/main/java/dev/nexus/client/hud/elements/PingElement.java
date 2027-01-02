package dev.nexus.client.hud.elements;

import dev.nexus.client.hud.AbstractHudElement;
import dev.nexus.client.hud.HudRenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class PingElement extends AbstractHudElement {
    public PingElement(int x, int y) { super("ping", "Ping", false, x, y); }
    private String value(Minecraft mc) {
        if (mc.hasSingleplayerServer()) return "PING: LOCAL";
        if (mc.player == null || mc.getConnection() == null) return "PING: --";
        var info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
        return info == null ? "PING: --" : "PING: " + Math.max(0, info.getLatency()) + " ms";
    }
    @Override public int getWidth(Minecraft mc) { return HudRenderUtil.width(mc, value(mc)); }
    @Override public int getHeight(Minecraft mc) { return 10; }
    @Override public void render(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                                 float scale, float opacity) {
        HudRenderUtil.text(gfx, mc, value(mc), x, y, 0xFF4C9FFF, opacity);
    }
}
