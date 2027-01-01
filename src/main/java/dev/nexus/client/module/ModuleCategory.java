package dev.nexus.client.module;

public enum ModuleCategory {
    VISUALS("Visuals"),
    HUD("HUD"),
    PLAYER("Player"),
    WORLD("World");

    private final String title;

    ModuleCategory(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}
