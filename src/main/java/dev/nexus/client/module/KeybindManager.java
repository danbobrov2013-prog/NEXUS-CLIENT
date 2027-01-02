package dev.nexus.client.module;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nexus.client.NexusClient;
import dev.nexus.client.gui.NexusChatCommands;
import dev.nexus.client.ui.ToastManager;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Owns persistent module key mappings. All bindings are client-side.
 */
public final class KeybindManager {
    public record Entry(String moduleName, String keyName, boolean enabled) {}

    private final ModuleManager modules;
    private final Map<String, KeyMapping> mappings = new LinkedHashMap<>();
    private String capturingModule;
    private boolean suppressNextTick;
    private String pendingModule;
    private String pendingConflictModule;
    private int pendingKeyCode = GLFW.GLFW_KEY_UNKNOWN;
    private final KeybindConflictHelper conflictHelper;

    public KeybindManager(ModuleManager modules) {
        this.modules = modules;
        this.conflictHelper = new KeybindConflictHelper(this);

        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath(NexusClient.MOD_ID, "modules")
        );

        for (Module module : modules.all()) {
            String id = "key.nexus.module." + toId(module.name());
            KeyMapping mapping = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                    id,
                    InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_UNKNOWN,
                    category
            ));
            mappings.put(module.name(), mapping);
        }

        loadSettings();
    }

    public void tick(Minecraft client) {
        if (capturingModule != null || suppressNextTick || client.screen != null) {
            drainClicks();
            suppressNextTick = false;
            return;
        }

        boolean changed = false;
        for (Module module : modules.all()) {
            KeyMapping mapping = mappings.get(module.name());
            if (mapping == null) {
                continue;
            }

            while (mapping.consumeClick()) {
                if (client.player == null) {
                    continue;
                }
                module.toggle();
                ToastManager.INSTANCE.push(module.name() + " → "
                        + (module.isEnabled() ? "ON" : "OFF"));
                changed = true;
            }
        }

        if (changed) {
            modules.saveSettings();
        }
    }

    private void drainClicks() {
        for (KeyMapping mapping : mappings.values()) {
            while (mapping.consumeClick()) {
                // Discard presses captured by a screen or binding dialog.
            }
        }
    }

    public Map<String, Integer> exportBindings() {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (Map.Entry<String, KeyMapping> entry : mappings.entrySet()) {
            result.put(entry.getKey(),
                    KeyMappingHelper.getBoundKeyOf(entry.getValue()).getValue());
        }
        return Map.copyOf(result);
    }

    public void importBindings(Map<String, Integer> bindings) {
        for (KeyMapping mapping : mappings.values()) {
            mapping.setKey(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_UNKNOWN));
        }
        java.util.Set<Integer> used = new java.util.HashSet<>();
        for (Map.Entry<String, Integer> entry : bindings.entrySet()) {
            KeyMapping mapping = mappings.get(entry.getKey());
            if (mapping == null || entry.getValue() == null) continue;
            int code = entry.getValue();
            if (code == GLFW.GLFW_KEY_UNKNOWN || code == GLFW.GLFW_KEY_RIGHT_SHIFT
                    || code == GLFW.GLFW_KEY_RIGHT_CONTROL || code == GLFW.GLFW_KEY_C
                    || !used.add(code)) continue;
            mapping.setKey(InputConstants.Type.KEYSYM.getOrCreate(code));
        }
        KeyMapping.resetMapping();
        saveSettings();
    }

    public List<Entry> entries() {
        List<Entry> result = new ArrayList<>();
        for (Module module : modules.all()) {
            KeyMapping mapping = mappings.get(module.name());
            String keyName = mapping == null || mapping.isUnbound()
                    ? "UNBOUND"
                    : mapping.getTranslatedKeyMessage().getString();
            result.add(new Entry(module.name(), keyName, module.isEnabled()));
        }
        return List.copyOf(result);
    }

    public void beginCapture(String moduleName) {
        if (mappings.containsKey(moduleName)) {
            capturingModule = moduleName;
            pendingModule = null;
            pendingConflictModule = null;
            pendingKeyCode = GLFW.GLFW_KEY_UNKNOWN;
        }
    }

    public boolean hasPendingConflict() {
        return pendingModule != null && pendingConflictModule != null;
    }

    public String pendingModule() {
        return pendingModule == null ? "" : pendingModule;
    }

    public String pendingConflictModule() {
        return pendingConflictModule == null ? "" : pendingConflictModule;
    }

    public void confirmConflictReplacement() {
        if (!hasPendingConflict()) return;
        String target = pendingModule;
        int keyCode = pendingKeyCode;
        pendingModule = null;
        pendingConflictModule = null;
        pendingKeyCode = GLFW.GLFW_KEY_UNKNOWN;
        assign(target, keyCode);
    }

    public void cancelConflictReplacement() {
        pendingModule = null;
        pendingConflictModule = null;
        pendingKeyCode = GLFW.GLFW_KEY_UNKNOWN;
        suppressNextTick = true;
    }

    public boolean isCapturing() {
        return capturingModule != null;
    }

    public String capturingModule() {
        return capturingModule;
    }

    public void cancelCapture() {
        capturingModule = null;
        cancelConflictReplacement();
        suppressNextTick = true;
    }

    /**
     * Returns true when the event was consumed by the binding dialog.
     * Escape cancels, Backspace/Delete clears, and Right Shift stays reserved
     * for opening the ClickGUI.
     */
    public boolean capture(int keyCode) {
        if (capturingModule == null) {
            return false;
        }

        String target = capturingModule;
        capturingModule = null;
        suppressNextTick = true;

        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT
                || keyCode == GLFW.GLFW_KEY_RIGHT_CONTROL
                || keyCode == GLFW.GLFW_KEY_C) {
            // Reserved for ClickGUI, HUD editor and Zoom.
            return true;
        }

        if (keyCode == GLFW.GLFW_KEY_BACKSPACE
                || keyCode == GLFW.GLFW_KEY_DELETE
                || keyCode == GLFW.GLFW_KEY_UNKNOWN) {
            assign(target, GLFW.GLFW_KEY_UNKNOWN);
            return true;
        }

        KeyMapping targetMapping = mappings.get(target);
        String conflict = conflictHelper.findConflict(toId(target), targetMapping);
        if (conflict != null) {
            pendingModule = target;
            pendingConflictModule = conflict;
            pendingKeyCode = keyCode;
            NexusChatCommands.tell("[NEXUS] Конфликт бинда: " + target
                    + ". Для замены: /nexus replace " + toId(target)
                    + " | отмена: /nexus cancel");
            return true;
        }

        assign(target, keyCode);
        return true;
    }

    private String findConflict(int keyCode, String excludedModule) {
        for (Map.Entry<String, KeyMapping> entry : mappings.entrySet()) {
            if (entry.getKey().equals(excludedModule) || entry.getValue().isUnbound()) continue;
            if (KeyMappingHelper.getBoundKeyOf(entry.getValue()).getValue() == keyCode) {
                return entry.getKey();
            }
        }
        return null;
    }

    public void clear(String moduleName) {
        if (mappings.containsKey(moduleName)) {
            assign(moduleName, GLFW.GLFW_KEY_UNKNOWN);
        }
    }

    public Map<String, KeyMapping> mappingsView() {
        return java.util.Collections.unmodifiableMap(mappings);
    }

    public boolean confirmConflictReplacement(String moduleId) {
        if (!hasPendingConflict() || moduleId == null
                || !toId(pendingModule).equalsIgnoreCase(moduleId)) return false;
        confirmConflictReplacement();
        return true;
    }

    private void assign(String moduleName, int keyCode) {
        KeyMapping target = mappings.get(moduleName);
        if (target == null) {
            return;
        }

        if (keyCode != GLFW.GLFW_KEY_UNKNOWN) {
            for (Map.Entry<String, KeyMapping> entry : mappings.entrySet()) {
                if (!entry.getKey().equals(moduleName)
                        && !entry.getValue().isUnbound()
                        && KeyMappingHelper.getBoundKeyOf(entry.getValue()).getValue() == keyCode) {
                    entry.getValue().setKey(
                            InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_UNKNOWN)
                    );
                }
            }
        }

        target.setKey(InputConstants.Type.KEYSYM.getOrCreate(keyCode));
        KeyMapping.resetMapping();
        saveSettings();
    }

    public void loadSettings() {
        Path path = settingsPath();
        if (!Files.isRegularFile(path)) {
            return;
        }

        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
            for (Map.Entry<String, KeyMapping> entry : mappings.entrySet()) {
                String saved = properties.getProperty("module." + toId(entry.getKey()));
                if (saved == null) {
                    continue;
                }
                int code;
                try {
                    code = Integer.parseInt(saved);
                } catch (NumberFormatException ignored) {
                    code = GLFW.GLFW_KEY_UNKNOWN;
                }
                entry.getValue().setKey(
                        InputConstants.Type.KEYSYM.getOrCreate(code)
                );
            }
            KeyMapping.resetMapping();
        } catch (IOException exception) {
            NexusClient.LOGGER.warn("Could not load NEXUS keybinds", exception);
        }
    }

    public void saveSettings() {
        Path path = settingsPath();
        Properties properties = new Properties();

        for (Map.Entry<String, KeyMapping> entry : mappings.entrySet()) {
            properties.setProperty(
                    "module." + toId(entry.getKey()),
                    Integer.toString(KeyMappingHelper.getBoundKeyOf(entry.getValue()).getValue())
            );
        }

        try {
            Files.createDirectories(path.getParent());
            try (OutputStream output = Files.newOutputStream(path)) {
                properties.store(output, "NEXUS module keybinds");
            }
        } catch (IOException exception) {
            NexusClient.LOGGER.warn("Could not save NEXUS keybinds", exception);
        }
    }

    private Path settingsPath() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config")
                .resolve("nexus-keybinds.properties");
    }

    private static String toId(String value) {
        return value.toLowerCase(java.util.Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
    }
}
