package dev.nexus.client.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * Calculates target rotation values and smooth interpolation. The caller decides whether to apply them.
 */
public final class RotationController {
    public record Rotation(float yaw, float pitch) {}

    public Rotation calculate(Minecraft mc, LivingEntity target) {
        if (mc == null || mc.player == null || target == null) {
            return new Rotation(0.0F, 0.0F);
        }

        double dx = target.getX() - mc.player.getX();
        double dy = target.getEyeY() - mc.player.getEyeY();
        double dz = target.getZ() - mc.player.getZ();
        double horizontalDistance = Math.sqrt(dx * dx + dz * dz);

        float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float targetPitch = (float) -Math.toDegrees(
                Math.atan2(dy, horizontalDistance)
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
        if (current == null || target == null) {
            return current;
        }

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
