package dev.nexus.client.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Calculates a stable camera angle toward the center of a living entity.
 */
public final class RotationController {
    public record Rotation(float yaw, float pitch) {}

    public Rotation calculate(Minecraft mc, LivingEntity target) {
        if (mc == null || mc.player == null || target == null) {
            return new Rotation(0.0F, 0.0F);
        }

        Vec3 delta = target.getBoundingBox().getCenter()
                .subtract(mc.player.getEyePosition());
        double horizontalDistance = Math.sqrt(delta.x * delta.x + delta.z * delta.z);

        float targetYaw = (float) (Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0);
        float targetPitch = (float) -Math.toDegrees(
                Math.atan2(delta.y, horizontalDistance)
        );
        float yaw = mc.player.getYRot()
                + Mth.wrapDegrees(targetYaw - mc.player.getYRot());

        return new Rotation(yaw, Mth.clamp(targetPitch, -90.0F, 90.0F));
    }

    public Rotation smooth(
            Rotation current,
            Rotation target,
            float rotationSpeedDegPerSec,
            float deltaTimeSec
    ) {
        if (current == null || target == null) return current;

        float maxStep = Math.max(0.0F, rotationSpeedDegPerSec)
                * Math.max(0.0F, deltaTimeSec);
        float yawDifference = Mth.wrapDegrees(target.yaw() - current.yaw());
        float pitchDifference = target.pitch() - current.pitch();

        return new Rotation(
                current.yaw() + Mth.clamp(yawDifference, -maxStep, maxStep),
                Mth.clamp(
                        current.pitch() + Mth.clamp(pitchDifference, -maxStep, maxStep),
                        -90.0F,
                        90.0F
                )
        );
    }
}
