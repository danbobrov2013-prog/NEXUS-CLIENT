package dev.nexus.client.hud.elements;

import dev.nexus.client.NexusClient;
import dev.nexus.client.hud.AbstractHudElement;
import dev.nexus.client.hud.HudRenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.Locale;

public final class ReachElement extends AbstractHudElement {
    private String cached = "REACH: —";
    public ReachElement(int x, int y) { super("reach", "Reach Preview", false, x, y); }
    @Override public void update(Minecraft mc) {
        if (NexusClient.COMBAT_DIAGNOSTICS == null
                || NexusClient.COMBAT_DIAGNOSTICS.getLastTarget() == null) {
            cached = "REACH: —";
        } else {
            cached = String.format(Locale.ROOT, "REACH: %.2f",
                    NexusClient.COMBAT_DIAGNOSTICS.getLastTargetDistance());
        }
    }
    @Override public int getWidth(Minecraft mc) { return HudRenderUtil.width(mc, cached); }
    @Override public int getHeight(Minecraft mc) { return 10; }
    @Override public void render(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                                 float scale, float opacity) {
        HudRenderUtil.text(gfx, mc, cached, x, y, 0xFF4C9FFF, opacity);
    }
}
