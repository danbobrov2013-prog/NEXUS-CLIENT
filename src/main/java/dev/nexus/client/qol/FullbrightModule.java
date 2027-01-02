package dev.nexus.client.qol;

import net.minecraft.client.Minecraft;

public final class FullbrightModule {
    private boolean enabled;
    private Double previousGamma;

    public boolean isEnabled() { return enabled; }

    public void setEnabled(Minecraft mc, boolean value) {
        if (enabled == value || mc.options == null) return;
        if (value) {
            previousGamma = mc.options.gamma().get();
            mc.options.gamma().set(16.0D);
        } else if (previousGamma != null) {
            mc.options.gamma().set(previousGamma);
            previousGamma = null;
        }
        enabled = value;
    }

    public void tick(Minecraft mc) {
        if (enabled && mc.options != null) mc.options.gamma().set(16.0D);
    }
}
