package dev.nexus.client.hud.elements;

import dev.nexus.client.hud.AbstractHudElement;
import dev.nexus.client.hud.HudRenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.effect.MobEffectInstance;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class PotionEffectsElement extends AbstractHudElement {
    private record EffectLine(String name, String duration, int color) {}
    private final List<EffectLine> cached = new ArrayList<>();

    public PotionEffectsElement(int x, int y) { super("potions", "Potion Effects", false, x, y); }
    @Override public int getWidth(Minecraft mc) { return 190; }
    @Override public int getHeight(Minecraft mc) { return Math.max(10, cached.size() * 12); }

    @Override public void update(Minecraft mc) {
        cached.clear();
        if (mc.player == null) return;
        int row = 0;
        for (MobEffectInstance effect : mc.player.getActiveEffects()) {
            if (row >= 6) break;
            String name = net.minecraft.network.chat.Component
                    .translatable(effect.getDescriptionId()).getString();
            if (effect.getAmplifier() > 0) name += " " + (effect.getAmplifier() + 1);
            String duration;
            if (effect.isInfiniteDuration()) duration = "∞";
            else {
                int seconds = Math.max(0, effect.getDuration()) / 20;
                duration = String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
            }
            int color = switch (row % 4) {
                case 0 -> 0xFF35E69A;
                case 1 -> 0xFF4C9FFF;
                case 2 -> 0xFFFFB84D;
                default -> 0xFFD18BFF;
            };
            cached.add(new EffectLine(HudRenderUtil.ellipsize(mc, name, 132), duration, color));
            row++;
        }
    }

    @Override public void render(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                                 float scale, float opacity) {
        for (int i = 0; i < cached.size(); i++) {
            EffectLine line = cached.get(i);
            int yy = y + i * 12;
            HudRenderUtil.fill(gfx, x, yy + 1, 3, 8, line.color(), opacity);
            HudRenderUtil.text(gfx, mc, line.name(), x + 7, yy, 0xFFF1F7F4, opacity);
            HudRenderUtil.text(gfx, mc, line.duration(), x + 148, yy, 0xFF91A39E, opacity);
        }
    }
}
