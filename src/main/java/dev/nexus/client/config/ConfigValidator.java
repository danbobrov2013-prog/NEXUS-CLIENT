package dev.nexus.client.config;

import dev.nexus.client.NexusClient;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Validates known numeric NEXUS settings without rewriting unknown properties.
 * Values are clamped only when their key is explicitly recognized.
 */
public final class ConfigValidator {
    private record Bounds(double min, double max) {}
    private static final Map<String, Bounds> BOUNDS = new LinkedHashMap<>();

    static {
        BOUNDS.put("scale", new Bounds(0.5, 2.0));
        BOUNDS.put("opacity", new Bounds(0.2, 1.0));
        BOUNDS.put("range", new Bounds(1.0, 128.0));
        BOUNDS.put("size", new Bounds(16.0, 96.0));
        BOUNDS.put("maxdistance", new Bounds(1.0, 128.0));
        BOUNDS.put("maxangled eg", new Bounds(1.0, 15.0));
        BOUNDS.put("maxangledeg", new Bounds(1.0, 15.0));
        BOUNDS.put("cps", new Bounds(1.0, 25.0));
        BOUNDS.put("randomdelayms", new Bounds(0.0, 50.0));
        BOUNDS.put("delayms", new Bounds(50.0, 200.0));
        BOUNDS.put("hpthreshold", new Bounds(1.0, 20.0));
        BOUNDS.put("hungerthreshold", new Bounds(1.0, 20.0));
        BOUNDS.put("horizontalpercent", new Bounds(0.0, 100.0));
        BOUNDS.put("verticalpercent", new Bounds(0.0, 100.0));
        BOUNDS.put("x", new Bounds(0.0, 16384.0));
        BOUNDS.put("y", new Bounds(0.0, 16384.0));
    }

    private ConfigValidator() {}

    public static void validate() {
        Path directory = Minecraft.getInstance().gameDirectory.toPath().resolve("config");
        if (!Files.isDirectory(directory)) return;

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(directory, "nexus-*.properties")) {
            for (Path file : stream) validateFile(file);
        } catch (IOException exception) {
            NexusClient.LOGGER.warn("NEXUS config scan failed", exception);
            appendLog(directory, "Config scan failed: " + exception);
        }
    }

    private static void validateFile(Path file) {
        Properties properties = new Properties();
        boolean changed = false;
        StringBuilder warnings = new StringBuilder();
        try (var input = Files.newInputStream(file)) {
            properties.load(input);
        } catch (IOException exception) {
            appendLog(file.getParent(), "Cannot read " + file.getFileName() + ": " + exception);
            return;
        }

        for (String key : properties.stringPropertyNames()) {
            String normalized = key.toLowerCase(java.util.Locale.ROOT)
                    .replace("_", "").replace("-", "").replace(" ", "");
            Bounds bounds = BOUNDS.get(normalized);
            if (bounds == null) continue;

            String raw = properties.getProperty(key);
            try {
                double value = Double.parseDouble(raw.trim());
                if (!Double.isFinite(value)) throw new NumberFormatException("non-finite");
                double clamped = Math.max(bounds.min(), Math.min(bounds.max(), value));
                if (Double.compare(value, clamped) != 0) {
                    String replacement = raw.contains(".")
                            ? Double.toString(clamped)
                            : Long.toString(Math.round(clamped));
                    properties.setProperty(key, replacement);
                    warnings.append(file.getFileName()).append(": ")
                            .append(key).append(" clamped ")
                            .append(raw).append(" -> ").append(replacement).append('\n');
                    changed = true;
                }
            } catch (NumberFormatException exception) {
                warnings.append(file.getFileName()).append(": invalid numeric value ")
                        .append(key).append('=').append(raw).append('\n');
            }
        }

        if (changed) {
            try (var output = Files.newOutputStream(file)) {
                properties.store(output, "NEXUS validated configuration");
            } catch (IOException exception) {
                warnings.append("Could not save ").append(file.getFileName())
                        .append(": ").append(exception).append('\n');
            }
        }
        if (!warnings.isEmpty()) {
            appendLog(file.getParent(), warnings.toString());
            NexusClient.LOGGER.warn("NEXUS config validation warnings:\n{}", warnings);
        }
    }

    private static void appendLog(Path directory, String message) {
        try {
            Files.createDirectories(directory);
            Files.writeString(directory.resolve("nexus-config.log"),
                    "[" + Instant.now() + "] " + message
                            + (message.endsWith("\n") ? "" : "\n"),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException exception) {
            NexusClient.LOGGER.warn("Could not append NEXUS config log", exception);
        }
    }
}
