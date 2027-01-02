package dev.nexus.client.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

/**
 * Integrated-world wall-climb helper.
 *
 * This module deliberately does not inspect multiplayer server names or
 * anti-cheat families. It is active only while an integrated singleplayer
 * server is running.
 */
public final class SpiderModule {
    private static final float DEFAULT_CLIMB_SPEED = 0.34F;
    private static final int DEFAULT_PULSE_INTERVAL = 3;

    private boolean enabled;
    private boolean adaptiveMode = true;
    private String mode = "Smooth";
    private float climbSpeed = DEFAULT_CLIMB_SPEED;
    private int pulseInterval = DEFAULT_PULSE_INTERVAL;
    private boolean resetFallDistance = true;
    private int tickCounter;

    public void onTick(Minecraft mc, float deltaTimeSec) {
        if (!enabled || mc == null || mc.player == null) {
            resetRuntime();
            return;
        }

        // No movement modifications are applied in multiplayer.
        if (!mc.hasSingleplayerServer() || mc.screen != null) {
            resetRuntime();
            return;
        }

        Player player = mc.player;
        if (player.isSpectator() || player.isInWater() || player.isFallFlying()
                || player.isPassenger() || !player.horizontalCollision
                || !hasMovementInput(mc)) {
            tickCounter = 0;
            return;
        }

        Vec3 velocity = player.getDeltaMovement();
        String activeMode = resolveMode(mc);
        double nextY;

        switch (activeMode) {
            case "Pulse" -> {
                tickCounter = (tickCounter + 1) % pulseInterval;
                nextY = tickCounter == 0 ? climbSpeed : 0.0D;
            }
            case "Step" -> {
                tickCounter++;
                nextY = tickCounter % 3 == 0
                        ? Math.min(0.58D, climbSpeed * 1.15D)
                        : Math.max(0.0D, velocity.y);
            }
            default -> {
                tickCounter = 0;
                nextY = Math.max(velocity.y, climbSpeed);
                nextY = Math.min(nextY, 0.58D);
            }
        }

        player.setDeltaMovement(velocity.x, nextY, velocity.z);
        if (resetFallDistance) {
            player.fallDistance = 0.0F;
        }
    }

    private boolean hasMovementInput(Minecraft mc) {
        return mc.options.keyUp.isDown()
                || mc.options.keyDown.isDown()
                || mc.options.keyLeft.isDown()
                || mc.options.keyRight.isDown();
    }

    private String resolveMode(Minecraft mc) {
        if (adaptiveMode) {
            return mc.options.keyJump.isDown() ? "Step" : "Smooth";
        }
        return mode;
    }

    private void resetRuntime() {
        tickCounter = 0;
    }

    public boolean isEnabled() { return enabled; }

    public void setEnabled(boolean value) {
        enabled = value;
        if (!value) resetRuntime();
    }

    public void toggle() { setEnabled(!enabled); }

    public boolean isAutoMode() { return adaptiveMode; }

    public void setAutoMode(boolean value) {
        adaptiveMode = value;
        saveSettings();
    }

    public String getMode() { return mode; }

    public void setMode(String value) {
        mode = normalizeMode(value);
        tickCounter = 0;
        saveSettings();
    }

    public float getClimbSpeed() { return climbSpeed; }

    public void setClimbSpeed(float value) {
        if (Float.isFinite(value)) {
            climbSpeed = clamp(value, 0.10F, 0.58F);
            saveSettings();
        }
    }

    public float getVanillaSpeed() { return getClimbSpeed(); }
    public void setVanillaSpeed(float value) { setClimbSpeed(value); }

    public int getPulseInterval() { return pulseInterval; }

    public void setPulseInterval(int value) {
        pulseInterval = clampInt(value, 1, 8);
        tickCounter = 0;
        saveSettings();
    }

    public boolean isResetFallDistance() { return resetFallDistance; }

    public void setResetFallDistance(boolean value) {
        resetFallDistance = value;
        saveSettings();
    }

    // Compatibility accessors retained for older ClickGUI builds.
    public float getPolarJump() { return climbSpeed; }
    public void setPolarJump(float value) { setClimbSpeed(value); }
    public float getVulcanBoost() { return climbSpeed; }
    public void setVulcanBoost(float value) { setClimbSpeed(value); }
    public float getMatrixSpeed() { return climbSpeed; }
    public void setMatrixSpeed(float value) { setClimbSpeed(value); }
    public int getMatrixEveryNTicks() { return pulseInterval; }
    public void setMatrixEveryNTicks(int value) { setPulseInterval(value); }
    public int getVulcanWait() { return pulseInterval; }
    public void setVulcanWait(int value) { setPulseInterval(value); }

    public void loadSettings() {
        Path path = settingsPath();
        if (!Files.isRegularFile(path)) return;

        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
            adaptiveMode = Boolean.parseBoolean(properties.getProperty("adaptiveMode", "true"));
            // Old server-specific modes are intentionally mapped to a generic local mode.
            mode = normalizeMode(properties.getProperty("mode", "Smooth"));
            climbSpeed = readFloat(properties, "climbSpeed",
                    readFloat(properties, "vanillaSpeed", DEFAULT_CLIMB_SPEED, 0.10F, 0.58F),
                    0.10F, 0.58F);
            pulseInterval = readInt(properties, "pulseInterval",
                    DEFAULT_PULSE_INTERVAL, 1, 8);
            resetFallDistance = Boolean.parseBoolean(
                    properties.getProperty("resetFallDistance", "true"));
        } catch (IOException exception) {
            System.err.println("[NEXUS] Could not load Spider settings: " + exception.getMessage());
        }
    }

    public void saveSettings() {
        Properties properties = new Properties();
        properties.setProperty("adaptiveMode", Boolean.toString(adaptiveMode));
        properties.setProperty("mode", mode);
        properties.setProperty("climbSpeed", Float.toString(climbSpeed));
        properties.setProperty("pulseInterval", Integer.toString(pulseInterval));
        properties.setProperty("resetFallDistance", Boolean.toString(resetFallDistance));

        Path path = settingsPath();
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream output = Files.newOutputStream(path)) {
                properties.store(output, "NEXUS Spider settings (integrated worlds only)");
            }
        } catch (IOException exception) {
            System.err.println("[NEXUS] Could not save Spider settings: " + exception.getMessage());
        }
    }

    public void resetSettings() {
        adaptiveMode = true;
        mode = "Smooth";
        climbSpeed = DEFAULT_CLIMB_SPEED;
        pulseInterval = DEFAULT_PULSE_INTERVAL;
        resetFallDistance = true;
        resetRuntime();
        saveSettings();
    }

    private static String normalizeMode(String value) {
        if (value == null) return "Smooth";
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "pulse", "matrix", "vulcan" -> "Pulse";
            case "step", "polar" -> "Step";
            default -> "Smooth";
        };
    }

    private Path settingsPath() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config").resolve("nexus-spider.properties");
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

    private static int readInt(Properties properties, String key,
                               int fallback, int min, int max) {
        try {
            return clampInt(Integer.parseInt(properties.getProperty(key)), min, max);
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
