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
 * KillAura — target selection, camera rotation, and CPS-based attack.
 *
 * Works in local singleplayer worlds and on local servers.
 * Toggle: click GUI "KillAura" module or keybind.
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

        // --- rotation ---
        if (rotate) {
            RotationController.Rotation calculated = rotationController.calculate(mc, target);
            requiredYaw = calculated.yaw();
            requiredPitch = calculated.pitch();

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

        // --- attack ---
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

        // attack cooldown (1.9+)
        if (mc.player.getAttackStrengthScale(0.5F) < 0.95F) return;

        // hitbox intersection check (with 0.3 buffer)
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

    public LivingEntity getLastTarget() { return lastTarget; }
    public float getRequiredYaw() { return requiredYaw; }
    public float getRequiredPitch() { return requiredPitch; }
    public TargetSelector getTargetSelector() { return targetSelector; }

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
    }
}
