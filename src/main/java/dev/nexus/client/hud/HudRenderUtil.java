package dev.nexus.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

public final class HudRenderUtil {
    private static final Map<Font, Map<String, Integer>> WIDTHS = new WeakHashMap<>();
    private static int lastWidth = -1;
    private static int lastHeight = -1;
    private HudRenderUtil() {}

    public static int alpha(int color, float opacity) {
        int a = Math.max(0, Math.min(255, Math.round(((color >>> 24) & 255) * opacity)));
        return (color & 0x00FFFFFF) | (a << 24);
    }

    public static int width(Minecraft mc, String text) {
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        if (w != lastWidth || h != lastHeight) {
            WIDTHS.clear();
            lastWidth = w;
            lastHeight = h;
        }
        return WIDTHS.computeIfAbsent(mc.font, ignored -> new HashMap<>())
                .computeIfAbsent(text, mc.font::width);
    }

    public static void text(GuiGraphicsExtractor gfx, Minecraft mc, String text,
                             int x, int y, int color, float opacity) {
        gfx.text(mc.font, text, x, y, alpha(color, opacity), true);
    }

    public static void fill(GuiGraphicsExtractor gfx, int x, int y, int width, int height,
                            int color, float opacity) {
        if (width > 0 && height > 0) gfx.fill(x, y, x + width, y + height, alpha(color, opacity));
    }

    public static String ellipsize(Minecraft mc, String text, int maxWidth) {
        if (text == null || maxWidth <= 0) return "";
        String value = text;
        while (!value.isEmpty() && width(mc, value) > maxWidth) value = value.substring(0, value.length() - 1);
        return value.equals(text) ? value : value + "…";
    }
}
