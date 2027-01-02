package dev.nexus.client.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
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
import java.util.Random;
import java.util.function.Predicate;

public final class KillAuraModule {
    private boolean enabled;

    private float range = 4.0F;
    private float fov = 120.0F;
    private boolean smoothRotation = true;
    private float rotationSpeed = 360.0F;
    private boolean rotate = true;
    private boolean attack = true;

    private int minCps = 8;
    private int maxCps = 12;
    private int cps = 10; // fallback, если minCps==maxCps

    private boolean randomizeCps = true;
    private int hitChance = 100;
    private float reachBonus = 0.0F; // 0.0 .. 0.5
    private int switchDelayMs = 0;

    private TargetSelector.TargetSort sort = TargetSelector.TargetSort.DISTANCE;

    private boolean multiTarget = false;
    private int maxTargets = 2;
    private boolean armorOnly = false;
    private boolean weaponOnly = false;
    private float hpBelow = 20.0F;
    private boolean targetHud = true;
    private boolean fovCircle = false;

    private boolean smartCrits = false;
    private boolean autoJump = false;

    private final TargetSelector targetSelector = new TargetSelector();
    private final RotationController rotationController = new RotationController();
    private final Random rng = new Random();

    private LivingEntity lastTarget;
    private final List<LivingEntity> lastTargets = new ArrayList<>();
    private long lastAttackMs = 0L;
    private long lastSwitchMs = 0L;
    private int attackCursor = 0;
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
            if (hpBelow < 20.0F && entity.getHealth() > hpBelow) return false;
            return true;
        };

        int max = multiTarget ? Math.max(1, Math.min(3, maxTargets)) : 1;
        List<LivingEntity> targets = targetSelector.findTargets(mc, range, fov, sort, max, extra);
        if (targets.isEmpty()) {
            clearTarget();
            return;
        }

        LivingEntity newPrimary = targets.get(0);
        if (lastTarget != newPrimary) {
            lastSwitchMs = System.currentTimeMillis();
        }

        lastTargets.clear();
        lastTargets.addAll(targets);
        lastTarget = newPrimary;
        lastTargetDistance = mc.player.distanceTo(lastTarget);

        Vec3 toTarget = lastTarget.getEyePosition().subtract(mc.player.getEyePosition());
        double length = toTarget.length();
        Vec3 look = mc.player.getViewVector(1.0F).normalize();
        double dot = length < 1.0E-6 ? 1.0 : Mth.clamp(look.dot(toTarget.scale(1.0 / length)), -1.0, 1.0);
        lastTargetAngle = (float) Math.toDegrees(Math.acos(dot));

        RotationController.Rotation calculated = rotationController.calculate(mc, lastTarget);
        requiredYaw = calculated.yaw();
        requiredPitch = calculated.pitch();
        yawDelta = Mth.wrapDegrees(requiredYaw - mc.player.getYRot());
        pitchDelta = requiredPitch - mc.player.getXRot();

        if (!smoothPreview || !previewInitialized) {
            previewRotation = calculated;
            previewInitialized = true;
        } else {
            previewRotation = rotationController.smooth(
                    previewRotation, calculated, previewSmoothingSpeed, deltaTimeSec
            );
        }

        if (autoJump && mc.player.onGround() && !mc.player.isInWater()) {
            mc.player.jumpFromGround();
        }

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

        if (attack) {
            tryAttack(mc, targets);
        }
    }

    private void applyRotation(Minecraft mc, float yaw, float pitch) {
        mc.player.setYRot(yaw);
        mc.player.setXRot(Mth.clamp(pitch, -90.0F, 90.0F));
        syncRotationToServer(mc);
    }

    private void syncRotationToServer(Minecraft mc) {
        if (mc.getConnection() == null || mc.player == null) return;
        try {
            mc.getConnection().send(new ServerboundMovePlayerPacket.Rot(
                    mc.player.getYRot(),
                    mc.player.getXRot(),
                    mc.player.onGround(),
                    mc.player.horizontalCollision
            ));
        } catch (Exception ignored) {}
    }

    private boolean critsReady(Minecraft mc) {
        if (!smartCrits) return true;
        if (mc.player.onGround()) return false;
        if (mc.player.isInWater()) return false;
        if (mc.player.onClimbable()) return false;
        if (mc.player.isInLava()) return false;
        if (mc.player.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)) return false;
        if (mc.player.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING)) return false;
        if (mc.player.getVehicle() != null) return false;
        Vec3 m = mc.player.getDeltaMovement();
        return mc.player.fallDistance > 0.0F || m.y < 0.0;
    }

    private int currentCps() {
        if (!randomizeCps || minCps >= maxCps) return cps;
        return minCps + rng.nextInt(maxCps - minCps + 1);
    }

    private void tryAttack(Minecraft mc, List<LivingEntity> targets) {
        long now = System.currentTimeMillis();

        if (switchDelayMs > 0 && now - lastSwitchMs < switchDelayMs) return;

        long delay = 1000L / Math.max(1, currentCps());
        if (now - lastAttackMs < delay) return;

        if (mc.player.getAttackStrengthScale(0.5F) < 0.95F) return;
        if (!critsReady(mc)) return;

        if (hitChance < 100 && rng.nextInt(100) >= hitChance) return;

        float reach = 0.3F + reachBonus;

        for (int i = 0; i < targets.size(); i++) {
            int idx = (attackCursor + i) % targets.size();
            LivingEntity t = targets.get(idx);
            if (t == null || !t.isAlive()) continue;
            if (!mc.player.getBoundingBox().intersects(t.getBoundingBox().inflate(reach))) continue;

            mc.gameMode.attack(mc.player, t);
            mc.player.swing(InteractionHand.MAIN_HAND);
            lastAttackMs = now;
            attackCursor = (idx + 1) % targets.size();
            return;
        }
    }

    private boolean hasArmor(LivingEntity entity) {
        if (!(entity instanceof Player p)) return false;
        return !p.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
                || !p.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
                || !p.getItemBySlot(EquipmentSlot.LEGS).isEmpty()
                || !p.getItemBySlot(EquipmentSlot.FEET).isEmpty();
    }

    private boolean hasWeapon(LivingEntity entity) {
        if (!(entity instanceof Player p)) return false;
        ItemStack stack = p.getMainHandItem();
        if (stack.isEmpty()) return false;

        if (stack.is(ItemTags.SWORDS)) return true;
        if (stack.is(ItemTags.AXES)) return true;
        if (stack.is(ItemTags.TRIDENT_ENCHANTABLE)) return true;
        if (stack.is(ItemTags.BOW_ENCHANTABLE)) return true;
        if (stack.is(ItemTags.CROSSBOW_ENCHANTABLE)) return true;

        return false;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) clearTarget();
    }
    public boolean isEnabled() { return enabled; }
    public void toggle() { setEnabled(!enabled); }

    public float getRange() { return range; }
    public void setRange(float range) { this.range = Mth.clamp(range, 1.0F, 16.0F); saveSettings(); }

    public float getFov() { return fov; }
    public void setFov(float fov) { this.fov = Mth.clamp(fov, 10.0F, 180.0F); saveSettings(); }

    public boolean isSmoothRotation() { return smoothRotation; }
    public void setSmoothRotation(boolean v) { this.smoothRotation = v; saveSettings(); }

    public float getRotationSpeed() { return rotationSpeed; }
    public void setRotationSpeed(float v) { this.rotationSpeed = Mth.clamp(v, 30.0F, 720.0F); saveSettings(); }

    public boolean isRotate() { return rotate; }
    public void setRotate(boolean v) { this.rotate = v; saveSettings(); }

    public boolean isAttack() { return attack; }
    public void setAttack(boolean v) { this.attack = v; saveSettings(); }

    public int getCps() { return cps; }
    public void setCps(int cps) { this.cps = Mth.clamp(cps, 1, 25); saveSettings(); }

    public int getMinCps() { return minCps; }
    public void setMinCps(int v) { this.minCps = Mth.clamp(v, 1, 25); saveSettings(); }

    public int getMaxCps() { return maxCps; }
    public void setMaxCps(int v) { this.maxCps = Mth.clamp(v, 1, 25); saveSettings(); }

    public boolean isRandomizeCps() { return randomizeCps; }
    public void setRandomizeCps(boolean v) { this.randomizeCps = v; saveSettings(); }

    public int getHitChance() { return hitChance; }
    public void setHitChance(int v) { this.hitChance = Mth.clamp(v, 0, 100); saveSettings(); }

    public float getReachBonus() { return reachBonus; }
    public void setReachBonus(float v) { this.reachBonus = Mth.clamp(v, 0.0F, 0.5F); saveSettings(); }

    public int getSwitchDelayMs() { return switchDelayMs; }
    public void setSwitchDelayMs(int v) { this.switchDelayMs = Mth.clamp(v, 0, 500); saveSettings(); }

    public TargetSelector.TargetSort getSort() { return sort; }
    public void setSort(TargetSelector.TargetSort sort) {
        this.sort = sort == null ? TargetSelector.TargetSort.DISTANCE : sort;
        saveSettings();
    }

    public boolean isMultiTarget() { return multiTarget; }
    public void setMultiTarget(boolean v) { this.multiTarget = v; saveSettings(); }

    public int getMaxTargets() { return maxTargets; }
    public void setMaxTargets(int v) { this.maxTargets = Mth.clamp(v, 1, 3); saveSettings(); }

    public boolean isArmorOnly() { return armorOnly; }
    public void setArmorOnly(boolean v) { this.armorOnly = v; saveSettings(); }

    public boolean isWeaponOnly() { return weaponOnly; }
    public void setWeaponOnly(boolean v) { this.weaponOnly = v; saveSettings(); }

    public float getHpBelow() { return hpBelow; }
    public void setHpBelow(float v) { this.hpBelow = Mth.clamp(v, 1.0F, 20.0F); saveSettings(); }

    public boolean isTargetHud() { return targetHud; }
    public void setTargetHud(boolean v) { this.targetHud = v; saveSettings(); }

    public boolean isFovCircle() { return fovCircle; }
    public void setFovCircle(boolean v) { this.fovCircle = v; saveSettings(); }

    public boolean isSmartCrits() { return smartCrits; }
    public void setSmartCrits(boolean v) { this.smartCrits = v; saveSettings(); }

    public boolean isAutoJump() { return autoJump; }
    public void setAutoJump(boolean v) { this.autoJump = v; saveSettings(); }

    public LivingEntity getLastTarget() { return lastTarget; }
    public List<LivingEntity> getLastTargets() { return lastTargets; }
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

    public void setSmoothPreview(boolean v) { this.smoothPreview = v; if (!v) previewInitialized = false; }
    public void setPreviewSmoothingSpeed(float speed) { this.previewSmoothingSpeed = Mth.clamp(speed, 30.0F, 720.0F); }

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
            multiTarget = Boolean.parseBoolean(p.getProperty("multiTarget", "false"));
            maxTargets = readInt(p, "maxTargets", 2, 1, 3);
            armorOnly = Boolean.parseBoolean(p.getProperty("armorOnly", "false"));
            weaponOnly = Boolean.parseBoolean(p.getProperty("weaponOnly", "false"));
            hpBelow = readFloat(p, "hpBelow", 20.0F, 1.0F, 20.0F);
            targetHud = Boolean.parseBoolean(p.getProperty("targetHud", "true"));
            fovCircle = Boolean.parseBoolean(p.getProperty("fovCircle", "false"));
            smartCrits = Boolean.parseBoolean(p.getProperty("smartCrits", "false"));
            autoJump = Boolean.parseBoolean(p.getProperty("autoJump", "false"));
            randomizeCps = Boolean.parseBoolean(p.getProperty("randomizeCps", "true"));
            minCps = readInt(p, "minCps", 8, 1, 25);
            maxCps = readInt(p, "maxCps", 12, 1, 25);
            hitChance = readInt(p, "hitChance", 100, 0, 100);
            reachBonus = readFloat(p, "reachBonus", 0.0F, 0.0F, 0.5F);
            switchDelayMs = readInt(p, "switchDelayMs", 0, 0, 500);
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
        p.setProperty("multiTarget", Boolean.toString(multiTarget));
        p.setProperty("maxTargets", Integer.toString(maxTargets));
        p.setProperty("armorOnly", Boolean.toString(armorOnly));
        p.setProperty("weaponOnly", Boolean.toString(weaponOnly));
        p.setProperty("hpBelow", Float.toString(hpBelow));
        p.setProperty("targetHud", Boolean.toString(targetHud));
        p.setProperty("fovCircle", Boolean.toString(fovCircle));
        p.setProperty("smartCrits", Boolean.toString(smartCrits));
        p.setProperty("autoJump", Boolean.toString(autoJump));
        p.setProperty("randomizeCps", Boolean.toString(randomizeCps));
        p.setProperty("minCps", Integer.toString(minCps));
        p.setProperty("maxCps", Integer.toString(maxCps));
        p.setProperty("hitChance", Integer.toString(hitChance));
        p.setProperty("reachBonus", Float.toString(reachBonus));
        p.setProperty("switchDelayMs", Integer.toString(switchDelayMs));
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

    public void resetSettings() {
        range = 4.0F;
        fov = 120.0F;
        rotationSpeed = 360.0F;
        cps = 10;
        smoothRotation = true;
        rotate = true;
        attack = true;
        multiTarget = false;
        maxTargets = 2;
        armorOnly = false;
        weaponOnly = false;
        hpBelow = 20.0F;
        targetHud = true;
        fovCircle = false;
        smartCrits = false;
        autoJump = false;
        randomizeCps = true;
        minCps = 8;
        maxCps = 12;
        hitChance = 100;
        reachBonus = 0.0F;
        switchDelayMs = 0;
        sort = TargetSelector.TargetSort.DISTANCE;
        saveSettings();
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
    }
}
