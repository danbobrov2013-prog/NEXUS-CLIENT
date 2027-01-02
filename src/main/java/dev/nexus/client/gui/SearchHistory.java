package dev.nexus.client.gui;

import dev.nexus.client.NexusClient;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/** Last five non-empty ClickGUI searches, persisted between sessions. */
public final class SearchHistory {
    public static final SearchHistory INSTANCE = new SearchHistory();
    private static final int LIMIT = 5;
    private final List<String> entries = new ArrayList<>();

    private SearchHistory() { load(); }

    public synchronized List<String> recent() {
        return List.copyOf(entries);
    }

    public synchronized void add(String query) {
        if (query == null) return;
        String value = query.trim();
        if (value.isEmpty()) return;
        entries.removeIf(item -> item.equalsIgnoreCase(value));
        entries.add(0, value.length() > 64 ? value.substring(0, 64) : value);
        while (entries.size() > LIMIT) entries.remove(entries.size() - 1);
        save();
    }

    public synchronized void load() {
        entries.clear();
        Path path = path();
        if (!Files.isRegularFile(path)) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            p.load(in);
            for (int i = 0; i < LIMIT; i++) {
                String value = p.getProperty("query." + i, "").trim();
                if (!value.isEmpty() && !entries.contains(value)) entries.add(value);
            }
        } catch (IOException exception) {
            NexusClient.LOGGER.warn("Could not load NEXUS search history", exception);
        }
    }

    private synchronized void save() {
        Properties p = new Properties();
        for (int i = 0; i < entries.size(); i++) {
            p.setProperty("query." + i, entries.get(i));
        }
        Path path = path();
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream out = Files.newOutputStream(path)) {
                p.store(out, "NEXUS recent search history");
            }
        } catch (IOException exception) {
            NexusClient.LOGGER.warn("Could not save NEXUS search history", exception);
        }
    }

    private Path path() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config").resolve("nexus-search.properties");
    }
}
