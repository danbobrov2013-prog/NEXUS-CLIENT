package dev.nexus.client.movement;

import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Selects a local movement-test profile.
 * Multiplayer sessions always resolve to Off; server names and addresses
 * are never inspected or stored.
 */
public final class ServerProfileManager {
    private static final ServerProfileManager INSTANCE = new ServerProfileManager();

    private boolean allowSpiderInSingleplayer = true;
    private boolean allowNoClipInSingleplayer = true;
    private boolean localWorldActive;
    private String activeServerKey = "unknown";
    private Profile activeProfile = Profile.defaultProfile();

    public static ServerProfileManager get() {
        return INSTANCE;
    }

    private ServerProfileManager() {
        loadSettings();
    }

    public void onJoin(Minecraft mc) {
        localWorldActive = mc != null && mc.hasSingleplayerServer();
        activeServerKey = localWorldActive ? "singleplayer" : "multiplayer";
        refreshProfile();
    }

    public void onLeave() {
        localWorldActive = false;
        activeServerKey = "unknown";
        refreshProfile();
    }

    public void refresh(Minecraft mc) {
        boolean local = mc != null && mc.player != null && mc.hasSingleplayerServer();
        if (local != localWorldActive) {
            localWorldActive = local;
            activeServerKey = local ? "singleplayer" : (mc != null && mc.player != null
                    ? "multiplayer" : "unknown");
            refreshProfile();
        }
    }

    public String getSpiderMode() {
        return activeProfile.spiderMode;
    }

    public String getNoClipMode() {
        return activeProfile.noClipMode;
    }

    public String getActiveServerKey() {
        return activeServerKey;
    }

    public Profile getActiveProfile() {
        return activeProfile;
    }

    public boolean isAllowSpiderInSingleplayer() {
        return allowSpiderInSingleplayer;
    }

    public void setAllowSpiderInSingleplayer(boolean value) {
        allowSpiderInSingleplayer = value;
        refreshProfile();
        saveSettings();
    }

    public boolean isAllowNoClipInSingleplayer() {
        return allowNoClipInSingleplayer;
    }

    public void setAllowNoClipInSingleplayer(boolean value) {
        allowNoClipInSingleplayer = value;
        refreshProfile();
        saveSettings();
    }

    private void refreshProfile() {
        if (!localWorldActive) {
            activeProfile = Profile.defaultProfile();
            return;
        }

        activeProfile = new Profile(
                allowSpiderInSingleplayer ? "Local" : "Off",
                allowNoClipInSingleplayer ? "LocalOnly" : "Off",
                true
        );
    }

    public void loadSettings() {
        Path path = settingsPath();
        if (!Files.isRegularFile(path)) return;

        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
            allowSpiderInSingleplayer = Boolean.parseBoolean(
                    properties.getProperty("allowSpiderInSingleplayer", "true"));
            allowNoClipInSingleplayer = Boolean.parseBoolean(
                    properties.getProperty("allowNoClipInSingleplayer", "true"));
            refreshProfile();
        } catch (IOException exception) {
            System.err.println("[NEXUS] Could not load local movement profile: "
                    + exception.getMessage());
        }
    }

    public void saveSettings() {
        Properties properties = new Properties();
        properties.setProperty("allowSpiderInSingleplayer",
                Boolean.toString(allowSpiderInSingleplayer));
        properties.setProperty("allowNoClipInSingleplayer",
                Boolean.toString(allowNoClipInSingleplayer));

        Path path = settingsPath();
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream output = Files.newOutputStream(path)) {
                properties.store(output, "NEXUS local movement test profile");
            }
        } catch (IOException exception) {
            System.err.println("[NEXUS] Could not save local movement profile: "
                    + exception.getMessage());
        }
    }

    private static Path settingsPath() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config")
                .resolve("nexus-server-profiles.properties");
    }

    public static final class Profile {
        public final String spiderMode;
        public final String noClipMode;
        public final boolean localOnly;

        public Profile(String spiderMode, String noClipMode, boolean localOnly) {
            this.spiderMode = spiderMode;
            this.noClipMode = noClipMode;
            this.localOnly = localOnly;
        }

        public static Profile defaultProfile() {
            return new Profile("Off", "Off", false);
        }
    }
}
