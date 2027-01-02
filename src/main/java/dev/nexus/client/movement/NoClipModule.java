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

/** Local singleplayer collision test with guaranteed noPhysics restoration. */
public final class NoClipModule {
    private boolean enabled;
    private boolean autoMode = true;
    private String mode = "LocalOnly";

    private float speed = 1.0F;
    private float verticalBoost;
    private boolean resetFall = true;

    private Player capturedPlayer;
    private boolean previousNoPhysics;

    public void onTick(Minecraft mc, float dt) {
        if (!enabled || mc == null || mc.player == null) {
            restorePhysics();
            return;
        }

        // Hard guard: collision changes are never applied in multiplayer.
        if (!mc.hasSingleplayerServer() || !"LocalOnly".equals(resolveMode())) {
            restorePhysics();
            return;
        }

        Player player = mc.player;
        capturePhysicsState(player);
        player.noPhysics = true;
        player.setOnGround(false);

        if (resetFall) player.fallDistance = 0.0F;

        Vec3 motion = player.getDeltaMovement();
        double horizontalLength = Math.sqrt(motion.x * motion.x + motion.z * motion.z);
        double horizontalLimit = 0.2873D * speed;
        if (horizontalLength > horizontalLimit && horizontalLength > 1.0E-7D) {
            double scale = horizontalLimit / horizontalLength;
            motion = new Vec3(motion.x * scale, motion.y, motion.z * scale);
        }

        double y = Math.max(-0.8D, Math.min(0.8D, motion.y + verticalBoost));
        player.setDeltaMovement(motion.x, y, motion.z);
    }

    private void capturePhysicsState(Player player) {
        if (capturedPlayer == player) return;
        restorePhysics();
        capturedPlayer = player;
        previousNoPhysics = player.noPhysics;
    }

    private void restorePhysics() {
        if (capturedPlayer != null) {
            capturedPlayer.noPhysics = previousNoPhysics;
            capturedPlayer = null;
        }
    }

    public void onDisable() {
        restorePhysics();
    }

    private String resolveMode() {
        if (!autoMode) return mode;
        String profileMode = ServerProfileManager.get().getNoClipMode();
        return profileMode == null ? "Off" : profileMode;
    }

    public boolean isEnabled() { return enabled; }

    public void setEnabled(boolean value) {
        if (enabled == value) return;
        enabled = value;
        if (!value) onDisable();
    }

    public boolean isAutoMode() { return autoMode; }

    public void setAutoMode(boolean value) {
        autoMode = value;
        saveSettings();
    }

    public String getMode() { return mode; }

    public void setMode(String value) {
        mode = "LocalOnly".equalsIgnoreCase(value) ? "LocalOnly" : "Off";
        saveSettings();
    }

    public float getSpeed() { return speed; }

    public void setSpeed(float value) {
        speed = clamp(value, 0.1F, 5.0F);
        saveSettings();
    }

    public float getVerticalBoost() { return verticalBoost; }

    public void setVerticalBoost(float value) {
        verticalBoost = clamp(value, -0.5F, 0.5F);
        saveSettings();
    }

    public boolean isResetFall() { return resetFall; }

    public void setResetFall(boolean value) {
        resetFall = value;
        saveSettings();
    }

    public void resetSettings() {
        autoMode = true;
        mode = "LocalOnly";
        speed = 1.0F;
        verticalBoost = 0.0F;
        resetFall = true;
        saveSettings();
    }

    public void loadSettings() {
        Path path = settingsPath();
        if (!Files.isRegularFile(path)) return;

        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
            autoMode = Boolean.parseBoolean(properties.getProperty("autoMode", "true"));
            mode = "LocalOnly".equalsIgnoreCase(properties.getProperty("mode", "LocalOnly"))
                    ? "LocalOnly" : "Off";
            speed = clamp(parseFloat(properties, "speed", 1.0F), 0.1F, 5.0F);
            verticalBoost = clamp(parseFloat(properties, "verticalBoost", 0.0F), -0.5F, 0.5F);
            resetFall = Boolean.parseBoolean(properties.getProperty("resetFall", "true"));
        } catch (IOException exception) {
            System.err.println("[NEXUS] Could not load NoClip settings: "
                    + exception.getMessage());
        }
    }

    private void saveSettings() {
        Properties properties = new Properties();
        properties.setProperty("autoMode", Boolean.toString(autoMode));
        properties.setProperty("mode", mode);
        properties.setProperty("speed", Float.toString(speed));
        properties.setProperty("verticalBoost", Float.toString(verticalBoost));
        properties.setProperty("resetFall", Boolean.toString(resetFall));

        Path path = settingsPath();
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream output = Files.newOutputStream(path)) {
                properties.store(output, "NEXUS local NoClip test settings");
            }
        } catch (IOException exception) {
            System.err.println("[NEXUS] Could not save NoClip settings: "
                    + exception.getMessage());
        }
    }

    private static Path settingsPath() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config")
                .resolve("nexus-noclip.properties");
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
