package dev.nexus.client.module;

import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Properties;

public final class ModuleManager {
    private final List<Module> modules = new ArrayList<>();

    public void registerDefaults() {
        if (!modules.isEmpty()) {
            return;
        }

        register(new Module(
                "KillAura",
                "Selects visible player or mob targets, applies configurable rotation and range-checked attacks.",
                ModuleCategory.COMBAT
        ));

        register(new Module(
                "Movement Stats",
                "Displays current horizontal movement speed in blocks per second.",
                ModuleCategory.MOVEMENT
        ));
        register(new Module(
                "Spider",
                "Local singleplayer wall-climb movement test.",
                ModuleCategory.MOVEMENT
        ));
        register(new Module(
                "NoClip",
                "Local singleplayer collision test with automatic physics restoration.",
                ModuleCategory.MOVEMENT
        ));

        register(new Module(
                "Mob ESP",
                "Boxes, labels, health bars and tracers for visible mobs.",
                ModuleCategory.VISUALS
        ));

        register(new Module(
                "Player ESP",
                "Boxes, labels, health bars and tracers for visible player entities.",
                ModuleCategory.VISUALS
        ));
        register(new Module(
                "Block Outline",
                "Vanilla block selection outline utility for building and local scene tests.",
                ModuleCategory.VISUALS
        ));

        register(new Module(
                "Hitbox Viewer",
                "Displays visible non-player entity hitbox outlines in a local singleplayer test world.",
                ModuleCategory.VISUALS
        ));
        register(new Module(
                "Mob Radar",
                "Circular radar for visible non-player entities in local singleplayer.",
                ModuleCategory.VISUALS
        ));

        register(new Module(
                "ChinaHat",
                "Cosmetic player hat rendered with native world geometry.",
                ModuleCategory.VISUALS
        ));

        register(new Module(
                "Coordinates",
                "Displays the player's current XYZ block coordinates.",
                ModuleCategory.PLAYER
        ));

        register(new Module(
                "Auto Eat",
                "Consumes hotbar food below a configurable hunger threshold in integrated singleplayer.",
                ModuleCategory.PLAYER
        ));

        register(new Module(
                "World Info",
                "Displays dimension and in-game clock information.",
                ModuleCategory.WORLD
        ));

        register(new Module(
                "FPS Counter",
                "Displays the current client frame rate.",
                ModuleCategory.HUD
        ));
        register(new Module(
                "Keystrokes",
                "Displays WASD and jump key states on the HUD.",
                ModuleCategory.HUD
        ));
        register(new Module(
                "Direction",
                "Displays the player's compass direction and view yaw.",
                ModuleCategory.HUD
        ));
        register(new Module(
                "Ping Display",
                "Displays the connection latency when connected to a server.",
                ModuleCategory.HUD
        ));
        register(new Module(
                "Armor Status",
                "Displays the total remaining durability of equipped armor.",
                ModuleCategory.HUD
        ));
        register(new Module(
                "Potion Effects",
                "Displays active potion effects and remaining duration.",
                ModuleCategory.HUD
        ));
        register(new Module(
                "Target HUD",
                "Displays health, distance and angle information for non-player entities in local singleplayer.",
                ModuleCategory.HUD
        ));

        register(new Module(
                "Session Timer",
                "Displays elapsed time since the client session started.",
                ModuleCategory.MISC
        ));
    }

    public void register(Module module) {
        if (module != null && find(module.name()).isEmpty()) {
            modules.add(module);
        }
    }

    public List<Module> all() {
        return Collections.unmodifiableList(modules);
    }

    public List<Module> byCategory(ModuleCategory category) {
        return modules.stream()
                .filter(module -> module.category() == category)
                .toList();
    }

    public Optional<Module> find(String name) {
        return modules.stream()
                .filter(module -> module.name().equalsIgnoreCase(name))
                .findFirst();
    }

    public void loadSettings() {
        Path path = settingsPath();
        if (!Files.isRegularFile(path)) {
            return;
        }

        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
            for (Module module : modules) {
                String key = "module." + module.name();
                String saved = properties.getProperty(key);
                if (saved == null && module.name().equalsIgnoreCase("KillAura")) {
                    // Never inherit an old preview toggle as an active combat toggle.
                    // The operator must explicitly enable KillAura after upgrading.
                    saved = "false";
                }
                module.setEnabled(Boolean.parseBoolean(saved == null ? "false" : saved));
            }
        } catch (IOException exception) {
            System.err.println("[NEXUS] Could not load module settings: "
                    + exception.getMessage());
        }
    }

    public void applyProfile(String profileName) {
        if (profileName == null) {
            return;
        }

        java.util.Set<String> enabledNames = switch (profileName.toLowerCase(java.util.Locale.ROOT)) {
            case "performance" -> java.util.Set.of(
                    "FPS Counter", "Coordinates", "Ping Display",
                    "Keystrokes", "Movement Stats", "Session Timer"
            );
            case "visuals" -> java.util.Set.of(
                    "FPS Counter", "Coordinates", "Mob ESP", "Player ESP", "Hitbox Viewer",
                    "Mob Radar", "Target HUD", "Armor Status", "Potion Effects",
                    "Direction", "World Info"
            );
            default -> java.util.Set.of(
                    "FPS Counter", "Coordinates", "Ping Display",
                    "Armor Status", "World Info"
            );
        };

        for (Module module : modules) {
            module.setEnabled(enabledNames.contains(module.name()));
        }
        saveSettings();
    }

    public void resetCategory(ModuleCategory category) {
        if (category == null) return;
        for (Module module : byCategory(category)) module.resetToDefault();
        saveSettings();
    }

    public void resetAllToDefaults() {
        for (Module module : modules) module.resetToDefault();
        saveSettings();
    }

    public void saveSettings() {
        Path path = settingsPath();
        Properties properties = new Properties();

        for (Module module : modules) {
            properties.setProperty(
                    "module." + module.name(),
                    Boolean.toString(module.isEnabled())
            );
        }

        try {
            Files.createDirectories(path.getParent());
            try (OutputStream output = Files.newOutputStream(path)) {
                properties.store(output, "NEXUS module settings");
            }
        } catch (IOException exception) {
            System.err.println("[NEXUS] Could not save module settings: "
                    + exception.getMessage());
        }
    }

    private Path settingsPath() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config")
                .resolve("nexus-modules.properties");
    }
}
