package dev.nexus.client.util;

import dev.nexus.client.hud.HudManager;
import net.minecraft.client.Minecraft;

import java.util.Locale;

/** Compact runtime diagnostics for the watermark or a dedicated HUD widget. */
public final class RuntimeProbe {
    private RuntimeProbe() {}

    public static String snapshot() {
        Minecraft mc = Minecraft.getInstance();
        long usedBytes = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
        long usedMb = Math.max(0L, usedBytes / (1024L * 1024L));
        int activeHud = (int) HudManager.INSTANCE.getAll().stream()
                .filter(element -> element.isEnabled())
                .count();
        return String.format(Locale.ROOT, "FPS=%d, HUD=%d, MEM=%dMB",
                mc.getFps(), activeHud, usedMb);
    }
}
