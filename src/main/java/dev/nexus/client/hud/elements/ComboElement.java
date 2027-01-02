package dev.nexus.client.hud.elements;

import dev.nexus.client.hud.AbstractHudElement;
import dev.nexus.client.hud.HudRenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class ComboElement extends AbstractHudElement {
    private int lastDamageTimestamp = -1;
    private int lastHitTick = -1000;
    private int combo;

    public ComboElement(int x, int y) { super("combo", "Combo", false, x, y); }

    private int update(Minecraft mc) {
        if (mc.player == null) return 0;
        int timestamp = mc.player.getLastHurtMobTimestamp();
        if (timestamp != lastDamageTimestamp && timestamp > 0) {
            int tick = mc.player.tickCount;
            combo = tick - lastHitTick <= 40 ? combo + 1 : 1;
            lastHitTick = tick;
            lastDamageTimestamp = timestamp;
        }
        if (mc.player.tickCount - lastHitTick > 40) combo = 0;
        return combo;
    }

    private String value(Minecraft mc) { return "COMBO: " + update(mc); }
    @Override public int getWidth(Minecraft mc) { return HudRenderUtil.width(mc, value(mc)); }
    @Override public int getHeight(Minecraft mc) { return 10; }
    @Override public void render(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                                 float scale, float opacity) {
        HudRenderUtil.text(gfx, mc, value(mc), x, y, 0xFFFFB84D, opacity);
    }
}
