package dev.nexus.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.nexus.client.NexusClient;
import dev.nexus.client.hud.HudManager;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Full client profile snapshots. Nexus-owned config files are preserved as UTF-8
 * payloads alongside an explicit module-state map for forwards compatibility.
 */
public final class ProfileManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path directory;

    public ProfileManager() {
        directory = Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config").resolve("nexus-profiles");
    }

    public List<String> listProfiles() {
        try {
            if (!Files.isDirectory(directory)) return List.of();
            try (var paths = Files.list(directory)) {
                return paths.filter(p -> p.getFileName().toString().endsWith(".json"))
                        .map(p -> p.getFileName().toString().replaceFirst("\\.json$", ""))
                        .sorted(Comparator.naturalOrder())
                        .toList();
            }
        } catch (IOException exception) {
            NexusClient.LOGGER.warn("Could not list NEXUS profiles", exception);
            return List.of();
        }
    }

    public boolean createProfile(String name) {
        String safe = sanitize(name);
        if (safe.isEmpty() || profilePath(safe) == null) return false;
        if (Files.exists(profilePath(safe))) return false;
        return writeProfile(safe, capture(safe));
    }

    public String duplicateActiveProfile() {
        String active = sanitize(activeProfile());
        if (active.isEmpty()) active = "default";
        String base = active.length() > 25 ? active.substring(0, 25) : active;
        String candidate = base + "_copy";
        int suffix = 2;
        while (Files.exists(profilePath(candidate))) {
            String tail = "_copy" + suffix++;
            int allowed = Math.max(1, 32 - tail.length());
            candidate = (base.length() > allowed ? base.substring(0, allowed) : base) + tail;
        }
        return duplicateProfile(active, candidate) ? candidate : "";
    }

    public boolean duplicateProfile(String sourceName, String duplicateName) {
        String source = sanitize(sourceName);
        String target = sanitize(duplicateName);
        if (source.isEmpty() || target.isEmpty() || source.equalsIgnoreCase(target)
                || Files.exists(profilePath(target))) return false;
        String json = exportProfile(source);
        if (json.isBlank()) return false;
        try {
            JsonObject copy = JsonParser.parseString(json).getAsJsonObject();
            copy.addProperty("name", target);
            return writeProfile(target, copy);
        } catch (RuntimeException exception) {
            NexusClient.LOGGER.warn("Could not duplicate NEXUS profile", exception);
            return false;
        }
    }

    public boolean saveProfile(String name) {
        String safe = sanitize(name);
        if (safe.isEmpty()) return false;
        boolean saved = writeProfile(safe, capture(safe));
        if (saved) writeActive(safe);
        return saved;
    }

    public boolean deleteProfile(String name) {
        String safe = sanitize(name);
        if (safe.isEmpty()) return false;
        try {
            boolean removed = Files.deleteIfExists(profilePath(safe));
            if (removed && activeProfile().equalsIgnoreCase(safe)) {
                String fallback = listProfiles().stream().findFirst().orElse("default");
                if (!Files.exists(profilePath(fallback))) {
                    writeProfile(fallback, capture(fallback));
                }
                writeActive(fallback);
                switchProfile(fallback);
            }
            return removed;
        } catch (IOException exception) {
            NexusClient.LOGGER.warn("Could not delete NEXUS profile '{}'", safe, exception);
            return false;
        }
    }

    public boolean switchProfile(String name) {
        String safe = sanitize(name);
        Path path = profilePath(safe);
        if (safe.isEmpty() || !Files.isRegularFile(path)) return false;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
            JsonObject files = root.has("configFiles") ? root.getAsJsonObject("configFiles") : new JsonObject();

            Path config = directory.getParent();
            try (var stream = Files.list(config)) {
                stream.filter(p -> p.getFileName().toString().startsWith("nexus-"))
                        .filter(Files::isRegularFile)
                        .forEach(p -> {
                            try { Files.deleteIfExists(p); }
                            catch (IOException e) { NexusClient.LOGGER.warn("Could not clear {}", p, e); }
                        });
            }

            for (Map.Entry<String, JsonElement> entry : files.entrySet()) {
                String fileName = entry.getKey();
                if (!fileName.matches("nexus-[A-Za-z0-9._-]+")) continue;
                byte[] bytes = Base64.getDecoder().decode(entry.getValue().getAsString());
                Files.write(config.resolve(fileName), bytes);
            }

            if (root.has("modules")) {
                JsonObject states = root.getAsJsonObject("modules");
                NexusClient.MODULES.all().forEach(module -> {
                    if (states.has(module.name())) {
                        module.setEnabled(states.get(module.name()).getAsBoolean());
                    }
                });
                NexusClient.MODULES.saveSettings();
            }

            if (NexusClient.KEYBINDS != null) NexusClient.KEYBINDS.loadSettings();
            HudManager.INSTANCE.load();
            ThemeManager.INSTANCE.load();
            ClientConfig.INSTANCE.load();

            if (NexusClient.KEYBINDS != null && root.has("keybinds")) {
                JsonObject keys = root.getAsJsonObject("keybinds");
                Map<String, Integer> bindings = new java.util.LinkedHashMap<>();
                for (Map.Entry<String, JsonElement> entry : keys.entrySet()) {
                    try { bindings.put(entry.getKey(), entry.getValue().getAsInt()); }
                    catch (RuntimeException ignored) { }
                }
                NexusClient.KEYBINDS.importBindings(bindings);
            }

            if (root.has("hud")) {
                JsonObject hud = root.getAsJsonObject("hud");
                for (Map.Entry<String, JsonElement> entry : hud.entrySet()) {
                    if (!entry.getValue().isJsonObject()) continue;
                    HudManager.INSTANCE.getById(entry.getKey()).ifPresent(element -> {
                        JsonObject item = entry.getValue().getAsJsonObject();
                        if (item.has("enabled")) element.setEnabled(item.get("enabled").getAsBoolean());
                        if (item.has("x")) element.setX(item.get("x").getAsInt());
                        if (item.has("y")) element.setY(item.get("y").getAsInt());
                        if (item.has("scale")) element.setScale(item.get("scale").getAsFloat());
                        if (item.has("opacity")) element.setOpacity(item.get("opacity").getAsFloat());
                    });
                }
                HudManager.INSTANCE.save();
            }

            if (root.has("theme")) {
                try {
                    ThemeManager.INSTANCE.setTheme(
                            ThemeManager.Theme.valueOf(root.get("theme").getAsString()));
                } catch (IllegalArgumentException ignored) { }
            }
            if (root.has("performanceMode")) {
                ClientConfig.INSTANCE.setPerformanceMode(
                        root.get("performanceMode").getAsBoolean());
            } else {
                ClientConfig.INSTANCE.applyPerformanceMode();
            }
            writeActive(safe);
            return true;
        } catch (Exception exception) {
            NexusClient.LOGGER.warn("Could not load NEXUS profile '{}'", safe, exception);
            return false;
        }
    }

    public boolean renameProfile(String oldName, String newName) {
        String oldSafe = sanitize(oldName);
        String newSafe = sanitize(newName);
        if (oldSafe.isEmpty() || newSafe.isEmpty() || Files.exists(profilePath(newSafe))) return false;
        Path oldPath = profilePath(oldSafe);
        if (!Files.isRegularFile(oldPath)) return false;
        try {
            JsonObject json = JsonParser.parseString(Files.readString(oldPath)).getAsJsonObject();
            json.addProperty("name", newSafe);
            if (!writeProfile(newSafe, json)) return false;
            Files.deleteIfExists(oldPath);
            if (activeProfile().equalsIgnoreCase(oldSafe)) writeActive(newSafe);
            return true;
        } catch (Exception exception) {
            NexusClient.LOGGER.warn("Could not rename NEXUS profile", exception);
            return false;
        }
    }

    public String exportProfile(String name) {
        String safe = sanitize(name);
        Path path = profilePath(safe);
        if (safe.isEmpty() || !Files.isRegularFile(path)) return "";
        try {
            return Files.readString(path);
        } catch (IOException exception) {
            NexusClient.LOGGER.warn("Could not export NEXUS profile", exception);
            return "";
        }
    }

    public boolean importProfile(String json) {
        if (json == null || json.isBlank() || json.length() > 2_000_000) {
            notifyImportFailure();
            return false;
        }
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            String name = sanitize(root.has("name") ? root.get("name").getAsString() : "imported");
            if (name.isEmpty() || !root.has("configFiles") || !root.get("configFiles").isJsonObject()
                    || !root.has("modules") || !root.get("modules").isJsonObject()) {
                notifyImportFailure();
                return false;
            }

            JsonObject modules = root.getAsJsonObject("modules");
            for (Map.Entry<String, JsonElement> entry : modules.entrySet()) {
                if (!entry.getValue().isJsonPrimitive()
                        || !entry.getValue().getAsJsonPrimitive().isBoolean()) {
                    notifyImportFailure();
                    return false;
                }
            }

            JsonObject configFiles = root.getAsJsonObject("configFiles");
            for (Map.Entry<String, JsonElement> entry : configFiles.entrySet()) {
                String fileName = entry.getKey();
                if (!fileName.matches("nexus-[A-Za-z0-9._-]+")
                        || !entry.getValue().isJsonPrimitive()
                        || !entry.getValue().getAsJsonPrimitive().isString()) {
                    notifyImportFailure();
                    return false;
                }
                Base64.getDecoder().decode(entry.getValue().getAsString());
            }

            if (root.has("keybinds") && !root.get("keybinds").isJsonObject()) {
                notifyImportFailure();
                return false;
            }
            if (root.has("hud") && !root.get("hud").isJsonObject()) {
                notifyImportFailure();
                return false;
            }
            root.addProperty("name", name);
            return writeProfile(name, root);
        } catch (Exception exception) {
            NexusClient.LOGGER.warn("Invalid NEXUS profile JSON", exception);
            notifyImportFailure();
            return false;
        }
    }

    private void notifyImportFailure() {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.player != null) {
                if (mc.gui != null) {
                    mc.gui.getChat().addClientSystemMessage(Component.literal(
                            "[NEXUS] Импорт отклонён: повреждённый JSON или структура профиля"));
                }
            }
        });
    }

    public String activeProfile() {
        Path path = directory.resolve("active.txt");
        try {
            return Files.isRegularFile(path) ? sanitize(Files.readString(path).trim()) : "default";
        } catch (IOException exception) {
            return "default";
        }
    }

    public void ensureDefault() {
        try {
            Files.createDirectories(directory);
            if (!Files.exists(profilePath("default"))) {
                writeProfile("default", capture("default"));
            }
            if (!Files.exists(directory.resolve("active.txt"))) writeActive("default");
        } catch (IOException exception) {
            NexusClient.LOGGER.warn("Could not initialize default NEXUS profile", exception);
        }
    }

    private JsonObject capture(String name) {
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", 1);
        root.addProperty("name", name);
        root.addProperty("clientVersion", NexusClient.VERSION);

        JsonObject modules = new JsonObject();
        NexusClient.MODULES.all().forEach(module ->
                modules.addProperty(module.name(), module.isEnabled()));
        root.add("modules", modules);

        JsonObject keybinds = new JsonObject();
        if (NexusClient.KEYBINDS != null) {
            NexusClient.KEYBINDS.exportBindings().forEach(keybinds::addProperty);
        }
        root.add("keybinds", keybinds);

        JsonObject hud = new JsonObject();
        HudManager.INSTANCE.getAll().forEach(element -> {
            JsonObject item = new JsonObject();
            item.addProperty("enabled", element.isEnabled());
            item.addProperty("x", element.getX());
            item.addProperty("y", element.getY());
            item.addProperty("scale", element.getScale());
            item.addProperty("opacity", element.getOpacity());
            hud.add(element.getId(), item);
        });
        root.add("hud", hud);
        root.addProperty("theme", ThemeManager.INSTANCE.current().name());
        root.addProperty("performanceMode", ClientConfig.INSTANCE.isPerformanceMode());

        JsonObject files = new JsonObject();
        Path config = directory.getParent();
        try {
            if (Files.isDirectory(config)) {
                try (var stream = Files.list(config)) {
                    stream.filter(Files::isRegularFile)
                            .filter(p -> p.getFileName().toString().startsWith("nexus-"))
                            .sorted()
                            .forEach(path -> {
                                try {
                                    files.addProperty(path.getFileName().toString(),
                                            Base64.getEncoder().encodeToString(Files.readAllBytes(path)));
                                } catch (IOException exception) {
                                    NexusClient.LOGGER.warn("Could not snapshot {}", path, exception);
                                }
                            });
                }
            }
        } catch (IOException exception) {
            NexusClient.LOGGER.warn("Could not snapshot NEXUS config files", exception);
        }
        root.add("configFiles", files);
        return root;
    }

    private boolean writeProfile(String name, JsonObject root) {
        try {
            Files.createDirectories(directory);
            Files.writeString(profilePath(name), GSON.toJson(root), StandardCharsets.UTF_8);
            return true;
        } catch (IOException exception) {
            NexusClient.LOGGER.warn("Could not write NEXUS profile '{}'", name, exception);
            return false;
        }
    }

    private void writeActive(String name) {
        try {
            Files.createDirectories(directory);
            Files.writeString(directory.resolve("active.txt"), name, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            NexusClient.LOGGER.warn("Could not write active NEXUS profile", exception);
        }
    }

    private Path profilePath(String name) {
        return directory.resolve(name + ".json").normalize();
    }

    private String sanitize(String value) {
        if (value == null) return "";
        String safe = value.trim().replaceAll("[^A-Za-z0-9 _-]", "");
        if (safe.length() > 32) safe = safe.substring(0, 32);
        return safe.trim();
    }
}
