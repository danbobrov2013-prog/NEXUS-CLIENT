package dev.nexus.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nexus.client.combat.AutoEatModule;
import dev.nexus.client.combat.KillAuraModule;
import dev.nexus.client.combat.TargetInspectorModule;
import dev.nexus.client.gui.NexusMainMenuScreen;
import dev.nexus.client.hud.HudEditor;
import dev.nexus.client.config.ClientConfig;
import dev.nexus.client.config.ConfigValidator;
import dev.nexus.client.config.ThemeManager;
import dev.nexus.client.gui.NexusScreen;
import dev.nexus.client.gui.NexusChatCommands;
import dev.nexus.client.hud.NexusHudFeatures;
import dev.nexus.client.hud.HudManager;
import dev.nexus.client.hud.HudRenderer;
import dev.nexus.client.hud.CpsTracker;
import dev.nexus.client.qol.QoLModules;
import dev.nexus.client.module.KeybindManager;
import dev.nexus.client.module.ProfileManager;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.ModuleManager;
import dev.nexus.client.visual.EspRenderer;
import dev.nexus.client.util.CrashGuard;
import dev.nexus.client.visual.MobRadarRenderer;
import dev.nexus.client.visual.ChinaHatModule;
import dev.nexus.client.movement.NoClipModule;
import dev.nexus.client.movement.SpiderModule;
import dev.nexus.client.update.UpdateChecker;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class NexusClient implements ClientModInitializer {
    public static final String MOD_ID = "nexus";
    public static final String VERSION = "0.9.7";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static final ModuleManager MODULES = new ModuleManager();
    public static final TargetInspectorModule TARGET_HUD = new TargetInspectorModule();
    public static final KillAuraModule KILLAURA = new KillAuraModule();
    public static final AutoEatModule AUTO_EAT = new AutoEatModule();
    /** @deprecated Kept for compatibility with existing HUD widgets. */
    @Deprecated
    public static final KillAuraModule COMBAT_DIAGNOSTICS = KILLAURA;
    public static KeybindManager KEYBINDS;
    public static ProfileManager PROFILES;
    public static dev.nexus.client.config.ProfileManager CONFIG_PROFILES;
    public static final QoLModules QOL = QoLModules.INSTANCE;
    public static final SpiderModule SPIDER = new SpiderModule();
    public static final NoClipModule NOCLIP = new NoClipModule();

    private static KeyMapping openMenuKey;
    private static KeyMapping hudEditorKey;
    private static KeyMapping zoomKey;
    private long lastTickNanos = System.nanoTime();
    private long lastProfileAutosaveMillis = System.currentTimeMillis();

    @Override
    public void onInitializeClient() {
        MODULES.registerDefaults();
        MODULES.register(new Module("Fullbright", "Brightness override for local visual testing.", dev.nexus.client.module.ModuleCategory.MISC));
        MODULES.register(new Module("Auto Tool", "Selects a useful hotbar tool while mining in singleplayer.", dev.nexus.client.module.ModuleCategory.MISC));
        MODULES.register(new Module("Sprint", "Auto sprint while moving forward in a local singleplayer test world.", dev.nexus.client.module.ModuleCategory.MOVEMENT));
        MODULES.loadSettings();
        SPIDER.loadSettings();
        NOCLIP.loadSettings();
        ChinaHatModule.INSTANCE.loadSettings();
        KEYBINDS = new KeybindManager(MODULES);
        PROFILES = new ProfileManager(MODULES);
        CONFIG_PROFILES = new dev.nexus.client.config.ProfileManager();
        NexusChatCommands.register();
        KILLAURA.loadSettings();
        AUTO_EAT.loadSettings();

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
                ServerProfileManager.get().onJoin(client));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            SPIDER.setEnabled(false);
            NOCLIP.setEnabled(false);
            AUTO_EAT.onDisable();
        });

        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof TitleScreen) {
                client.execute(() -> {
                    if (client.screen == screen) {
                        client.setScreen(new NexusMainMenuScreen());
                    }
                });
            }
        });

        TARGET_HUD.loadSettings();
        TARGET_HUD.registerHud();
        NexusHudFeatures.register();
        EspRenderer.loadSettings();
        HudManager.INSTANCE.registerDefaults(Minecraft.getInstance());
        HudManager.INSTANCE.load();
        ThemeManager.INSTANCE.load();
        ClientConfig.INSTANCE.load();
        ClientConfig.INSTANCE.applyPerformanceMode();
        CONFIG_PROFILES.ensureDefault();
        CONFIG_PROFILES.switchProfile(CONFIG_PROFILES.activeProfile());
        ConfigValidator.validate();
        HudRenderer.register();
        EspRenderer.register();
        MobRadarRenderer.loadSettings();
        MobRadarRenderer.register();
        ChinaHatModule.register();
        UpdateChecker.check();

        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath(MOD_ID, "main")
        );

        openMenuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.nexus.open_menu",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                category
        ));
        hudEditorKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.nexus.hud_editor",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_CONTROL,
                category
        ));
        zoomKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.nexus.zoom",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_C,
                category
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            KEYBINDS.tick(client);
            CpsTracker.INSTANCE.tick(client);
            long autosaveNow = System.currentTimeMillis();
            if (client.player != null && CONFIG_PROFILES != null
                    && autosaveNow - lastProfileAutosaveMillis >= 60_000L) {
                lastProfileAutosaveMillis = autosaveNow;
                CONFIG_PROFILES.saveProfile(CONFIG_PROFILES.activeProfile());
            }
            while (hudEditorKey.consumeClick()) {
                if (client.screen == null) client.setScreen(new HudEditor(null));
            }
            boolean fullbright = MODULES.find("Fullbright").map(Module::isEnabled).orElse(false);
            boolean autoTool = MODULES.find("Auto Tool").map(Module::isEnabled).orElse(false);
            boolean sprint = MODULES.find("Sprint").map(Module::isEnabled).orElse(false);
            QOL.tick(client, client.screen == null && client.player != null && zoomKey.isDown(),
                    fullbright, autoTool, sprint);
            while (openMenuKey.consumeClick()) {
                if (client.screen == null) {
                    client.setScreen(new NexusScreen(MODULES));
                }
            }

            boolean targetHudEnabled = MODULES.find("Target HUD")
                    .map(Module::isEnabled)
                    .orElse(false);

            TARGET_HUD.setEnabled(targetHudEnabled);
            TARGET_HUD.tick(client);

            boolean killAuraEnabled = MODULES.find("KillAura")
                    .map(Module::isEnabled)
                    .orElse(false);

            KILLAURA.setEnabled(killAuraEnabled);

            long now = System.nanoTime();
            float deltaTimeSec = (float) ((now - lastTickNanos) / 1_000_000_000.0);
            lastTickNanos = now;
            deltaTimeSec = Math.max(0.0F, Math.min(deltaTimeSec, 0.1F));

            SPIDER.setEnabled(MODULES.find("Spider").map(Module::isEnabled).orElse(false));
            NOCLIP.setEnabled(MODULES.find("NoClip").map(Module::isEnabled).orElse(false));
            SPIDER.onTick(client, deltaTimeSec);
            NOCLIP.onTick(client, deltaTimeSec);

            boolean autoEatEnabled = MODULES.find("Auto Eat")
                    .map(Module::isEnabled)
                    .orElse(false);
            AUTO_EAT.setEnabled(autoEatEnabled);
            AUTO_EAT.onTick(client, deltaTimeSec);

            KILLAURA.onTick(client, deltaTimeSec);
        });

        LOGGER.info("NEXUS CLIENT initialized for Minecraft 26.1.2");
    }
}
