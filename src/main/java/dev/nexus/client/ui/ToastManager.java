package dev.nexus.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayDeque;
import java.util.Deque;

public final class ToastManager {
    private record Toast(String text, long createdAt) {}
    public static final ToastManager INSTANCE = new ToastManager();
    private final Deque<Toast> queue = new ArrayDeque<>();
    private ToastManager() {}

    public synchronized void push(String message) {
        if (message == null || message.isBlank()) return;
        while (queue.size() >= 5) queue.removeFirst();
        queue.addLast(new Toast(message, System.currentTimeMillis()));
    }

    public synchronized void renderAll(GuiGraphicsExtractor gfx, Minecraft mc) {
        long now = System.currentTimeMillis();
        queue.removeIf(toast -> now - toast.createdAt() >= 2000L);
        int row = 0;
        for (Toast toast : queue) {
            long age = now - toast.createdAt();
            float alpha = age < 180 ? age / 180.0F
                    : age > 1750 ? (2000 - age) / 250.0F : 1.0F;
            alpha = Math.max(0.0F, Math.min(1.0F, alpha));
            int width = Math.min(mc.getWindow().getGuiScaledWidth() - 16,
                    mc.font.width(toast.text()) + 22);
            int x = mc.getWindow().getGuiScaledWidth() - width - 8;
            int y = mc.getWindow().getGuiScaledHeight() - 14 - (row + 1) * 30;
            gfx.fill(x, y, x + width, y + 24, withAlpha(0xEE111A1E, alpha));
            gfx.fill(x, y, x + 3, y + 24, withAlpha(0xFF35E69A, alpha));
            gfx.text(mc.font, toast.text(), x + 10, y + 8,
                    withAlpha(0xFFF1F7F4, alpha), true);
            row++;
        }
    }

    private static int withAlpha(int color, float multiplier) {
        int a = Math.max(0, Math.min(255,
                Math.round(((color >>> 24) & 255) * multiplier)));
        return (color & 0x00FFFFFF) | (a << 24);
    }
}
