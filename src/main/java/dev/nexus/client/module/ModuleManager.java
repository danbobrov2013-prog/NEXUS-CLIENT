package dev.nexus.client.module;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

public final class ModuleManager {
    private final List<Module> modules = new ArrayList<>();

    public void registerDefaults() {
        register(new Module("Entity Debug", "Show diagnostic labels for visible entities in your test world.", ModuleCategory.VISUALS));
        register(new Module("Block Outline", "Improve the selected block outline for building tests.", ModuleCategory.VISUALS));
        register(new Module("FPS Counter", "Display the current frame rate.", ModuleCategory.HUD));
        register(new Module("Coordinates", "Display your current XYZ position.", ModuleCategory.HUD));
        register(new Module("Keystrokes", "Display movement key states.", ModuleCategory.HUD));
        register(new Module("World Info", "Display dimension and biome information.", ModuleCategory.WORLD));
        register(new Module("Target HUD", "Show local singleplayer non-player entity health, distance, view angle, and rotation diagnostics.", ModuleCategory.HUD));
        register(new Module("Combat Diagnostics", "Preview local non-player entity selection and required angles; no attacks or camera changes.", ModuleCategory.HUD));
    }

    public void register(Module module) {
        modules.add(module);
    }

    public List<Module> all() {
        return Collections.unmodifiableList(modules);
    }

    public List<Module> byCategory(ModuleCategory category) {
        return modules.stream().filter(module -> module.category() == category).toList();
    }

    public Optional<Module> find(String name) {
        return modules.stream().filter(module -> module.name().equalsIgnoreCase(name)).findFirst();
    }
}
