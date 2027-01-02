package dev.nexus.client.qol;

import net.minecraft.client.Minecraft;

public final class ZoomModule {
    private boolean zooming;
    private int originalFov = -1;

    public void tick(Minecraft mc, boolean held) {
        if (mc.options == null) return;
        int current = mc.options.fov().get();
        if (held && !zooming) {
            originalFov = current;
            zooming = true;
        }
        if (zooming) {
            int target = held ? 30 : originalFov;
            int next = Math.round(current + (target - current) * 0.28F);
            if (Math.abs(next - target) <= 1) next = target;
            mc.options.fov().set(Math.max(30, Math.min(110, next)));
            if (!held && next == originalFov) {
                zooming = false;
                originalFov = -1;
            }
        }
    }
}
