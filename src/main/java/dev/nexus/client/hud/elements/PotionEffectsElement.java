package dev.nexus.client.hud.elements;

import dev.nexus.client.hud.AbstractHudElement;
import dev.nexus.client.hud.HudRenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.effect.MobEffectInstance;

import java.util.Locale;

public final class PotionEffectsElement extends AbstractHudElement {
    public PotionEffectsElement(int x, int y) { super("potions", "Potion Effects", false, x, y); }
    @Override public int getWidth(Minecraft mc) { return 190; }
    @Override public int getHeight(Minecraft mc) {
        return mc.player == null ? 10 : Math.max(10, Math.min(6, mc.player.getActiveEffects().size()) * 12);
    }

    private String formatDuration(MobEffectInstance effect) {
        if (effect.isInfiniteDuration()) return "∞";
        int seconds = Math.max(0, effect.getDuration()) / 20;
        return String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
    }

    @Override
    public void render(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                       float scale, float opacity) {
        if (mc.player == null) return;
        int row = 0;
        for (MobEffectInstance effect : mc.player.getActiveEffects()) {
            if (row >= 6) break;
            int yy = y + row * 12;
            int color = switch (row % 4) {
                case 0 -> 0xFF35E69A;
                case 1 -> 0xFF4C9FFF;
                case 2 -> 0xFFFFB84D;
                default -> 0xFFD18BFF;
            };
            String name = net.minecraft.network.chat.Component
                    .translatable(effect.getDescriptionId()).getString();
            if (effect.getAmplifier() > 0) name += " " + (effect.getAmplifier() + 1);
            HudRenderUtil.fill(gfx, x, yy + 1, 3, 8, color, opacity);
            HudRenderUtil.text(gfx, mc, HudRenderUtil.ellipsize(mc, name, 132),
                    x + 7, yy, 0xFFF1F7F4, opacity);
            HudRenderUtil.text(gfx, mc, formatDuration(effect),
                    x + 148, yy, 0xFF91A39E, opacity);
            row++;
        }
    }
}
