package dev.nexus.client.qol;

import net.minecraft.client.Minecraft;

/**
 * Local singleplayer movement convenience.
 * Delegates to the existing SprintModule to preserve its tested behavior.
 */
public final class AutoSprintModule {
    private final SprintModule delegate = new SprintModule();

    public void tick(Minecraft mc, boolean enabled) {
        delegate.tick(mc, enabled);
    }
}
