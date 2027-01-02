package dev.nexus.client.combat;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Singleplayer-only target information HUD.
 *
 * This class observes non-player living entities and displays local diagnostics.
 * It never attacks, changes player rotation, or sends interaction packets.
 */
public final class TargetInspectorModule {
    public enum TargetSort {
        DISTANCE, HEALTH, ANGLE
    }

    public enum HudAnchor {
        TOP_LEFT("TOP LEFT"),
        TOP_RIGHT("TOP RIGHT"),
        BOTTOM_LEFT("BOTTOM LEFT"),
        BOTTOM_RIGHT("BOTTOM RIGHT");

        private final String label;

        HudAnchor(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        public HudAnchor next() {
            HudAnchor[] values = values();
            return values[(ordinal() + 1) % values.length];
        }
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
            Identifier.fromNamespaceAndPath("nexus", "target_hud");

    private static final int PANEL = 0xD9101420;
    private static final int ACCENT = 0xFF8B6CFF;
    private static final int TEXT = 0xFFF2F3FA;
    private static final int MUTED = 0xFFADB5C8;
    private static final int BAR_BACKGROUND = 0xFF30384A;

    private static final float DEFAULT_RANGE = 6.0F;
    private static final float DEFAULT_FOV = 180.0F;
    private static final TargetSort DEFAULT_SORT = TargetSort.DISTANCE;
    private static final HudAnchor DEFAULT_ANCHOR = HudAnchor.TOP_LEFT;

    private float range = DEFAULT_RANGE;
    private float fov = DEFAULT_FOV;
    private TargetSort sort = DEFAULT_SORT;
    private HudAnchor hudAnchor = DEFAULT_ANCHOR;
    private boolean enabled;
    private TargetSnapshot snapshot;

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) {
            snapshot = null;
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setRange(float range) {
        this.range = Mth.clamp(range, 1.0F, 16.0F);
    }

    public float getRange() {
        return range;
    }

    public void setFov(float fov) {
        this.fov = Mth.clamp(fov, 10.0F, 360.0F);
    }

    public float getFov() {
        return fov;
    }

    public void setSort(TargetSort sort) {
        this.sort = sort == null ? DEFAULT_SORT : sort;
    }

    public TargetSort getSort() {
        return sort;
    }

    public void setHudAnchor(HudAnchor hudAnchor) {
        this.hudAnchor = hudAnchor == null ? DEFAULT_ANCHOR : hudAnchor;
    }

    public HudAnchor getHudAnchor() {
        return hudAnchor;
    }

    public void resetSettings() {
        range = DEFAULT_RANGE;
        fov = DEFAULT_FOV;
        sort = DEFAULT_SORT;
        hudAnchor = DEFAULT_ANCHOR;
        snapshot = null;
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
                    double dot = distance < 1.0E-6
                            ? 1.0
                            : look.dot(toEntity.scale(1.0 / distance));
                    double angle = Math.toDegrees(
                            Math.acos(Mth.clamp(dot, -1.0, 1.0))
                    );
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
            float targetPitch = (float) -Math.toDegrees(
                    Math.atan2(dy, horizontal)
            );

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

    private void renderHud(
            GuiGraphicsExtractor graphics,
            DeltaTracker deltaTracker
    ) {
        if (!enabled || snapshot == null) {
            return;
        }

        Minecraft client = Minecraft.getInstance();
        int width = 190;
        int height = 80;
        int margin = 8;
        int screenWidth = client.getWindow().getGuiScaledWidth();
        int screenHeight = client.getWindow().getGuiScaledHeight();

        int x = switch (hudAnchor) {
            case TOP_LEFT, BOTTOM_LEFT -> margin;
            case TOP_RIGHT, BOTTOM_RIGHT -> Math.max(margin, screenWidth - width - margin);
        };
        int y = switch (hudAnchor) {
            case TOP_LEFT, TOP_RIGHT -> margin;
            case BOTTOM_LEFT, BOTTOM_RIGHT -> Math.max(margin, screenHeight - height - margin);
        };

        int innerWidth = width - 16;

        graphics.fill(x, y, x + width, y + height, PANEL);
        graphics.fill(x, y, x + width, y + 2, ACCENT);
        graphics.fill(x, y + 2, x + 2, y + height, ACCENT);

        graphics.text(client.font, "NEXUS TARGET", x + 8, y + 6, ACCENT, true);
        graphics.text(client.font, snapshot.name(), x + 8, y + 18, TEXT, true);

        String rangeLine = String.format(
                Locale.ROOT,
                "DIST %.2fm   ANGLE %.1f",
                snapshot.distance(),
                snapshot.angle()
        );
        graphics.text(client.font, rangeLine, x + 8, y + 30, MUTED, true);

        String healthLine = String.format(
                Locale.ROOT,
                "HP %.1f / %.1f",
                snapshot.health(),
                snapshot.maxHealth()
        );
        graphics.text(client.font, healthLine, x + 8, y + 42, TEXT, true);

        float healthRatio = snapshot.maxHealth() <= 0.0F
                ? 0.0F
                : Mth.clamp(snapshot.health() / snapshot.maxHealth(), 0.0F, 1.0F);
        int healthColor = healthRatio > 0.5F
                ? 0xFF59DDA0
                : healthRatio > 0.25F ? 0xFFFFC45C : 0xFFFF657A;
        int barTop = y + 54;
        int barBottom = barTop + 5;
        int filledWidth = Math.round(innerWidth * healthRatio);

        graphics.fill(x + 8, barTop, x + 8 + innerWidth, barBottom, BAR_BACKGROUND);
        if (filledWidth > 0) {
            graphics.fill(
                    x + 8,
                    barTop,
                    x + 8 + filledWidth,
                    barBottom,
                    healthColor
            );
        }

        String rotationLine = String.format(
                Locale.ROOT,
                "YAW %+.1f   PITCH %+.1f",
                snapshot.yawDelta(),
                snapshot.pitchDelta()
        );
        graphics.text(client.font, rotationLine, x + 8, y + 65, MUTED, true);
    }

    private record Candidate(LivingEntity entity, double distance, double angle) {}
}
