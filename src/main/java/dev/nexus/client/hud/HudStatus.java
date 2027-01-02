package dev.nexus.client.hud;

import dev.nexus.client.module.Module;
import dev.nexus.client.module.ModuleManager;
import net.minecraft.client.Minecraft;

/**
 * Lightweight status snapshot shared by the title screen and ClickGUI.
 */
public final class HudStatus {
    public record Snapshot(
            String playerName,
            int fps,
            int ping,
            int enabledModules,
            String connectionState
    ) {}

    private HudStatus() {}

    public static Snapshot read(ModuleManager modules) {
        Minecraft client = Minecraft.getInstance();
        String playerName = client.getUser().getName();
        int ping = -1;

        if (client.player != null && client.getConnection() != null) {
            var info = client.getConnection().getPlayerInfo(client.player.getUUID());
            if (info != null) {
                ping = Math.max(0, info.getLatency());
            }
        }

        int enabled = 0;
        for (Module module : modules.all()) {
            if (module.isEnabled()) {
                enabled++;
            }
        }

        String state = client.level != null
                ? "IN WORLD"
                : client.getConnection() != null ? "CONNECTED" : "OFFLINE";

        return new Snapshot(playerName, Math.max(0, client.getFps()),
                ping, enabled, state);
    }
}
