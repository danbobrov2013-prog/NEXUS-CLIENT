package dev.nexus.client.combat;

/**
 * Pure rules for timing a critical hit during the downward phase of a jump.
 * This class contains no Minecraft or network dependencies.
 */
public final class CriticalHitGate {
    private CriticalHitGate() {}

    public static boolean canCriticalHit(
            double fallDistance,
            double verticalVelocity,
            boolean onGround,
            boolean inWater,
            boolean onClimbable,
            boolean passenger,
            boolean fallFlying,
            boolean sprinting
    ) {
        return Double.isFinite(fallDistance)
                && Double.isFinite(verticalVelocity)
                && fallDistance > 0.0F
                && verticalVelocity < 0.0D
                && !onGround
                && !inWater
                && !onClimbable
                && !passenger
                && !fallFlying
                && !sprinting;
    }

    public static boolean shouldStartJump(
            boolean integratedSingleplayer,
            boolean hasTarget,
            boolean onGround,
            boolean inWater,
            boolean onClimbable,
            boolean passenger,
            boolean fallFlying
    ) {
        return integratedSingleplayer
                && hasTarget
                && onGround
                && !inWater
                && !onClimbable
                && !passenger
                && !fallFlying;
    }
}
