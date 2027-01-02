package dev.nexus.client.visual;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class EspVisibilityPolicyTest {
    @Test
    void throughWallsIsAllowedOnlyInIntegratedSingleplayer() {
        assertTrue(EspVisibilityPolicy.shouldRenderEntity(true, true, false));
        assertFalse(EspVisibilityPolicy.shouldRenderEntity(true, false, false));
    }

    @Test
    void visibleEntitiesRemainVisibleWhenThroughWallsIsDisabled() {
        assertTrue(EspVisibilityPolicy.shouldRenderEntity(false, true, true));
        assertTrue(EspVisibilityPolicy.shouldRenderEntity(false, false, true));
    }

    @Test
    void hiddenEntitiesRemainHiddenWhenThroughWallsIsDisabled() {
        assertFalse(EspVisibilityPolicy.shouldRenderEntity(false, true, false));
        assertFalse(EspVisibilityPolicy.shouldRenderEntity(false, false, false));
    }
}
