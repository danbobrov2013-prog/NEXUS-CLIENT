package dev.nexus.client.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Local singleplayer wall-climb movement test. */
public final class SpiderModule {
    private boolean enabled;
    private boolean autoMode = true;
    private String mode = "Local";
    private float climbSpeed = 0.30F;

    public void onTick(Minecraft mc, float dt) {
        if (!enabled || mc == null || mc.player == null || mc.screen != null) return;

        // Hard guard: manual settings cannot activate this in multiplayer.
        if (!mc.hasSingleplayerServer() || !"Local".equals(resolveMode())) return;

        Player player = mc.player;
        if (player.isSpectator() || player.isInWater()
                || player.isFallFlying() || !player.horizontalCollision) return;

        Vec3 motion = player.getDeltaMovement();
        player.setDeltaMovement(motion.x, Math.max(motion.y, climbSpeed), motion.z);
        player.fallDistance = 0.0F;
    }

    private String resolveMode() {
        if (!autoMode) return mode;
        String profileMode = ServerProfileManager.get().getSpiderMode();
        return profileMode == null ? "Off" : profileMode;
    }

    public boolean isEnabled() { return enabled; }

    public void setEnabled(boolean value) {
        enabled = value;
    }

    public boolean isAutoMode() { return autoMode; }

    public void setAutoMode(boolean value) {
        autoMode = value;
        saveSettings();
    }

    public String getMode() { return mode; }

    public void setMode(String value) {
        mode = "Local".equalsIgnoreCase(value) ? "Local" : "Off";
        saveSettings();
    }

    public float getClimbSpeed() { return climbSpeed; }

    public void setClimbSpeed(float value) {
        climbSpeed = clamp(value, 0.05F, 0.80F);
        saveSettings();
    }

    public void resetSettings() {
        autoMode = true;
        mode = "Local";
        climbSpeed = 0.30F;
        saveSettings();
    }

    public void loadSettings() {
        Path path = settingsPath();
        if (!Files.isRegularFile(path)) return;

        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
            autoMode = Boolean.parseBoolean(properties.getProperty("autoMode", "true"));
            mode = "Local".equalsIgnoreCase(properties.getProperty("mode", "Local"))
                    ? "Local" : "Off";
            climbSpeed = clamp(parseFloat(properties, "climbSpeed", 0.30F), 0.05F, 0.80F);
        } catch (IOException exception) {
            System.err.println("[NEXUS] Could not load Spider settings: "
                    + exception.getMessage());
        }
    }

    private void saveSettings() {
        Properties properties = new Properties();
        properties.setProperty("autoMode", Boolean.toString(autoMode));
        properties.setProperty("mode", mode);
        properties.setProperty("climbSpeed", Float.toString(climbSpeed));

        Path path = settingsPath();
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream output = Files.newOutputStream(path)) {
                properties.store(output, "NEXUS local Spider test settings");
            }
        } catch (IOException exception) {
            System.err.println("[NEXUS] Could not save Spider settings: "
                    + exception.getMessage());
        }
    }

    private static Path settingsPath() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config")
                .resolve("nexus-spider.properties");
    }

    private static float parseFloat(Properties properties, String key, float fallback) {
        try {
            return Float.parseFloat(properties.getProperty(key, Float.toString(fallback)));
        } catch (RuntimeException exception) {
            return fallback;
        }
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
