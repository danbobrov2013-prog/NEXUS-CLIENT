package dev.nexus.client.qol;

import net.minecraft.client.Minecraft;

public final class SprintModule {
    private boolean forced;

    public void tick(Minecraft mc, boolean enabled) {
        if (mc.player == null || !mc.hasSingleplayerServer()) {
            forced = false;
            return;
        }
        if (enabled && mc.options.keyUp.isDown()
                && !mc.options.keyShift.isDown()
                && !mc.player.isPassenger()
                && !mc.player.isFallFlying()) {
            mc.player.setSprinting(true);
            forced = true;
        } else if (!enabled && forced && !mc.options.keySprint.isDown()) {
            mc.player.setSprinting(false);
            forced = false;
        }
    }
}
