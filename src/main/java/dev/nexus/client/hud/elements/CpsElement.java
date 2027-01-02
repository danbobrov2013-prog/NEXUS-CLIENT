package dev.nexus.client.hud.elements;

import dev.nexus.client.hud.AbstractHudElement;
import dev.nexus.client.hud.CpsTracker;
import dev.nexus.client.hud.HudRenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class CpsElement extends AbstractHudElement {
    private String cached = "LMB: 0 | RMB: 0";
    public CpsElement(int x, int y) { super("cps", "CPS", false, x, y); }
    @Override public void update(Minecraft mc) {
        cached = "LMB: " + CpsTracker.INSTANCE.leftCps() + " | RMB: " + CpsTracker.INSTANCE.rightCps();
    }
    @Override public int getWidth(Minecraft mc) { return HudRenderUtil.width(mc, cached); }
    @Override public int getHeight(Minecraft mc) { return 10; }
    @Override public void render(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                                 float scale, float opacity) {
        HudRenderUtil.text(gfx, mc, cached, x, y, 0xFFFFD166, opacity);
    }
}
