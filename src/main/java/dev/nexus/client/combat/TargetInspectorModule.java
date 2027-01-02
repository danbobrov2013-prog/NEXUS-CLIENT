package dev.nexus.client.combat;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Properties;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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
 * Singleplayer-only target information HUD with editable placement.
 * It observes non-player entities only; it never attacks or changes camera rotation.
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

    private static final Logger LOGGER = LoggerFactory.getLogger("nexus");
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
    private static final float DEFAULT_SCALE = 1.0F;
    private static final float MIN_SCALE = 0.75F;
    private static final float MAX_SCALE = 1.50F;

    private float range = DEFAULT_RANGE;
    private float fov = DEFAULT_FOV;
    private TargetSort sort = DEFAULT_SORT;
    private HudAnchor hudAnchor = DEFAULT_ANCHOR;
    private float scale = DEFAULT_SCALE;
    private boolean customPosition;
    private float customX = 8.0F;
    private float customY = 8.0F;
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
        customPosition = false;
    }

    public HudAnchor getHudAnchor() {
        return hudAnchor;
    }

    public void setScale(float scale) {
        this.scale = Mth.clamp(scale, MIN_SCALE, MAX_SCALE);
    }

    public float getScale() {
        return scale;
    }

    public int getHudWidth() {
        return Math.round(190.0F * scale);
    }

    public int getHudHeight() {
        return Math.round(80.0F * scale);
    }

    public int getHudX(int screenWidth) {
        int width = getHudWidth();
        if (customPosition) {
            return Mth.clamp(Math.round(customX), 0, Math.max(0, screenWidth - width));
        }
        return switch (hudAnchor) {
            case TOP_LEFT, BOTTOM_LEFT -> 8;
            case TOP_RIGHT, BOTTOM_RIGHT -> Math.max(8, screenWidth - width - 8);
        };
    }

    public int getHudY(int screenHeight) {
        int height = getHudHeight();
        if (customPosition) {
            return Mth.clamp(Math.round(customY), 0, Math.max(0, screenHeight - height));
        }
        return switch (hudAnchor) {
            case TOP_LEFT, TOP_RIGHT -> 8;
            case BOTTOM_LEFT, BOTTOM_RIGHT -> Math.max(8, screenHeight - height - 8);
        };
    }

    public void setHudPosition(float x, float y, int screenWidth, int screenHeight) {
        customPosition = true;
        customX = Mth.clamp(x, 0.0F, Math.max(0.0F, screenWidth - getHudWidth()));
        customY = Mth.clamp(y, 0.0F, Math.max(0.0F, screenHeight - getHudHeight()));
    }

    public void useAnchorPosition() {
        customPosition = false;
    }

    public void resetSettings() {
        range = DEFAULT_RANGE;
        fov = DEFAULT_FOV;
        sort = DEFAULT_SORT;
        hudAnchor = DEFAULT_ANCHOR;
        scale = DEFAULT_SCALE;
        customPosition = false;
        customX = 8.0F;
        customY = 8.0F;
        snapshot = null;
    }

    public Optional<TargetSnapshot> getSnapshot() {
        return Optional.ofNullable(snapshot);
    }

    public void loadSettings() {
        Path path = getSettingsPath();
        if (!Files.isRegularFile(path)) {
            return;
        }

        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);

            setRange(readFloat(properties, "range", DEFAULT_RANGE, 1.0F, 16.0F));
            setFov(readFloat(properties, "fov", DEFAULT_FOV, 10.0F, 360.0F));
            setScale(readFloat(properties, "scale", DEFAULT_SCALE, MIN_SCALE, MAX_SCALE));

            try {
                setSort(TargetSort.valueOf(properties.getProperty("sort", DEFAULT_SORT.name())));
            } catch (IllegalArgumentException ignored) {
                setSort(DEFAULT_SORT);
            }

            try {
                hudAnchor = HudAnchor.valueOf(
                        properties.getProperty("anchor", DEFAULT_ANCHOR.name())
                );
            } catch (IllegalArgumentException ignored) {
                hudAnchor = DEFAULT_ANCHOR;
            }

            customPosition = Boolean.parseBoolean(
                    properties.getProperty("customPosition", "false")
            );
            customX = readFloat(properties, "x", 8.0F, 0.0F, 8192.0F);
            customY = readFloat(properties, "y", 8.0F, 0.0F, 8192.0F);
        } catch (IOException exception) {
            LOGGER.error("Could not load NEXUS Target HUD settings", exception);
        }
    }

    public void saveSettings() {
        Path path = getSettingsPath();
        Properties properties = new Properties();

        properties.setProperty("range", Float.toString(range));
        properties.setProperty("fov", Float.toString(fov));
        properties.setProperty("sort", sort.name());
        properties.setProperty("anchor", hudAnchor.name());
        properties.setProperty("scale", Float.toString(scale));
        properties.setProperty("customPosition", Boolean.toString(customPosition));
        properties.setProperty("x", Float.toString(customX));
        properties.setProperty("y", Float.toString(customY));

        try {
            Files.createDirectories(path.getParent());
            try (OutputStream output = Files.newOutputStream(path)) {
                properties.store(output, "NEXUS Target HUD settings");
            }
        } catch (IOException exception) {
            LOGGER.error("Could not save NEXUS Target HUD settings", exception);
        }
    }

    private Path getSettingsPath() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config")
                .resolve("nexus-target-hud.properties");
    }

    private float readFloat(
            Properties properties,
            String key,
            float fallback,
            float minimum,
            float maximum
    ) {
        try {
            return Mth.clamp(Float.parseFloat(properties.getProperty(key)), minimum, maximum);
        } catch (RuntimeException ignored) {
            return fallback;
        }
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

    public void renderEditorPreview(
            GuiGraphicsExtractor graphics,
            int x,
            int y
    ) {
        drawPanel(
                graphics,
                x,
                y,
                "NEXUS TARGET",
                "Example Entity",
                "DIST 3.25m   ANGLE 12.0",
                "HP 16.0 / 20.0",
                "YAW +12.0   PITCH -3.0",
                0.80F
        );
    }

    private void renderHud(
            GuiGraphicsExtractor graphics,
            DeltaTracker deltaTracker
    ) {
        if (!enabled || snapshot == null) {
            return;
        }

        Minecraft client = Minecraft.getInstance();
        int x = getHudX(client.getWindow().getGuiScaledWidth());
        int y = getHudY(client.getWindow().getGuiScaledHeight());

        float ratio = snapshot.maxHealth() <= 0.0F
                ? 0.0F
                : Mth.clamp(snapshot.health() / snapshot.maxHealth(), 0.0F, 1.0F);

        drawPanel(
                graphics,
                x,
                y,
                "NEXUS TARGET",
                snapshot.name(),
                String.format(Locale.ROOT, "DIST %.2fm   ANGLE %.1f",
                        snapshot.distance(), snapshot.angle()),
                String.format(Locale.ROOT, "HP %.1f / %.1f",
                        snapshot.health(), snapshot.maxHealth()),
                String.format(Locale.ROOT, "YAW %+.1f   PITCH %+.1f",
                        snapshot.yawDelta(), snapshot.pitchDelta()),
                ratio
        );
    }

    private void drawPanel(
            GuiGraphicsExtractor graphics,
            int x,
            int y,
            String title,
            String name,
            String distanceLine,
            String healthLine,
            String rotationLine,
            float healthRatio
    ) {
        float s = scale;
        int width = getHudWidth();
        int height = getHudHeight();
        int pad = Math.round(8.0F * s);
        int innerWidth = width - pad * 2;

        graphics.fill(x, y, x + width, y + height, PANEL);
        graphics.fill(x, y, x + width, y + Math.max(1, Math.round(2.0F * s)), ACCENT);
        graphics.fill(x, y, x + Math.max(1, Math.round(2.0F * s)), y + height, ACCENT);

        Minecraft client = Minecraft.getInstance();
        graphics.text(client.font, title, x + pad, y + Math.round(6.0F * s), ACCENT, true);
        graphics.text(client.font, name, x + pad, y + Math.round(18.0F * s), TEXT, true);
        graphics.text(client.font, distanceLine, x + pad, y + Math.round(30.0F * s), MUTED, true);
        graphics.text(client.font, healthLine, x + pad, y + Math.round(42.0F * s), TEXT, true);

        int barTop = y + Math.round(54.0F * s);
        int barBottom = barTop + Math.max(3, Math.round(5.0F * s));
        int filledWidth = Math.round(innerWidth * Mth.clamp(healthRatio, 0.0F, 1.0F));
        int healthColor = healthRatio > 0.5F
                ? 0xFF59DDA0
                : healthRatio > 0.25F ? 0xFFFFC45C : 0xFFFF657A;

        graphics.fill(x + pad, barTop, x + pad + innerWidth, barBottom, BAR_BACKGROUND);
        if (filledWidth > 0) {
            graphics.fill(x + pad, barTop, x + pad + filledWidth, barBottom, healthColor);
        }

        graphics.text(
                client.font,
                rotationLine,
                x + pad,
                y + Math.round(65.0F * s),
                MUTED,
                true
        );
    }

    private record Candidate(LivingEntity entity, double distance, double angle) {}
}
