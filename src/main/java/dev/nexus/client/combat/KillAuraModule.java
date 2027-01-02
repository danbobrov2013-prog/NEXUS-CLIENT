package dev.nexus.client.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.function.Predicate;

/**
 * Local combat module for an integrated singleplayer test world.
 * It uses Minecraft's normal entity-interaction range and attack cooldown.
 */
public final class KillAuraModule {
    private static final float DEFAULT_RANGE = 4.0F;
    private static final float DEFAULT_FOV = 120.0F;
    private static final int DEFAULT_CPS = 10;

    private boolean enabled;
    private float range = DEFAULT_RANGE;
    private float fov = DEFAULT_FOV;
    private boolean smoothRotation = true;
    private float rotationSpeed = 360.0F;
    private boolean rotate = true;
    private boolean attack = true;
    private int cps = DEFAULT_CPS;
    private TargetSelector.TargetSort sort = TargetSelector.TargetSort.DISTANCE;

    private boolean multiTarget;
    private int maxTargets = 2;
    private boolean armorOnly;
    private boolean weaponOnly;
    private float hpBelow = 20.0F;
    private boolean targetHud = true;
    private boolean fovCircle;

    private final TargetSelector targetSelector = new TargetSelector();
    private final RotationController rotationController = new RotationController();

    private LivingEntity lastTarget;
    private final List<LivingEntity> lastTargets = new ArrayList<>();
    private long lastAttackNanos;
    private int attackCursor;
    private float requiredYaw;
    private float requiredPitch;
    private float yawDelta;
    private float pitchDelta;
    private float lastTargetDistance;
    private float lastTargetAngle;

    private RotationController.Rotation previewRotation =
            new RotationController.Rotation(0.0F, 0.0F);
    private boolean previewInitialized;
    private boolean smoothPreview = true;
    private float previewSmoothingSpeed = 240.0F;

    public void onTick(Minecraft mc, float deltaTimeSec) {
        if (!enabled
                || mc == null
                || !mc.hasSingleplayerServer()
                || mc.player == null
                || mc.level == null
                || mc.gameMode == null
                || mc.player.isSpectator()
                || mc.screen != null) {
            clearTarget();
            return;
        }

        Predicate<LivingEntity> extra = entity -> {
            if (armorOnly && !hasArmor(entity)) return false;
            if (weaponOnly && !hasWeapon(entity)) return false;
            return hpBelow >= 20.0F || entity.getHealth() <= hpBelow;
        };

        int count = multiTarget ? maxTargets : 1;
        List<LivingEntity> targets = targetSelector.findTargets(
                mc, range, fov, sort, count, extra
        );
        if (targets.isEmpty()) {
            clearTarget();
            return;
        }

        lastTargets.clear();
        lastTargets.addAll(targets);
        lastTarget = targets.get(0);
        lastTargetDistance = mc.player.distanceTo(lastTarget);

        Vec3 toTarget = aimPoint(lastTarget).subtract(mc.player.getEyePosition());
        double length = toTarget.length();
        Vec3 look = mc.player.getViewVector(1.0F).normalize();
        double dot = length < 1.0E-6
                ? 1.0
                : Mth.clamp(look.dot(toTarget.scale(1.0 / length)), -1.0, 1.0);
        lastTargetAngle = (float) Math.toDegrees(Math.acos(dot));

        RotationController.Rotation calculated =
                rotationController.calculate(mc, lastTarget);
        requiredYaw = calculated.yaw();
        requiredPitch = calculated.pitch();
        yawDelta = Mth.wrapDegrees(requiredYaw - mc.player.getYRot());
        pitchDelta = requiredPitch - mc.player.getXRot();

        float dt = Mth.clamp(deltaTimeSec, 0.0F, 0.1F);
        if (!smoothPreview || !previewInitialized) {
            previewRotation = calculated;
            previewInitialized = true;
        } else {
            previewRotation = rotationController.smooth(
                    previewRotation, calculated, previewSmoothingSpeed, dt
            );
        }

        if (rotate) {
            RotationController.Rotation current =
                    new RotationController.Rotation(mc.player.getYRot(), mc.player.getXRot());
            RotationController.Rotation next = smoothRotation
                    ? rotationController.smooth(current, calculated, rotationSpeed, dt)
                    : calculated;
            applyRotation(mc, next.yaw(), next.pitch());
        }

        if (attack) {
            tryAttack(mc, targets);
        }
    }

    private void tryAttack(Minecraft mc, List<LivingEntity> targets) {
        long now = System.nanoTime();
        long delayNanos = 1_000_000_000L / Math.max(1, cps);
        if (lastAttackNanos != 0L && now - lastAttackNanos < delayNanos) return;

        // Keep the vanilla weapon cooldown; CPS does not bypass it.
        if (mc.player.getAttackStrengthScale(0.5F) < 0.95F) return;

        for (int i = 0; i < targets.size(); i++) {
            int index = (attackCursor + i) % targets.size();
            LivingEntity target = targets.get(index);
            if (!isAttackable(mc, target)) continue;

            mc.gameMode.attack(mc.player, target);
            mc.player.swing(InteractionHand.MAIN_HAND);
            lastAttackNanos = now;
            attackCursor = (index + 1) % targets.size();
            return;
        }
    }

    private boolean isAttackable(Minecraft mc, LivingEntity target) {
        if (target == null || !target.isAlive() || target == mc.player) return false;
        if (target instanceof Player player && (player.isSpectator() || player.isCreative())) {
            return false;
        }
        if (targetSelector.isRequireLineOfSight() && !mc.player.hasLineOfSight(target)) {
            return false;
        }

        // Use the player's actual entity interaction attribute/range.
        return mc.player.canInteractWithEntity(target, 0.0D);
    }

    private static Vec3 aimPoint(LivingEntity entity) {
        return entity.getBoundingBox().getCenter();
    }

    private void applyRotation(Minecraft mc, float yaw, float pitch) {
        mc.player.setYRot(yaw);
        mc.player.setXRot(Mth.clamp(pitch, -90.0F, 90.0F));
    }

    private boolean hasArmor(LivingEntity entity) {
        if (!(entity instanceof Player player)) return false;
        return !player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
                || !player.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
                || !player.getItemBySlot(EquipmentSlot.LEGS).isEmpty()
                || !player.getItemBySlot(EquipmentSlot.FEET).isEmpty();
    }

    private boolean hasWeapon(LivingEntity entity) {
        if (!(entity instanceof Player player)) return false;
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty()) return false;
        return stack.is(ItemTags.SWORDS)
                || stack.is(ItemTags.AXES)
                || stack.is(ItemTags.TRIDENT_ENCHANTABLE)
                || stack.is(ItemTags.BOW_ENCHANTABLE)
                || stack.is(ItemTags.CROSSBOW_ENCHANTABLE);
    }

    public void setEnabled(boolean value) {
        enabled = value;
        if (!value) clearTarget();
    }

    public boolean isEnabled() { return enabled; }
    public void toggle() { setEnabled(!enabled); }

    public float getRange() { return range; }
    public void setRange(float value) {
        range = Mth.clamp(value, 1.0F, 16.0F);
        saveSettings();
    }

    public float getFov() { return fov; }
    public void setFov(float value) {
        fov = Mth.clamp(value, 10.0F, 180.0F);
        saveSettings();
    }

    public boolean isSmoothRotation() { return smoothRotation; }
    public void setSmoothRotation(boolean value) {
        smoothRotation = value;
        saveSettings();
    }

    public float getRotationSpeed() { return rotationSpeed; }
    public void setRotationSpeed(float value) {
        rotationSpeed = Mth.clamp(value, 30.0F, 720.0F);
        saveSettings();
    }

    public boolean isRotate() { return rotate; }
    public void setRotate(boolean value) {
        rotate = value;
        saveSettings();
    }

    public boolean isAttack() { return attack; }
    public void setAttack(boolean value) {
        attack = value;
        saveSettings();
    }

    public int getCps() { return cps; }
    public void setCps(int value) {
        cps = Mth.clamp(value, 1, 25);
        saveSettings();
    }

    public TargetSelector.TargetSort getSort() { return sort; }
    public void setSort(TargetSelector.TargetSort value) {
        sort = value == null ? TargetSelector.TargetSort.DISTANCE : value;
        saveSettings();
    }

    public boolean isMultiTarget() { return multiTarget; }
    public void setMultiTarget(boolean value) {
        multiTarget = value;
        saveSettings();
    }

    public int getMaxTargets() { return maxTargets; }
    public void setMaxTargets(int value) {
        maxTargets = Mth.clamp(value, 1, 3);
        saveSettings();
    }

    public boolean isArmorOnly() { return armorOnly; }
    public void setArmorOnly(boolean value) {
        armorOnly = value;
        saveSettings();
    }

    public boolean isWeaponOnly() { return weaponOnly; }
    public void setWeaponOnly(boolean value) {
        weaponOnly = value;
        saveSettings();
    }

    public float getHpBelow() { return hpBelow; }
    public void setHpBelow(float value) {
        hpBelow = Mth.clamp(value, 1.0F, 20.0F);
        saveSettings();
    }

    public boolean isTargetHud() { return targetHud; }
    public void setTargetHud(boolean value) {
        targetHud = value;
        saveSettings();
    }

    public boolean isFovCircle() { return fovCircle; }
    public void setFovCircle(boolean value) {
        fovCircle = value;
        saveSettings();
    }

    public boolean isIncludePlayers() { return targetSelector.isIncludePlayers(); }
    public void setIncludePlayers(boolean value) {
        targetSelector.setIncludePlayers(value);
        saveSettings();
    }

    public boolean isIncludeMobs() { return targetSelector.isIncludeMobs(); }
    public void setIncludeMobs(boolean value) {
        targetSelector.setIncludeMobs(value);
        saveSettings();
    }

    public boolean isRequireLineOfSight() { return targetSelector.isRequireLineOfSight(); }
    public void setRequireLineOfSight(boolean value) {
        targetSelector.setRequireLineOfSight(value);
        saveSettings();
    }

    public LivingEntity getLastTarget() { return lastTarget; }
    public List<LivingEntity> getLastTargets() { return List.copyOf(lastTargets); }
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

    public void setSmoothPreview(boolean value) {
        smoothPreview = value;
        if (!value) previewInitialized = false;
        saveSettings();
    }

    public void setPreviewSmoothingSpeed(float value) {
        previewSmoothingSpeed = Mth.clamp(value, 30.0F, 720.0F);
        saveSettings();
    }

    public void resetSettings() {
        range = DEFAULT_RANGE;
        fov = DEFAULT_FOV;
        smoothRotation = true;
        rotationSpeed = 360.0F;
        rotate = true;
        attack = true;
        cps = DEFAULT_CPS;
        sort = TargetSelector.TargetSort.DISTANCE;
        multiTarget = false;
        maxTargets = 2;
        armorOnly = false;
        weaponOnly = false;
        hpBelow = 20.0F;
        targetHud = true;
        fovCircle = false;
        smoothPreview = true;
        previewSmoothingSpeed = 240.0F;
        targetSelector.resetSettings();
        clearTarget();
        saveSettings();
    }

    public void loadSettings() {
        Path path = settingsPath();
        if (!Files.isRegularFile(path)) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            p.load(in);
            range = readFloat(p, "range", DEFAULT_RANGE, 1.0F, 16.0F);
            fov = readFloat(p, "fov", DEFAULT_FOV, 10.0F, 180.0F);
            rotationSpeed = readFloat(p, "rotationSpeed", 360.0F, 30.0F, 720.0F);
            previewSmoothingSpeed = readFloat(p, "previewSmoothingSpeed", 240.0F, 30.0F, 720.0F);
            cps = readInt(p, "cps", DEFAULT_CPS, 1, 25);
            maxTargets = readInt(p, "maxTargets", 2, 1, 3);
            hpBelow = readFloat(p, "hpBelow", 20.0F, 1.0F, 20.0F);
            smoothRotation = Boolean.parseBoolean(p.getProperty("smoothRotation", "true"));
            rotate = Boolean.parseBoolean(p.getProperty("rotate", "true"));
            attack = Boolean.parseBoolean(p.getProperty("attack", "true"));
            multiTarget = Boolean.parseBoolean(p.getProperty("multiTarget", "false"));
            armorOnly = Boolean.parseBoolean(p.getProperty("armorOnly", "false"));
            weaponOnly = Boolean.parseBoolean(p.getProperty("weaponOnly", "false"));
            targetHud = Boolean.parseBoolean(p.getProperty("targetHud", "true"));
            fovCircle = Boolean.parseBoolean(p.getProperty("fovCircle", "false"));
            smoothPreview = Boolean.parseBoolean(p.getProperty("smoothPreview", "true"));
            targetSelector.setIncludePlayers(Boolean.parseBoolean(p.getProperty("includePlayers", "true")));
            targetSelector.setIncludeMobs(Boolean.parseBoolean(p.getProperty("includeMobs", "true")));
            targetSelector.setRequireLineOfSight(Boolean.parseBoolean(p.getProperty("requireLineOfSight", "true")));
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
        p.setProperty("previewSmoothingSpeed", Float.toString(previewSmoothingSpeed));
        p.setProperty("cps", Integer.toString(cps));
        p.setProperty("maxTargets", Integer.toString(maxTargets));
        p.setProperty("hpBelow", Float.toString(hpBelow));
        p.setProperty("smoothRotation", Boolean.toString(smoothRotation));
        p.setProperty("rotate", Boolean.toString(rotate));
        p.setProperty("attack", Boolean.toString(attack));
        p.setProperty("multiTarget", Boolean.toString(multiTarget));
        p.setProperty("armorOnly", Boolean.toString(armorOnly));
        p.setProperty("weaponOnly", Boolean.toString(weaponOnly));
        p.setProperty("targetHud", Boolean.toString(targetHud));
        p.setProperty("fovCircle", Boolean.toString(fovCircle));
        p.setProperty("smoothPreview", Boolean.toString(smoothPreview));
        p.setProperty("includePlayers", Boolean.toString(targetSelector.isIncludePlayers()));
        p.setProperty("includeMobs", Boolean.toString(targetSelector.isIncludeMobs()));
        p.setProperty("requireLineOfSight", Boolean.toString(targetSelector.isRequireLineOfSight()));
        p.setProperty("sort", sort.name());

        Path path = settingsPath();
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream out = Files.newOutputStream(path)) {
                p.store(out, "NEXUS KillAura local settings");
            }
        } catch (IOException e) {
            System.err.println("[NEXUS] Could not save KillAura settings: " + e.getMessage());
        }
    }

    private static float readFloat(Properties p, String key, float fallback, float min, float max) {
        try { return Mth.clamp(Float.parseFloat(p.getProperty(key)), min, max); }
        catch (RuntimeException ignored) { return fallback; }
    }

    private static int readInt(Properties p, String key, int fallback, int min, int max) {
        try { return Mth.clamp(Integer.parseInt(p.getProperty(key)), min, max); }
        catch (RuntimeException ignored) { return fallback; }
    }

    private Path settingsPath() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config")
                .resolve("nexus-killaura.properties");
    }

    private void clearTarget() {
        lastTarget = null;
        lastTargets.clear();
        requiredYaw = 0.0F;
        requiredPitch = 0.0F;
        yawDelta = 0.0F;
        pitchDelta = 0.0F;
        lastTargetDistance = 0.0F;
        lastTargetAngle = 0.0F;
        previewRotation = new RotationController.Rotation(0.0F, 0.0F);
        previewInitialized = false;
        lastAttackNanos = 0L;
        attackCursor = 0;
    }
}
