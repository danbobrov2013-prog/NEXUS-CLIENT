package dev.nexus.client.module;

import dev.nexus.client.NexusClient;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/**
 * Stores named snapshots of module enabled states in config/nexus-profiles.properties.
 */
public final class ProfileManager {
    private final ModuleManager modules;

    public ProfileManager(ModuleManager modules) {
        this.modules = modules;
    }

    public boolean save(String profileName) {
        String name = normalizeName(profileName);
        if (name.isEmpty()) {
            return false;
        }

        Properties properties = read();
        String prefix = "profile." + toId(name) + ".";
        properties.setProperty(prefix + "name", name);

        for (Module module : modules.all()) {
            properties.setProperty(prefix + "module." + toId(module.name()),
                    Boolean.toString(module.isEnabled()));
        }

        return write(properties);
    }

    public boolean load(String profileName) {
        String name = normalizeName(profileName);
        if (name.isEmpty()) {
            return false;
        }

        Properties properties = read();
        String prefix = "profile." + toId(name) + ".";
        if (properties.getProperty(prefix + "name") == null) {
            return false;
        }

        for (Module module : modules.all()) {
            String value = properties.getProperty(
                    prefix + "module." + toId(module.name())
            );
            if (value != null) {
                module.setEnabled(Boolean.parseBoolean(value));
            }
        }

        modules.saveSettings();
        return true;
    }

    public boolean exists(String profileName) {
        String name = normalizeName(profileName);
        return !name.isEmpty()
                && read().getProperty("profile." + toId(name) + ".name") != null;
    }

    public List<String> list() {
        Properties properties = read();
        List<String> names = new ArrayList<>();
        for (String key : properties.stringPropertyNames()) {
            if (key.startsWith("profile.") && key.endsWith(".name")) {
                String name = properties.getProperty(key);
                if (name != null && !name.isBlank()) {
                    names.add(name);
                }
            }
        }
        names.sort(Comparator.comparing(value -> value.toLowerCase(Locale.ROOT)));
        return List.copyOf(names);
    }

    private Properties read() {
        Properties properties = new Properties();
        Path path = settingsPath();
        if (!Files.isRegularFile(path)) {
            return properties;
        }

        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
        } catch (IOException exception) {
            NexusClient.LOGGER.warn("Could not read NEXUS profiles", exception);
        }
        return properties;
    }

    private boolean write(Properties properties) {
        Path path = settingsPath();
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream output = Files.newOutputStream(path)) {
                properties.store(output, "NEXUS saved profiles");
            }
            return true;
        } catch (IOException exception) {
            NexusClient.LOGGER.warn("Could not save NEXUS profiles", exception);
            return false;
        }
    }

    private Path settingsPath() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config")
                .resolve("nexus-profiles.properties");
    }

    private static String normalizeName(String name) {
        if (name == null) {
            return "";
        }
        String value = name.trim();
        if (value.length() > 24) {
            value = value.substring(0, 24);
        }
        return value.replaceAll("[^a-zA-Z0-9 _-]", "").trim();
    }

    private static String toId(String value) {
        return value.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
    }
}
