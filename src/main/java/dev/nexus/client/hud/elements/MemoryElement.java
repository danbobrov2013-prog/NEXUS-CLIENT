package dev.nexus.client.hud.elements;

import dev.nexus.client.hud.AbstractHudElement;
import dev.nexus.client.hud.HudRenderUtil;
import dev.nexus.client.util.RuntimeProbe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Optional runtime monitor; disabled by default. */
public final class MemoryElement extends AbstractHudElement {
    private String snapshot = "FPS=0, HUD=0, MEM=0MB";

    public MemoryElement(int x, int y) {
        super("memory", "Runtime Probe", false, x, y);
    }

    @Override
    public void update(Minecraft mc) {
        snapshot = RuntimeProbe.snapshot();
    }

    @Override
    public int getWidth(Minecraft mc) {
        return HudRenderUtil.width(mc, snapshot);
    }

    @Override
    public int getHeight(Minecraft mc) {
        return 10;
    }

    @Override
    public void render(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                       float scale, float opacity) {
        HudRenderUtil.text(gfx, mc, snapshot, x, y, 0xFF8AC7FF, opacity);
    }
}
