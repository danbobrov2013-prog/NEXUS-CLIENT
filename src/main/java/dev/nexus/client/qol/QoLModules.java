package dev.nexus.client.qol;

import net.minecraft.client.Minecraft;

public final class QoLModules {
    public static final QoLModules INSTANCE = new QoLModules();
    public final ZoomModule zoom = new ZoomModule();
    public final FullbrightModule fullbright = new FullbrightModule();
    public final AutoToolModule autoTool = new AutoToolModule();
    public final AutoSprintModule sprint = new AutoSprintModule();

    private QoLModules() {}

    public void tick(Minecraft mc, boolean zoomHeld,
                     boolean fullbrightEnabled, boolean autoToolEnabled,
                     boolean sprintEnabled) {
        zoom.tick(mc, zoomHeld);
        fullbright.setEnabled(mc, fullbrightEnabled);
        fullbright.tick(mc);
        autoTool.tick(mc, autoToolEnabled);
        sprint.tick(mc, sprintEnabled);
    }
}
