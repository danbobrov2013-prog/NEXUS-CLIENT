package dev.nexus.client.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;

/**
 * Diagnostic-only target and rotation preview.
 * Runs only in a local singleplayer world and never attacks or changes camera rotation.
 */
public final class KillAuraModule {
    public boolean enabled = false;

    public float range = 3.0F;
    public float fov = 90.0F;
    public int cps = 10;

    public boolean rotate = true;
    public boolean smoothRotation = true;
    public float rotationSpeed = 180.0F;

    public TargetSelector.TargetSort sort = TargetSelector.TargetSort.DISTANCE;

    private final TargetSelector targetSelector = new TargetSelector();
    private final RotationController rotationController = new RotationController();

    private LivingEntity lastTarget;
    private float requiredYaw;
    private float requiredPitch;
    private float lastTargetDistance;
    private RotationController.Rotation previewRotation =
            new RotationController.Rotation(0.0F, 0.0F);
    private boolean rotationInitialized;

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

        RotationController.Rotation calculated = rotationController.calculate(mc, target);
        requiredYaw = calculated.yaw();
        requiredPitch = calculated.pitch();

        if (!rotate || !smoothRotation || !rotationInitialized) {
            previewRotation = calculated;
            rotationInitialized = true;
            return;
        }

        previewRotation = rotationController.smooth(
                previewRotation,
                calculated,
                rotationSpeed,
                deltaTimeSec
        );
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) {
            clearTarget();
        }
    }

    public void toggle() {
        setEnabled(!enabled);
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

    public float getLastTargetDistance() {
        return lastTargetDistance;
    }

    public RotationController.Rotation getPreviewRotation() {
        return previewRotation;
    }

    public TargetSelector getTargetSelector() {
        return targetSelector;
    }

    private void clearTarget() {
        lastTarget = null;
        requiredYaw = 0.0F;
        requiredPitch = 0.0F;
        lastTargetDistance = 0.0F;
        previewRotation = new RotationController.Rotation(0.0F, 0.0F);
        rotationInitialized = false;
    }
}
