package dev.nexus.client.gui;

import dev.nexus.client.NexusClient;
import dev.nexus.client.config.ClientConfig;
import dev.nexus.client.config.ThemeManager;
import dev.nexus.client.hud.HudManager;
import dev.nexus.client.hud.elements.ItemCounterElement;
import dev.nexus.client.visual.MobRadarRenderer;
import dev.nexus.client.qol.QoLModules;
import dev.nexus.client.ui.ToastManager;
import dev.nexus.client.visual.EspRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;


public final class NexusResetConfirmScreen extends Screen {
    private final Screen parent;

    public NexusResetConfirmScreen(Screen parent) {
        super(Component.literal("RESET NEXUS"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        clearWidgets();
        int center = width / 2;
        int y = height / 2 + 18;
        addRenderableWidget(Button.builder(Component.literal("RESET EVERYTHING"), b -> reset())
                .bounds(center - 112, y, 132, 34).build());
        addRenderableWidget(Button.builder(Component.literal("CANCEL"), b ->
                Minecraft.getInstance().setScreen(parent))
                .bounds(center + 28, y, 84, 34).build());
    }

    private void reset() {
        Minecraft mc = Minecraft.getInstance();
        if (NexusClient.QOL != null) {
            NexusClient.QOL.fullbright.setEnabled(mc, false);
        }
        for (var module : NexusClient.MODULES.all()) {
            module.setEnabled(false);
        }
        NexusClient.MODULES.find("FPS Counter").ifPresent(m -> m.setEnabled(false));

        NexusClient.TARGET_HUD.resetSettings();
        NexusClient.TARGET_HUD.saveSettings();
        MobRadarRenderer.setRange(32);
        MobRadarRenderer.setSize(48);
        MobRadarRenderer.setShowDistance(true);
        HudManager.INSTANCE.getById("items")
                .filter(ItemCounterElement.class::isInstance)
                .map(ItemCounterElement.class::cast)
                .ifPresent(items -> items.setConfiguredItems("arrow,food,totem_of_undying"));

        if (NexusClient.KEYBINDS != null) {
            for (var entry : NexusClient.KEYBINDS.entries()) NexusClient.KEYBINDS.clear(entry.moduleName());
        }
        HudManager.INSTANCE.resetPositions();
        HudManager.INSTANCE.save();
        ThemeManager.INSTANCE.setTheme(ThemeManager.Theme.NOVA);
        ClientConfig.INSTANCE.setPerformanceMode(false);

        EspRenderer.setShowTracers(false);
        EspRenderer.setShowFilledBoxes(false);
        EspRenderer.setRange(64);
        EspRenderer.setShowBoxes(true);
        EspRenderer.setShowNames(true);
        EspRenderer.setShowHealthBars(true);
        EspRenderer.setShowDistance(true);
        EspRenderer.saveSettings();

        NexusClient.MODULES.saveSettings();
        if (NexusClient.KEYBINDS != null) NexusClient.KEYBINDS.saveSettings();
        HudManager.INSTANCE.save();
        if (NexusClient.CONFIG_PROFILES != null) {
            NexusClient.CONFIG_PROFILES.saveProfile("default");
        }

        ToastManager.INSTANCE.push("NEXUS reset to defaults");
        Minecraft.getInstance().setScreen(parent);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor gfx, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(gfx, mouseX, mouseY, partialTick);
        gfx.fill(0, 0, width, height, 0xE9080C10);
        gfx.text(font, "RESET ALL CLIENT SETTINGS?", width / 2 - 100,
                height / 2 - 24, 0xFFFFB84D, true);
        gfx.text(font, "Modules, keybinds, HUD, theme and performance settings.",
                width / 2 - 150, height / 2 - 6, 0xFFF1F7F4, false);
    }

    @Override public boolean isPauseScreen() { return false; }
}
