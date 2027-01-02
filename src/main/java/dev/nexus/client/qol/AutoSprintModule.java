package dev.nexus.client.qol;

import net.minecraft.client.Minecraft;

/**
 * Local singleplayer movement convenience. Does not change speed or movement packets.
 */
public final class AutoSprintModule {
    private boolean appliedByModule;

    public void tick(Minecraft mc, boolean enabled) {
        if (mc.player == null || mc.level == null || !mc.hasSingleplayerServer()) {
            appliedByModule = false;
            return;
        }

        boolean shouldSprint = enabled
                && mc.options.keyUp.isDown()
                && !mc.options.keyShift.isDown()
                && !mc.player.isPassenger()
                && !mc.player.isFallFlying()
                && mc.player.getFoodData().getFoodLevel() > 6;

        if (shouldSprint) {
            mc.player.setSprinting(true);
            appliedByModule = true;
        } else if (appliedByModule && !mc.options.keySprint.isDown()) {
            mc.player.setSprinting(false);
            appliedByModule = false;
        }
    }
}
