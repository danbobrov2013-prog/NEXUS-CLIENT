package dev.nexus.client.visual;

/**
 * Keeps through-wall entity rendering local to an integrated singleplayer world.
 */
public final class EspVisibilityPolicy {
    private EspVisibilityPolicy() {}

    public static boolean shouldRenderEntity(
            boolean throughWalls,
            boolean integratedSingleplayer,
            boolean hasLineOfSight
    ) {
        return hasLineOfSight || (throughWalls && integratedSingleplayer);
    }
}
