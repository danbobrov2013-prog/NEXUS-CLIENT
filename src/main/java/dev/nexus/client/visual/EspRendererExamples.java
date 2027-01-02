package dev.nexus.client.visual;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * Minecraft 26.1.2 native HUD examples.
 * Do not register these in addition to the production Mob ESP layer unless
 * you intentionally want a second overlay.
 */
public final class EspRendererExamples {
    private static final EspRenderer MOB = new EspRenderer();
    private static final EspRenderer LIVING = new EspRenderer();

    private EspRendererExamples() {}

    public static void registerMobExample() {
        HudElementRegistry.addLast(
                Identifier.fromNamespaceAndPath("nexus", "esp_example_mob"),
                (graphics, deltaTracker) -> MOB.render(
                        graphics,
                        Minecraft.getInstance(),
                        32.0F,
                        Mob.class::isInstance
                )
        );
    }

    /**
     * Matches LivingEntity subclasses. EspRenderer still excludes Player
     * instances and only draws visible non-player entities in singleplayer.
     */
    public static void registerLivingEntityExample() {
        HudElementRegistry.addLast(
                Identifier.fromNamespaceAndPath("nexus", "esp_example_living"),
                (graphics, deltaTracker) -> LIVING.render(
                        graphics,
                        Minecraft.getInstance(),
                        48.0F,
                        LivingEntity.class::isInstance
                )
        );
    }
}
