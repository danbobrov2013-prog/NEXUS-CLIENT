package dev.nexus.client.hud;

import dev.nexus.client.NexusClient;
import dev.nexus.client.ui.ToastManager;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public final class HudRenderer {
    private HudRenderer() {}

    public static void register() {
        HudElementRegistry.addLast(
                Identifier.fromNamespaceAndPath(NexusClient.MOD_ID, "nexus_hud"),
                (graphics, deltaTracker) -> {
                    Minecraft mc = Minecraft.getInstance();
                    HudManager.INSTANCE.renderAll(graphics, mc);
                    ToastManager.INSTANCE.renderAll(graphics, mc);
                }
        );
    }
}
