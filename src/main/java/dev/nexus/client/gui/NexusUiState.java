package dev.nexus.client.gui;

import dev.nexus.client.NexusClient;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;

/** Persistent ClickGUI category expansion state. */
public final class NexusUiState {
    private static final Set<String> COLLAPSED = new TreeSet<>();
    private static boolean loaded;

    private NexusUiState() {}

    public static synchronized boolean isCollapsed(String categoryId) {
        ensureLoaded();
        return COLLAPSED.contains(normalize(categoryId));
    }

    public static synchronized void toggle(String categoryId) {
        ensureLoaded();
        String id = normalize(categoryId);
        if (!COLLAPSED.add(id)) COLLAPSED.remove(id);
        save();
    }

    public static synchronized void setCollapsed(String categoryId, boolean collapsed) {
        ensureLoaded();
        String id = normalize(categoryId);
        if (collapsed) COLLAPSED.add(id); else COLLAPSED.remove(id);
        save();
    }

    private static void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        Properties p = new Properties();
        Path path = path();
        if (!Files.isRegularFile(path)) return;
        try (InputStream in = Files.newInputStream(path)) {
            p.load(in);
            for (String key : p.stringPropertyNames()) {
                if (key.startsWith("collapsed.")) {
                    if (Boolean.parseBoolean(p.getProperty(key))) {
                        COLLAPSED.add(normalize(key.substring("collapsed.".length())));
                    }
                }
            }
        } catch (IOException exception) {
            NexusClient.LOGGER.warn("Could not load ClickGUI state", exception);
        }
    }

    private static void save() {
        Properties p = new Properties();
        for (String id : COLLAPSED) p.setProperty("collapsed." + id, "true");
        Path path = path();
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream out = Files.newOutputStream(path)) {
                p.store(out, "NEXUS ClickGUI state");
            }
        } catch (IOException exception) {
            NexusClient.LOGGER.warn("Could not save ClickGUI state", exception);
        }
    }

    private static String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9_-]+", "_");
    }

    private static Path path() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config").resolve("nexus-ui.properties");
    }
}
