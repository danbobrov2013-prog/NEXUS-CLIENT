package dev.nexus.client.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

public class ServerProfileManager {
    private static final ServerProfileManager INSTANCE = new ServerProfileManager();

    private final Map<String, Profile> profiles = new HashMap<>();
    private Profile activeProfile = Profile.defaultProfile();
    private String activeServerKey = "unknown";

    public static ServerProfileManager get() { return INSTANCE; }

    private ServerProfileManager() {
        // Дефолтные маски. IP/имя сравниваются по подстроке в нижнем регистре.
        profiles.put("localhost",   new Profile("Vanilla", "Client"));
        profiles.put("127.0.0.1",   new Profile("Vanilla", "Client"));
        profiles.put("2b2t",        new Profile("Vanilla", "Client"));
        profiles.put("anarchy",     new Profile("Vanilla", "Client"));
        profiles.put("funtime",     new Profile("Matrix",  "Client"));
        profiles.put("reallyworld", new Profile("Vulcan",  "Client"));
        loadSettings();
    }

    public void onJoin(Minecraft mc) {
        if (mc == null || mc.getConnection() == null) return;

        ServerData data = mc.getConnection().getServerData();
        if (data == null) {
            activeServerKey = "localhost";
            activeProfile = new Profile("Vanilla", "Client");
            return;
        }

        String ip = data.ip == null ? "" : data.ip.toLowerCase();
        String name = data.name == null ? "" : data.name.toLowerCase();
        activeServerKey = ip;

        for (Map.Entry<String, Profile> e : profiles.entrySet()) {
            String key = e.getKey().toLowerCase();
            if (ip.contains(key) || name.contains(key)) {
                activeProfile = e.getValue();
                return;
            }
        }

        // Неизвестный сервер: консервативно Vanilla + Client
        activeProfile = new Profile("Vanilla", "Client");
    }

    /** Compatibility entry point used by the client tick hook. */
    public void refresh(Minecraft mc) {
        onJoin(mc);
    }

    public void onLeave() {
        activeProfile = Profile.defaultProfile();
        activeServerKey = "unknown";
    }

    public String getSpiderMode() { return activeProfile.spiderMode; }
    public String getNoClipMode() { return activeProfile.noClipMode; }
    public String getActiveServerKey() { return activeServerKey; }
    public Profile getActiveProfile() { return activeProfile; }

    private Path settingsPath() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config")
                .resolve("nexus-server-profiles.properties");
    }

    public void loadSettings() {
        Path path = settingsPath();
        if (!Files.isRegularFile(path)) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            p.load(in);
            for (String key : p.stringPropertyNames()) {
                String val = p.getProperty(key);
                String[] parts = val.split(",");
                if (parts.length == 2) {
                    profiles.put(key.toLowerCase(),
                            new Profile(parts[0].trim(), parts[1].trim()));
                }
            }
        } catch (IOException ignored) {}
    }

    public void saveSettings() {
        Properties p = new Properties();
        for (Map.Entry<String, Profile> e : profiles.entrySet()) {
            p.setProperty(e.getKey(), e.getValue().spiderMode + "," + e.getValue().noClipMode);
        }
        Path path = settingsPath();
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream out = Files.newOutputStream(path)) {
                p.store(out, "mask=spiderMode,noClipMode");
            }
        } catch (IOException ignored) {}
    }

    public static final class Profile {
        public final String spiderMode;
        public final String noClipMode;

        public Profile(String spiderMode, String noClipMode) {
            this.spiderMode = spiderMode;
            this.noClipMode = noClipMode;
        }

        public static Profile defaultProfile() {
            return new Profile("Vanilla", "Client");
        }
    }
}
