package dev.nexus.client.combat;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;

/**
 * Singleplayer-only target diagnostics inspired by common client HUD patterns.
 *
 * This class only observes entities and displays diagnostic information.
 * It does not attack, change player rotation, or send interaction packets.
 */
public final class TargetInspectorModule {
    public enum TargetSort {
        DISTANCE, HEALTH, ANGLE
    }

    public record TargetSnapshot(
            String name,
            float health,
            float maxHealth,
            double distance,
            float yawDelta,
            float pitchDelta,
            double angle
    ) {}

    private static final Identifier HUD_ID =
            Identifier.fromNamespaceAndPath("nexus", "target_inspector");

    private float range = 6.0F;
    private float fov = 180.0F;
    private TargetSort sort = TargetSort.DISTANCE;
    private boolean enabled;
    private TargetSnapshot snapshot;

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) snapshot = null;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setRange(float range) {
        this.range = Mth.clamp(range, 1.0F, 16.0F);
    }

    public void setFov(float fov) {
        this.fov = Mth.clamp(fov, 10.0F, 360.0F);
    }

    public void setSort(TargetSort sort) {
        this.sort = sort == null ? TargetSort.DISTANCE : sort;
    }

    public Optional<TargetSnapshot> getSnapshot() {
        return Optional.ofNullable(snapshot);
    }

    public void registerHud() {
        HudElementRegistry.addLast(HUD_ID, this::renderHud);
    }

    public void tick(Minecraft client) {
        if (!enabled || client == null || !client.hasSingleplayerServer()
                || client.player == null || client.level == null) {
            snapshot = null;
            return;
        }

        var player = client.player;
        var bounds = player.getBoundingBox().inflate(range);

        List<LivingEntity> candidates = client.level.getEntitiesOfClass(
                LivingEntity.class,
                bounds,
                entity -> entity != player
                        && !(entity instanceof Player)
                        && !(entity instanceof ArmorStand)
                        && entity.isAlive()
                        && entity.getHealth() > 0.0F
                        && player.distanceTo(entity) <= range
        );

        Vec3 look = player.getViewVector(1.0F).normalize();

        List<Candidate> filtered = candidates.stream()
                .map(entity -> {
                    Vec3 toEntity = entity.getEyePosition().subtract(player.getEyePosition());
                    double distance = toEntity.length();
                    double dot = distance < 1.0E-6 ? 1.0 : look.dot(toEntity.scale(1.0 / distance));
                    double angle = Math.toDegrees(Math.acos(Mth.clamp(dot, -1.0, 1.0)));
                    return new Candidate(entity, distance, angle);
                })
                .filter(candidate -> candidate.angle() <= fov * 0.5)
                .toList();

        Comparator<Candidate> comparator = switch (sort) {
            case HEALTH -> Comparator.comparingDouble(c -> c.entity().getHealth());
            case ANGLE -> Comparator.comparingDouble(Candidate::angle);
            case DISTANCE -> Comparator.comparingDouble(Candidate::distance);
        };

        filtered.stream().min(comparator).ifPresentOrElse(candidate -> {
            LivingEntity target = candidate.entity();
            double dx = target.getX() - player.getX();
            double dy = target.getEyeY() - player.getEyeY();
            double dz = target.getZ() - player.getZ();
            double horizontal = Math.sqrt(dx * dx + dz * dz);

            float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
            float targetPitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));

            snapshot = new TargetSnapshot(
                    target.getDisplayName().getString(),
                    target.getHealth(),
                    target.getMaxHealth(),
                    candidate.distance(),
                    Mth.wrapDegrees(targetYaw - player.getYRot()),
                    targetPitch - player.getXRot(),
                    candidate.angle()
            );
        }, () -> snapshot = null);
    }

    private void renderHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        if (!enabled || snapshot == null) return;

        int x = 8;
        int y = 8;
        int width = 164;
        int height = 54;

        graphics.fill(x, y, x + width, y + height, 0xB810121A);
        graphics.fill(x, y, x + width, y + 2, 0xFF7C5CFF);
        graphics.text(Minecraft.getInstance().font,
                "NEXUS TARGET", x + 7, y + 6, 0xFFFFFFFF, true);
        graphics.text(Minecraft.getInstance().font,
                snapshot.name(), x + 7, y + 18, 0xFFE8E8F0, true);
        graphics.text(Minecraft.getInstance().font,
                String.format(java.util.Locale.ROOT, "HP %.1f / %.1f  DIST %.2f",
                        snapshot.health(), snapshot.maxHealth(), snapshot.distance()),
                x + 7, y + 30, 0xFFBFC4D8, true);
        graphics.text(Minecraft.getInstance().font,
                String.format(java.util.Locale.ROOT, "YAW %+.1f  PITCH %+.1f",
                        snapshot.yawDelta(), snapshot.pitchDelta()),
                x + 7, y + 42, 0xFFBFC4D8, true);
    }

    private record Candidate(LivingEntity entity, double distance, double angle) {}
}
