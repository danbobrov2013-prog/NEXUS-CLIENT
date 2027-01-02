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

/**
 * Integrated-world collision test utility.
 *
 * The original noPhysics flag is captured and restored on every exit path.
 * Multiplayer sessions are always rejected; no server profile or address can
 * enable this mode.
 */
public final class NoClipModule {
    private boolean enabled;
    private boolean adaptiveMode = true;
    private String mode = "LocalOnly";
    private float speed = 1.0F;
    private float verticalBoost;
    private boolean resetFall = true;

    private Player trackedPlayer;
    private Boolean previousNoPhysics;

    public void onTick(Minecraft mc, float deltaTimeSec) {
        if (!enabled || mc == null) {
            restorePhysics();
            return;
        }

        if (!mc.hasSingleplayerServer() || mc.player == null || mc.screen != null
                || !"LocalOnly".equals(resolveMode())
                || mc.player.isSpectator() || mc.player.isPassenger()
                || mc.player.isSleeping() || mc.player.isFallFlying()) {
            restorePhysics();
            return;
        }

        Player player = mc.player;
        if (trackedPlayer != player) {
            restorePhysics();
            trackedPlayer = player;
            previousNoPhysics = player.noPhysics;
        }

        player.noPhysics = true;
        player.setOnGround(false);
        if (resetFall) {
            player.fallDistance = 0.0F;
        }

        applyFlightInput(mc, player);
    }

    private void applyFlightInput(Minecraft mc, Player player) {
        double forward = (mc.options.keyUp.isDown() ? 1.0D : 0.0D)
                - (mc.options.keyDown.isDown() ? 1.0D : 0.0D);
        double strafe = (mc.options.keyRight.isDown() ? 1.0D : 0.0D)
                - (mc.options.keyLeft.isDown() ? 1.0D : 0.0D);

        double length = Math.sqrt(forward * forward + strafe * strafe);
        if (length > 1.0D) {
            forward /= length;
            strafe /= length;
        }

        double yaw = Math.toRadians(player.getYRot());
        double forwardX = -Math.sin(yaw);
        double forwardZ = Math.cos(yaw);
        double rightX = Math.cos(yaw);
        double rightZ = Math.sin(yaw);

        double horizontalSpeed = 0.16D * speed;
        double x = (forwardX * forward + rightX * strafe) * horizontalSpeed;
        double z = (forwardZ * forward + rightZ * strafe) * horizontalSpeed;

        double verticalSpeed = 0.16D * speed;
        double y = 0.0D;
        if (mc.options.keyJump.isDown()) {
            y = verticalSpeed + verticalBoost;
        } else if (mc.options.keyShift.isDown()) {
            y = -verticalSpeed - verticalBoost;
        }

        player.setDeltaMovement(x, clamp(y, -0.8D, 0.8D), z);
    }

    public void onDisable() {
        enabled = false;
        restorePhysics();
    }

    private void restorePhysics() {
        if (trackedPlayer != null && previousNoPhysics != null) {
            trackedPlayer.noPhysics = previousNoPhysics;
        }
        trackedPlayer = null;
        previousNoPhysics = null;
    }

    private String resolveMode() {
        // Adaptive mode still enforces the integrated-server requirement in onTick.
        return adaptiveMode ? "LocalOnly" : mode;
    }

    public boolean isEnabled() { return enabled; }

    public void setEnabled(boolean value) {
        enabled = value;
        if (!value) restorePhysics();
    }

    public void toggle() { setEnabled(!enabled); }

    public boolean isAutoMode() { return adaptiveMode; }

    public void setAutoMode(boolean value) {
        adaptiveMode = value;
        saveSettings();
    }

    public String getMode() { return mode; }

    public void setMode(String value) {
        mode = "Off".equalsIgnoreCase(value) ? "Off" : "LocalOnly";
        saveSettings();
        if ("Off".equals(mode)) restorePhysics();
    }

    public float getSpeed() { return speed; }

    public void setSpeed(float value) {
        if (Float.isFinite(value)) {
            speed = clamp(value, 0.25F, 3.0F);
            saveSettings();
        }
    }

    public float getVerticalBoost() { return verticalBoost; }

    public void setVerticalBoost(float value) {
        if (Float.isFinite(value)) {
            verticalBoost = clamp(value, -0.5F, 0.5F);
            saveSettings();
        }
    }

    public boolean isResetFall() { return resetFall; }

    public void setResetFall(boolean value) {
        resetFall = value;
        saveSettings();
    }

    // Compatibility overload for earlier NexusClient tick hooks.
    public void onTick(Minecraft mc, float deltaTimeSec, boolean ignored) {
        onTick(mc, deltaTimeSec);
    }

    public void loadSettings() {
        Path path = settingsPath();
        if (!Files.isRegularFile(path)) return;

        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
            adaptiveMode = Boolean.parseBoolean(properties.getProperty("adaptiveMode", "true"));
            mode = "Off".equalsIgnoreCase(properties.getProperty("mode", "LocalOnly"))
                    ? "Off" : "LocalOnly";
            speed = readFloat(properties, "speed", 1.0F, 0.25F, 3.0F);
            verticalBoost = readFloat(properties, "verticalBoost", 0.0F, -0.5F, 0.5F);
            resetFall = Boolean.parseBoolean(properties.getProperty("resetFall", "true"));
        } catch (IOException exception) {
            System.err.println("[NEXUS] Could not load NoClip settings: " + exception.getMessage());
        }
    }

    public void saveSettings() {
        Properties properties = new Properties();
        properties.setProperty("adaptiveMode", Boolean.toString(adaptiveMode));
        properties.setProperty("mode", mode);
        properties.setProperty("speed", Float.toString(speed));
        properties.setProperty("verticalBoost", Float.toString(verticalBoost));
        properties.setProperty("resetFall", Boolean.toString(resetFall));

        Path path = settingsPath();
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream output = Files.newOutputStream(path)) {
                properties.store(output, "NEXUS NoClip settings (integrated worlds only)");
            }
        } catch (IOException exception) {
            System.err.println("[NEXUS] Could not save NoClip settings: " + exception.getMessage());
        }
    }

    public void resetSettings() {
        adaptiveMode = true;
        mode = "LocalOnly";
        speed = 1.0F;
        verticalBoost = 0.0F;
        resetFall = true;
        saveSettings();
    }

    private Path settingsPath() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config").resolve("nexus-noclip.properties");
    }

    private static float readFloat(Properties properties, String key,
                                   float fallback, float min, float max) {
        try {
            float value = Float.parseFloat(properties.getProperty(key));
            return Float.isFinite(value) ? clamp(value, min, max) : fallback;
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
