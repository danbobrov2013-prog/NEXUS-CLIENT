package dev.nexus.client.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Mob focus preview for local testing.
 *
 * Calculates target and rotation diagnostics for visible non-player entities.
 * It never attacks, sends interaction packets, or modifies the player's camera.
 */
public final class KillAuraModule {
    private boolean enabled;

    private float range = 4.0F;
    private float fov = 120.0F;
    private boolean smoothPreview = true;
    private float previewSmoothingSpeed = 240.0F;
    private TargetSelector.TargetSort sort = TargetSelector.TargetSort.ANGLE;

    private final TargetSelector targetSelector = new TargetSelector();
    private final RotationController rotationController = new RotationController();

    private LivingEntity lastTarget;
    private float requiredYaw;
    private float requiredPitch;
    private float yawDelta;
    private float pitchDelta;
    private float lastTargetDistance;
    private float lastTargetAngle;
    private RotationController.Rotation previewRotation =
            new RotationController.Rotation(0.0F, 0.0F);
    private boolean previewInitialized;

    public void onTick(Minecraft mc, float deltaTimeSec) {
        if (!enabled
                || mc == null
                || !mc.hasSingleplayerServer()
                || mc.player == null
                || mc.level == null
                || mc.player.isSpectator()
                || mc.screen != null) {
            clearTarget();
            return;
        }

        LivingEntity target = targetSelector.findTarget(mc, range, fov, sort);
        if (target == null) {
            clearTarget();
            return;
        }

        lastTarget = target;
        lastTargetDistance = mc.player.distanceTo(target);

        Vec3 toTarget = target.getEyePosition().subtract(mc.player.getEyePosition());
        double length = toTarget.length();
        Vec3 look = mc.player.getViewVector(1.0F).normalize();
        double dot = length < 1.0E-6
                ? 1.0
                : Mth.clamp(look.dot(toTarget.scale(1.0 / length)), -1.0, 1.0);
        lastTargetAngle = (float) Math.toDegrees(Math.acos(dot));

        RotationController.Rotation calculated = rotationController.calculate(mc, target);
        requiredYaw = calculated.yaw();
        requiredPitch = calculated.pitch();
        yawDelta = Mth.wrapDegrees(requiredYaw - mc.player.getYRot());
        pitchDelta = requiredPitch - mc.player.getXRot();

        // This is a simulated/display-only easing value. It is never assigned to player rotation.
        if (!smoothPreview || !previewInitialized) {
            previewRotation = calculated;
            previewInitialized = true;
        } else {
            previewRotation = rotationController.smooth(
                    previewRotation,
                    calculated,
                    previewSmoothingSpeed,
                    deltaTimeSec
            );
        }
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) {
            clearTarget();
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void toggle() {
        setEnabled(!enabled);
    }

    public float getRange() {
        return range;
    }

    public void setRange(float range) {
        this.range = Mth.clamp(range, 1.0F, 16.0F);
        saveSettings();
    }

    public float getFov() {
        return fov;
    }

    public void setFov(float fov) {
        this.fov = Mth.clamp(fov, 10.0F, 180.0F);
        saveSettings();
    }

    public TargetSelector.TargetSort getSort() {
        return sort;
    }

    public void setSort(TargetSelector.TargetSort sort) {
        this.sort = sort == null ? TargetSelector.TargetSort.ANGLE : sort;
        saveSettings();
    }

    public boolean isSmoothPreview() {
        return smoothPreview;
    }

    public void setSmoothPreview(boolean smoothPreview) {
        this.smoothPreview = smoothPreview;
        if (!smoothPreview) {
            previewInitialized = false;
        }
        saveSettings();
    }

    public float getPreviewSmoothingSpeed() {
        return previewSmoothingSpeed;
    }

    public void setPreviewSmoothingSpeed(float speed) {
        previewSmoothingSpeed = Mth.clamp(speed, 30.0F, 720.0F);
        saveSettings();
    }

    public LivingEntity getLastTarget() {
        return lastTarget;
    }

    public float getRequiredYaw() {
        return requiredYaw;
    }

    public float getRequiredPitch() {
        return requiredPitch;
    }

    public float getYawDelta() {
        return yawDelta;
    }

    public float getPitchDelta() {
        return pitchDelta;
    }

    public float getLastTargetDistance() {
        return lastTargetDistance;
    }

    public float getLastTargetAngle() {
        return lastTargetAngle;
    }

    public RotationController.Rotation getPreviewRotation() {
        return previewRotation;
    }

    public TargetSelector getTargetSelector() {
        return targetSelector;
    }

    public void loadSettings() {
        Path path = settingsPath();
        if (!Files.isRegularFile(path)) {
            return;
        }

        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
            range = readFloat(properties, "range", 4.0F, 1.0F, 16.0F);
            fov = readFloat(properties, "fov", 120.0F, 10.0F, 180.0F);
            previewSmoothingSpeed = readFloat(
                    properties, "previewSpeed", 240.0F, 30.0F, 720.0F
            );
            smoothPreview = Boolean.parseBoolean(
                    properties.getProperty("smoothPreview", "true")
            );

            try {
                sort = TargetSelector.TargetSort.valueOf(
                        properties.getProperty("sort", "ANGLE")
                );
            } catch (IllegalArgumentException ignored) {
                sort = TargetSelector.TargetSort.ANGLE;
            }
        } catch (IOException exception) {
            System.err.println("[NEXUS] Could not load Mob Focus Preview settings: "
                    + exception.getMessage());
        }
    }

    public void saveSettings() {
        Properties properties = new Properties();
        properties.setProperty("range", Float.toString(range));
        properties.setProperty("fov", Float.toString(fov));
        properties.setProperty("sort", sort.name());
        properties.setProperty("smoothPreview", Boolean.toString(smoothPreview));
        properties.setProperty("previewSpeed", Float.toString(previewSmoothingSpeed));

        Path path = settingsPath();
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream output = Files.newOutputStream(path)) {
                properties.store(output, "NEXUS Mob Focus Preview settings");
            }
        } catch (IOException exception) {
            System.err.println("[NEXUS] Could not save Mob Focus Preview settings: "
                    + exception.getMessage());
        }
    }

    private float readFloat(
            Properties properties,
            String key,
            float fallback,
            float minimum,
            float maximum
    ) {
        try {
            return Mth.clamp(Float.parseFloat(properties.getProperty(key)), minimum, maximum);
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private Path settingsPath() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config")
                .resolve("nexus-mob-focus.properties");
    }

    private void clearTarget() {
        lastTarget = null;
        requiredYaw = 0.0F;
        requiredPitch = 0.0F;
        yawDelta = 0.0F;
        pitchDelta = 0.0F;
        lastTargetDistance = 0.0F;
        lastTargetAngle = 0.0F;
        previewRotation = new RotationController.Rotation(0.0F, 0.0F);
        previewInitialized = false;
    }
}
