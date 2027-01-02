package dev.nexus.client.combat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class CriticalHitGateTest {
    private static boolean fallingWindow(
            boolean onGround, boolean inWater, boolean onClimbable,
            boolean passenger, boolean fallFlying, boolean sprinting,
            boolean slowFalling, boolean blindness, boolean levitation
    ) {
        return CriticalHitGate.canCriticalHit(
                0.25D, -0.18D, onGround, inWater, onClimbable,
                passenger, fallFlying, sprinting, slowFalling, blindness, levitation
        );
    }

    @Test
    void acceptsOnlyTheFallingCriticalWindow() {
        assertTrue(fallingWindow(false, false, false, false, false,
                false, false, false, false));
        assertFalse(CriticalHitGate.canCriticalHit(
                0.0D, 0.18D, false, false, false, false, false,
                false, false, false, false
        ));
        assertFalse(CriticalHitGate.canCriticalHit(
                0.25D, 0.18D, false, false, false, false, false,
                false, false, false, false
        ));
        assertFalse(CriticalHitGate.canCriticalHit(
                0.25D, -0.18D, true, false, false, false, false,
                false, false, false, false
        ));
    }

    @Test
    void rejectsWaterClimbingPassengersFlightAndSprinting() {
        assertFalse(fallingWindow(false, true, false, false, false,
                false, false, false, false));
        assertFalse(fallingWindow(false, false, true, false, false,
                false, false, false, false));
        assertFalse(fallingWindow(false, false, false, true, false,
                false, false, false, false));
        assertFalse(fallingWindow(false, false, false, false, true,
                false, false, false, false));
        assertFalse(fallingWindow(false, false, false, false, false,
                true, false, false, false));
    }

    @Test
    void rejectsEffectsThatDisableCriticalHits() {
        assertFalse(fallingWindow(false, false, false, false, false,
                false, true, false, false));
        assertFalse(fallingWindow(false, false, false, false, false,
                false, false, true, false));
        assertFalse(fallingWindow(false, false, false, false, false,
                false, false, false, true));
    }

    @Test
    void autoJumpRequiresLocalTargetAndValidGroundedPlayerState() {
        assertTrue(CriticalHitGate.shouldStartJump(
                true, true, true, false, false, false, false,
                false, false, false
        ));
        assertFalse(CriticalHitGate.shouldStartJump(
                false, true, true, false, false, false, false,
                false, false, false
        ));
        assertFalse(CriticalHitGate.shouldStartJump(
                true, false, true, false, false, false, false,
                false, false, false
        ));
        assertFalse(CriticalHitGate.shouldStartJump(
                true, true, false, false, false, false, false,
                false, false, false
        ));
        assertFalse(CriticalHitGate.shouldStartJump(
                true, true, true, true, false, false, false,
                false, false, false
        ));
        assertFalse(CriticalHitGate.shouldStartJump(
                true, true, true, false, true, false, false,
                false, false, false
        ));
        assertFalse(CriticalHitGate.shouldStartJump(
                true, true, true, false, false, true, false,
                false, false, false
        ));
        assertFalse(CriticalHitGate.shouldStartJump(
                true, true, true, false, false, false, true,
                false, false, false
        ));
    }

    @Test
    void autoJumpDoesNotStartWhenCriticalEffectsAreActive() {
        assertFalse(CriticalHitGate.shouldStartJump(
                true, true, true, false, false, false, false,
                true, false, false
        ));
        assertFalse(CriticalHitGate.shouldStartJump(
                true, true, true, false, false, false, false,
                false, true, false
        ));
        assertFalse(CriticalHitGate.shouldStartJump(
                true, true, true, false, false, false, false,
                false, false, true
        ));
    }
}
