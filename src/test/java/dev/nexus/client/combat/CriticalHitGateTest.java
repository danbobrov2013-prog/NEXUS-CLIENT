package dev.nexus.client.combat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class CriticalHitGateTest {
    @Test
    void acceptsOnlyTheFallingCriticalWindow() {
        assertTrue(CriticalHitGate.canCriticalHit(
                0.25F, -0.18D, false, false, false, false, false, false
        ));
        assertFalse(CriticalHitGate.canCriticalHit(
                0.0F, 0.18D, false, false, false, false, false, false
        ));
        assertFalse(CriticalHitGate.canCriticalHit(
                0.25F, 0.18D, false, false, false, false, false, false
        ));
        assertFalse(CriticalHitGate.canCriticalHit(
                0.25F, -0.18D, true, false, false, false, false, false
        ));
    }

    @Test
    void rejectsWaterClimbingPassengersFlightAndSprinting() {
        assertFalse(CriticalHitGate.canCriticalHit(
                0.25F, -0.18D, false, true, false, false, false, false
        ));
        assertFalse(CriticalHitGate.canCriticalHit(
                0.25F, -0.18D, false, false, true, false, false, false
        ));
        assertFalse(CriticalHitGate.canCriticalHit(
                0.25F, -0.18D, false, false, false, true, false, false
        ));
        assertFalse(CriticalHitGate.canCriticalHit(
                0.25F, -0.18D, false, false, false, false, true, false
        ));
        assertFalse(CriticalHitGate.canCriticalHit(
                0.25F, -0.18D, false, false, false, false, false, true
        ));
    }

    @Test
    void autoJumpRequiresLocalTargetAndValidGroundedPlayerState() {
        assertTrue(CriticalHitGate.shouldStartJump(
                true, true, true, false, false, false, false
        ));
        assertFalse(CriticalHitGate.shouldStartJump(
                false, true, true, false, false, false, false
        ));
        assertFalse(CriticalHitGate.shouldStartJump(
                true, false, true, false, false, false, false
        ));
        assertFalse(CriticalHitGate.shouldStartJump(
                true, true, false, false, false, false, false
        ));
        assertFalse(CriticalHitGate.shouldStartJump(
                true, true, true, true, false, false, false
        ));
        assertFalse(CriticalHitGate.shouldStartJump(
                true, true, true, false, true, false, false
        ));
        assertFalse(CriticalHitGate.shouldStartJump(
                true, true, true, false, false, true, false
        ));
        assertFalse(CriticalHitGate.shouldStartJump(
                true, true, true, false, false, false, true
        ));
    }
}
