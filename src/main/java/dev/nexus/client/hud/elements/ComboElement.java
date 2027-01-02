package dev.nexus.client.hud.elements;

import dev.nexus.client.hud.AbstractHudElement;
import dev.nexus.client.hud.HudRenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class ComboElement extends AbstractHudElement {
    private int lastDamageTimestamp = -1;
    private int lastHitTick = -1000;
    private int combo;
    private String cached = "COMBO: 0";

    public ComboElement(int x, int y) { super("combo", "Combo", false, x, y); }
    @Override public void update(Minecraft mc) {
        if (mc.player == null) { combo = 0; cached = "COMBO: 0"; return; }
        int timestamp = mc.player.getLastHurtMobTimestamp();
        if (timestamp != lastDamageTimestamp && timestamp > 0) {
            int tick = mc.player.tickCount;
            combo = tick - lastHitTick <= 40 ? combo + 1 : 1;
            lastHitTick = tick;
            lastDamageTimestamp = timestamp;
        }
        if (mc.player.tickCount - lastHitTick > 40) combo = 0;
        cached = "COMBO: " + combo;
    }
    @Override public int getWidth(Minecraft mc) { return HudRenderUtil.width(mc, cached); }
    @Override public int getHeight(Minecraft mc) { return 10; }
    @Override public void render(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                                 float scale, float opacity) {
        HudRenderUtil.text(gfx, mc, cached, x, y, 0xFFFFB84D, opacity);
    }
}
