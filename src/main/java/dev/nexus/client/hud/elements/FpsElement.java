package dev.nexus.client.hud.elements;

import dev.nexus.client.hud.AbstractHudElement;
import dev.nexus.client.hud.HudRenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class FpsElement extends AbstractHudElement {
    public FpsElement(int x, int y) { super("fps", "FPS", true, x, y); }
    private String value(Minecraft mc) { return "FPS: " + mc.getFps(); }
    @Override public int getWidth(Minecraft mc) { return HudRenderUtil.width(mc, value(mc)); }
    @Override public int getHeight(Minecraft mc) { return 10; }
    @Override public void render(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                                 float scale, float opacity) {
        HudRenderUtil.text(gfx, mc, value(mc), x, y, 0xFFF1F7F4, opacity);
    }
}
