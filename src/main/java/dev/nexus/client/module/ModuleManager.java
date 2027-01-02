package dev.nexus.client.module;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

public final class ModuleManager {
    private final List<Module> modules = new ArrayList<>();

    public void registerDefaults() {
        register(new Module(
                "Target Inspector",
                "Display-only diagnostics for non-player entities in a local singleplayer test world.",
                ModuleCategory.COMBAT
        ));
        register(new Module(
                "Combat Diagnostics",
                "Preview entity distance, field of view, and rotation values. No attacks or camera control.",
                ModuleCategory.COMBAT
        ));

        register(new Module(
                "Entity Debug",
                "Entity inspection module placeholder for local visual testing.",
                ModuleCategory.VISUALS
        ));
        register(new Module(
                "Block Outline",
                "Block outline module placeholder for building and scene tests.",
                ModuleCategory.VISUALS
        ));

        register(new Module(
                "Coordinates",
                "Player position information module.",
                ModuleCategory.PLAYER
        ));

        register(new Module(
                "World Info",
                "World and dimension information module.",
                ModuleCategory.WORLD
        ));

        register(new Module(
                "FPS Counter",
                "Frame-rate display module.",
                ModuleCategory.HUD
        ));
        register(new Module(
                "Keystrokes",
                "Keyboard state display module.",
                ModuleCategory.HUD
        ));
        register(new Module(
                "Target HUD",
                "Displays non-player entity health and local diagnostic information.",
                ModuleCategory.HUD
        ));
    }

    public void register(Module module) {
        modules.add(module);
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
}
