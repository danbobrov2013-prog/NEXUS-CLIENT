package dev.nexus.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nexus.client.gui.NexusScreen;
import dev.nexus.client.module.ModuleManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class NexusClient implements ClientModInitializer {
    public static final String MOD_ID = "nexus";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static final ModuleManager MODULES = new ModuleManager();
    private static KeyMapping openMenuKey;

    @Override
    public void onInitializeClient() {
        MODULES.registerDefaults();

        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath(MOD_ID, "main")
        );

        openMenuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.nexus.open_menu",
                InputConstants.Type.KEYSYM,
                InputConstants.KEY_RIGHT_SHIFT,
                category
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openMenuKey.consumeClick()) {
                if (client.screen == null) {
                    client.setScreen(new NexusScreen(MODULES));
                }
            }
        });

        LOGGER.info("NEXUS CLIENT initialized for Minecraft 26.1.2");
    }
}
