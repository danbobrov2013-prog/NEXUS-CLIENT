package dev.nexus.client.hud.elements;

import dev.nexus.client.NexusClient;
import dev.nexus.client.hud.AbstractHudElement;
import dev.nexus.client.hud.HudRenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class WatermarkElement extends AbstractHudElement {
    public WatermarkElement(int x, int y) { super("watermark", "Watermark", true, x, y); }
    private String value() { return "N E X U S  " + NexusClient.VERSION; }
    @Override public int getWidth(Minecraft mc) { return HudRenderUtil.width(mc, value()) + 2; }
    @Override public int getHeight(Minecraft mc) { return 12; }
    @Override public void render(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                                 float scale, float opacity) {
        HudRenderUtil.text(gfx, mc, value(), x + 1, y + 1, 0xFF000000, opacity * 0.65F);
        HudRenderUtil.text(gfx, mc, value(), x, y, 0xFF35E69A, opacity);
    }
}
