package dev.nexus.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Shared NEXUS drawing helpers.
 */
public final class NexusUi {
    private NexusUi() {}

    public static int withAlpha(int color, float multiplier) {
        int alpha = (color >>> 24) & 0xFF;
        int nextAlpha = Math.max(0, Math.min(255,
                Math.round(alpha * Math.max(0.0F, Math.min(1.0F, multiplier)))));
        return (color & 0x00FFFFFF) | (nextAlpha << 24);
    }

    public static float easeOutCubic(float value) {
        float t = Math.max(0.0F, Math.min(1.0F, value));
        float inverse = 1.0F - t;
        return 1.0F - inverse * inverse * inverse;
    }

    /**
     * Rounded rectangle made from scanlines. Works with GuiGraphicsExtractor's
     * rectangle primitive and needs no texture or custom rendering pipeline.
     */
    public static void roundedFill(
            GuiGraphicsExtractor graphics,
            int x,
            int y,
            int width,
            int height,
            int radius,
            int color
    ) {
        if (width <= 0 || height <= 0 || ((color >>> 24) & 0xFF) == 0) {
            return;
        }

        int r = Math.max(0, Math.min(radius, Math.min(width, height) / 2));
        if (r == 0) {
            graphics.fill(x, y, x + width, y + height, color);
            return;
        }

        double radiusSquared = (double) r * r;
        for (int row = 0; row < height; row++) {
            double dy = 0.0;
            if (row < r) {
                dy = r - row - 0.5;
            } else if (row >= height - r) {
                dy = row - (height - r) + 0.5;
            }

            int inset = 0;
            if (dy > 0.0) {
                double remaining = Math.max(0.0, radiusSquared - dy * dy);
                inset = r - (int) Math.floor(Math.sqrt(remaining));
            }

            int left = x + inset;
            int right = x + width - inset;
            if (right > left) {
                graphics.fill(left, y + row, right, y + row + 1, color);
            }
        }
    }

    public static void roundedBorder(
            GuiGraphicsExtractor graphics,
            int x,
            int y,
            int width,
            int height,
            int radius,
            int thickness,
            int outerColor,
            int innerColor
    ) {
        roundedFill(graphics, x, y, width, height, radius, outerColor);
        int inset = Math.max(1, thickness);
        roundedFill(graphics,
                x + inset,
                y + inset,
                Math.max(0, width - inset * 2),
                Math.max(0, height - inset * 2),
                Math.max(0, radius - inset),
                innerColor);
    }
}
