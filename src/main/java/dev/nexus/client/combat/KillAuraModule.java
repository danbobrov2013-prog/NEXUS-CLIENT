package dev.nexus.client.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * KillAura + диагностика для HUD.
 *
 * Выбирает цель, вращает камеру, атакует по CPS.
 * Дополнительно хранит lastTarget/requiredYaw/yawDelta/pitchDelta и т.п.
 * для совместимости с NexusHudFeatures.
 */
public final class KillAuraModule {
    private boolean enabled;

    private float range = 4.0F;
    private float fov = 120.0F;
    private boolean smoothRotation = true;
    private float rotationSpeed = 360.0F;
    private boolean rotate = true;
    private boolean attack = true;
    private int cps = 10;
    private TargetSelector.TargetSort sort = TargetSelector.TargetSort.DISTANCE;

    private final TargetSelector targetSelector = new TargetSelector();
    private final RotationController rotationController = new RotationController();

    private LivingEntity lastTarget;
    private long lastAttackMs = 0L;

    private float requiredYaw;
    private float requiredPitch;
    private float yawDelta;
    private float pitchDelta;
    private float lastTargetDistance;
    private float lastTargetAngle;

    private RotationController.Rotation previewRotation =
            new RotationController.Rotation(0.0F, 0.0F);
    private boolean previewInitialized;

    // для совместимости со старым HUD-кодом
    private boolean smoothPreview = true;
    private float previewSmoothingSpeed = 240.0F;

    public void onTick(Minecraft mc, float deltaTimeSec) {
        if (!enabled
                || mc == null
                || mc.player == null
                || mc.level == null
                || mc.gameMode == null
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

        // угол между взглядом и целью (для HUD)
        Vec3 toTarget = target.getEyePosition().subtract(mc.player.getEyePosition());
        double length = toTarget.length();
        Vec3 look = mc.player.getViewVector(1.0F).normalize();
        double dot = length < 1.0E-6
                ? 1.0
                : Mth.clamp(look.dot(toTarget.scale(1.0 / length)), -1.0, 1.0);
        lastTargetAngle = (float) Math.toDegrees(Math.acos(dot));

        // расчёт углов
        RotationController.Rotation calculated = rotationController.calculate(mc, target);
        requiredYaw = calculated.yaw();
        requiredPitch = calculated.pitch();
        yawDelta = Mth.wrapDegrees(requiredYaw - mc.player.getYRot());
        pitchDelta = requiredPitch - mc.player.getXRot();

        // диагностическое сглаживание для HUD (не применяется к камере)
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

        // --- боевая ротация ---
        if (rotate) {
            if (smoothRotation) {
                RotationController.Rotation current =
                        new RotationController.Rotation(mc.player.getYRot(), mc.player.getXRot());
                RotationController.Rotation smoothed = rotationController.smooth(
                        current, calculated, rotationSpeed, deltaTimeSec
                );
                applyRotation(mc, smoothed.yaw(), smoothed.pitch());
            } else {
                applyRotation(mc, requiredYaw, requiredPitch);
            }
        }

        // --- атака по CPS ---
        if (attack) {
            tryAttack(mc, target);
        }
    }

    private void applyRotation(Minecraft mc, float yaw, float pitch) {
        mc.player.setYRot(yaw);
        mc.player.setXRot(Mth.clamp(pitch, -90.0F, 90.0F));
    }

    private void tryAttack(Minecraft mc, LivingEntity target) {
        long now = System.currentTimeMillis();
        long delay = 1000L / Math.max(cps, 1);
        if (now - lastAttackMs < delay) return;

        if (mc.player.getAttackStrengthScale(0.5F) < 0.95F) return;
        if (!mc.player.getBoundingBox().intersects(target.getBoundingBox().inflate(0.3))) return;

        mc.gameMode.attack(mc.player, target);
        mc.player.swing(InteractionHand.MAIN_HAND);
        lastAttackMs = now;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) clearTarget();
    }

    public boolean isEnabled() { return enabled; }
    public void toggle() { setEnabled(!enabled); }

    public float getRange() { return range; }
    public void setRange(float range) {
        this.range = Mth.clamp(range, 1.0F, 16.0F);
        saveSettings();
    }

    public float getFov() { return fov; }
    public void setFov(float fov) {
        this.fov = Mth.clamp(fov, 10.0F, 180.0F);
        saveSettings();
    }

    public boolean isSmoothRotation() { return smoothRotation; }
    public void setSmoothRotation(boolean v) {
        this.smoothRotation = v;
        saveSettings();
    }

    public float getRotationSpeed() { return rotationSpeed; }
    public void setRotationSpeed(float v) {
        this.rotationSpeed = Mth.clamp(v, 30.0F, 720.0F);
        saveSettings();
    }

    public boolean isRotate() { return rotate; }
    public void setRotate(boolean v) {
        this.rotate = v;
        saveSettings();
    }

    public boolean isAttack() { return attack; }
    public void setAttack(boolean v) {
        this.attack = v;
        saveSettings();
    }

    public int getCps() { return cps; }
    public void setCps(int cps) {
        this.cps = Mth.clamp(cps, 1, 25);
        saveSettings();
    }

    public TargetSelector.TargetSort getSort() { return sort; }
    public void setSort(TargetSelector.TargetSort sort) {
        this.sort = sort == null ? TargetSelector.TargetSort.DISTANCE : sort;
        saveSettings();
    }

    // --- геттеры для NexusHudFeatures ---

    public LivingEntity getLastTarget() { return lastTarget; }
    public float getRequiredYaw() { return requiredYaw; }
    public float getRequiredPitch() { return requiredPitch; }
    public float getYawDelta() { return yawDelta; }
    public float getPitchDelta() { return pitchDelta; }
    public float getLastTargetDistance() { return lastTargetDistance; }
    public float getLastTargetAngle() { return lastTargetAngle; }
    public RotationController.Rotation getPreviewRotation() { return previewRotation; }
    public boolean isSmoothPreview() { return smoothPreview; }
    public float getPreviewSmoothingSpeed() { return previewSmoothingSpeed; }
    public TargetSelector getTargetSelector() { return targetSelector; }

    public void setSmoothPreview(boolean v) {
        this.smoothPreview = v;
        if (!v) previewInitialized = false;
    }

    public void setPreviewSmoothingSpeed(float speed) {
        this.previewSmoothingSpeed = Mth.clamp(speed, 30.0F, 720.0F);
    }

    public void loadSettings() {
        Path path = settingsPath();
        if (!Files.isRegularFile(path)) return;

        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            p.load(in);
            range = readFloat(p, "range", 4.0F, 1.0F, 16.0F);
            fov = readFloat(p, "fov", 120.0F, 10.0F, 180.0F);
            rotationSpeed = readFloat(p, "rotationSpeed", 360.0F, 30.0F, 720.0F);
            cps = readInt(p, "cps", 10, 1, 25);
            smoothRotation = Boolean.parseBoolean(p.getProperty("smoothRotation", "true"));
            rotate = Boolean.parseBoolean(p.getProperty("rotate", "true"));
            attack = Boolean.parseBoolean(p.getProperty("attack", "true"));
            try {
                sort = TargetSelector.TargetSort.valueOf(p.getProperty("sort", "DISTANCE"));
            } catch (IllegalArgumentException ignored) {
                sort = TargetSelector.TargetSort.DISTANCE;
            }
        } catch (IOException e) {
            System.err.println("[NEXUS] Could not load KillAura settings: " + e.getMessage());
        }
    }

    public void saveSettings() {
        Properties p = new Properties();
        p.setProperty("range", Float.toString(range));
        p.setProperty("fov", Float.toString(fov));
        p.setProperty("rotationSpeed", Float.toString(rotationSpeed));
        p.setProperty("cps", Integer.toString(cps));
        p.setProperty("smoothRotation", Boolean.toString(smoothRotation));
        p.setProperty("rotate", Boolean.toString(rotate));
        p.setProperty("attack", Boolean.toString(attack));
        p.setProperty("sort", sort.name());

        Path path = settingsPath();
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream out = Files.newOutputStream(path)) {
                p.store(out, "NEXUS KillAura settings");
            }
        } catch (IOException e) {
            System.err.println("[NEXUS] Could not save KillAura settings: " + e.getMessage());
        }
    }

    private static float readFloat(Properties p, String key, float fallback, float min, float max) {
        try {
            return Mth.clamp(Float.parseFloat(p.getProperty(key)), min, max);
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static int readInt(Properties p, String key, int fallback, int min, int max) {
        try {
            return Mth.clamp(Integer.parseInt(p.getProperty(key)), min, max);
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private Path settingsPath() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config")
                .resolve("nexus-killaura.properties");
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
