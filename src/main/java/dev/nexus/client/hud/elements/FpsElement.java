package dev.nexus.client.hud.elements;

import dev.nexus.client.hud.AbstractHudElement;
import dev.nexus.client.hud.HudRenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class FpsElement extends AbstractHudElement {
    private String cached = "FPS: --";
    public FpsElement(int x, int y) { super("fps", "FPS", true, x, y); }
    @Override public void update(Minecraft mc) { cached = "FPS: " + mc.getFps(); }
    @Override public int getWidth(Minecraft mc) { return HudRenderUtil.width(mc, cached); }
    @Override public int getHeight(Minecraft mc) { return 10; }
    @Override public void render(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                                 float scale, float opacity) {
        HudRenderUtil.text(gfx, mc, cached, x, y, 0xFFF1F7F4, opacity);
    }
}
