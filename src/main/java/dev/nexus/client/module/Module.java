package dev.nexus.client.module;

public final class Module {
    private final String name;
    private final String description;
    private final ModuleCategory category;
    private boolean enabled;
    private final boolean defaultEnabled;

    public Module(String name, String description, ModuleCategory category) {
        this(name, description, category, false);
    }

    public Module(String name, String description, ModuleCategory category, boolean defaultEnabled) {
        this.name = name;
        this.description = description;
        this.category = category;
        this.defaultEnabled = defaultEnabled;
        this.enabled = defaultEnabled;
    }

    public String name() { return name; }
    public String description() { return description; }
    public ModuleCategory category() { return category; }
    public boolean isEnabled() { return enabled; }
    public boolean defaultEnabled() { return defaultEnabled; }
    public boolean isModified() { return enabled != defaultEnabled; }

    public void resetToDefault() { enabled = defaultEnabled; }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public void toggle() {
        this.enabled = !this.enabled;
    }
}
