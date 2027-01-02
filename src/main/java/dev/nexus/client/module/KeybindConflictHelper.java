package dev.nexus.client.module;

import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;

import java.util.Locale;
import java.util.Map;

/** Finds another module currently using the same non-empty key mapping. */
public final class KeybindConflictHelper {
    private final KeybindManager manager;

    public KeybindConflictHelper(KeybindManager manager) {
        this.manager = manager;
    }

    /** Returns the conflicting module id, or null when the key is unused. */
    public String findConflict(String moduleId, KeyMapping key) {
        if (key == null || key.isUnbound()) return null;
        int requested = KeyMappingHelper.getBoundKeyOf(key).getValue();
        for (Map.Entry<String, KeyMapping> entry : manager.mappingsView().entrySet()) {
            String candidateId = toId(entry.getKey());
            if (candidateId.equalsIgnoreCase(moduleId) || entry.getValue().isUnbound()) continue;
            if (KeyMappingHelper.getBoundKeyOf(entry.getValue()).getValue() == requested) {
                return candidateId;
            }
        }
        return null;
    }

    private static String toId(String name) {
        return name.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
    }
}
