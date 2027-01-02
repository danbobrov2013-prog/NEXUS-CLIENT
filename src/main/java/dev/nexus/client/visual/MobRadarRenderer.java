package dev.nexus.client.visual;

import dev.nexus.client.NexusClient;
import dev.nexus.client.gui.NexusUi;
import dev.nexus.client.module.Module;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;

/**
 * Top-right local mob radar. It intentionally ignores player entities and
 * filters entities through line of sight in local singleplayer worlds.
 */
public final class MobRadarRenderer {
    private static final Identifier HUD_ID =
            Identifier.fromNamespaceAndPath(NexusClient.MOD_ID, "mob_radar");

    private static int range = 32;
    private static int size = 48;
    private static boolean showDistance = true;

    private MobRadarRenderer() {}

    public static void register() {
        HudElementRegistry.addLast(HUD_ID, MobRadarRenderer::render);
    }

    public static int getRange() {
        return range;
    }

    public static void setRange(int value) {
        range = Mth.clamp(value, 8, 64);
        saveSettings();
    }

    public static int getSize() {
        return size;
    }

    public static void setSize(int value) {
        size = Mth.clamp(value, 32, 68);
        saveSettings();
    }

    public static boolean showDistance() {
        return showDistance;
    }

    public static void setShowDistance(boolean value) {
        showDistance = value;
        saveSettings();
    }

    private static boolean enabled() {
        return NexusClient.MODULES.find("Mob Radar")
                .map(Module::isEnabled)
                .orElse(false);
    }

    public static void loadSettings() {
        Path path = settingsPath();
        if (!Files.isRegularFile(path)) {
            return;
        }

        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
            range = Mth.clamp(parse(properties, "range", 32), 8, 64);
            size = Mth.clamp(parse(properties, "size", 48), 32, 68);
            showDistance = Boolean.parseBoolean(
                    properties.getProperty("showDistance", "true")
            );
        } catch (IOException exception) {
            NexusClient.LOGGER.error("Could not load Mob Radar settings", exception);
        }
    }

    public static void saveSettings() {
        Properties properties = new Properties();
        properties.setProperty("range", Integer.toString(range));
        properties.setProperty("size", Integer.toString(size));
        properties.setProperty("showDistance", Boolean.toString(showDistance));

        Path path = settingsPath();
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream output = Files.newOutputStream(path)) {
                properties.store(output, "NEXUS Mob Radar settings");
            }
        } catch (IOException exception) {
            NexusClient.LOGGER.error("Could not save Mob Radar settings", exception);
        }
    }

    private static int parse(Properties properties, String key, int fallback) {
        try {
            return Integer.parseInt(properties.getProperty(key, Integer.toString(fallback)));
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static Path settingsPath() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config")
                .resolve("nexus-mob-radar.properties");
    }

    private static void render(
            GuiGraphicsExtractor graphics,
            DeltaTracker deltaTracker
    ) {
        Minecraft mc = Minecraft.getInstance();
        if (!enabled()
                || !mc.hasSingleplayerServer()
                || mc.player == null
                || mc.level == null
                || mc.options.hideGui) {
            return;
        }

        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int centerX = screenWidth - size - 15;
        int centerY = size + 18;
        int r = size;

        drawCircle(graphics, centerX, centerY, r, 0xB80A1216);
        drawCircleRing(graphics, centerX, centerY, r, 0xFF315346);
        drawCircleRing(graphics, centerX, centerY, r * 2 / 3, 0x5535E69A);
        drawCircleRing(graphics, centerX, centerY, r / 3, 0x5535E69A);

        graphics.fill(centerX - r, centerY, centerX + r + 1, centerY + 1, 0x5535E69A);
        graphics.fill(centerX, centerY - r, centerX + 1, centerY + r + 1, 0x5535E69A);

        Vec3 view = mc.player.getViewVector(1.0F);
        Vec3 forward = new Vec3(view.x, 0.0, view.z);
        if (forward.lengthSqr() < 1.0E-6) {
            forward = new Vec3(0.0, 0.0, 1.0);
        } else {
            forward = forward.normalize();
        }
        Vec3 right = forward.cross(new Vec3(0.0, 1.0, 0.0)).normalize();

        List<LivingEntity> entities = mc.level.getEntitiesOfClass(
                LivingEntity.class,
                mc.player.getBoundingBox().inflate(range),
                entity -> entity != mc.player
                        && !(entity instanceof Player)
                        && !(entity instanceof ArmorStand)
                        && entity.isAlive()
                        && mc.player.distanceTo(entity) <= range
                        && mc.player.hasLineOfSight(entity)
        ).stream()
                .sorted(Comparator.comparingDouble(mc.player::distanceTo))
                .limit(24)
                .toList();

        int rendered = 0;
        for (LivingEntity entity : entities) {
            Vec3 relative = entity.position().subtract(mc.player.position());
            double forwardDistance = relative.dot(forward);
            double rightDistance = relative.dot(right);
            double scale = (r - 6.0) / range;

            int dotX = centerX + (int) Math.round(rightDistance * scale);
            int dotY = centerY - (int) Math.round(forwardDistance * scale);

            int dx = dotX - centerX;
            int dy = dotY - centerY;
            if (dx * dx + dy * dy > (r - 4) * (r - 4)) {
                continue;
            }

            int dotColor = entity instanceof Monster ? 0xFFFF826D : 0xFF35E69A;
            NexusUi.roundedFill(graphics, dotX - 2, dotY - 2, 5, 5, 2, dotColor);

            if (showDistance && rendered < 4) {
                String distance = String.format(java.util.Locale.ROOT, "%.0fm",
                        mc.player.distanceTo(entity));
                graphics.text(mc.font, distance, dotX + 4, dotY - 4, 0xFFE8F4EF, true);
            }
            rendered++;
        }

        NexusUi.roundedFill(graphics, centerX - 3, centerY - 3, 7, 7, 3, 0xFFF4FBF7);
        NexusUi.roundedFill(graphics, centerX - 2, centerY - 2, 5, 5, 2, 0xFF35E69A);

        String count = "MOBS " + entities.size();
        int width = mc.font.width(count);
        NexusUi.roundedFill(graphics, centerX - width / 2 - 5,
                centerY + r + 5, width + 10, 15, 5, 0xCC101A1D);
        graphics.text(mc.font, count, centerX - width / 2, centerY + r + 8,
                0xFFF1F7F4, true);

        graphics.text(mc.font, "NEXUS RADAR", centerX - r + 2,
                centerY - r - 13, 0xFF35E69A, true);
    }

    private static void drawCircle(
            GuiGraphicsExtractor graphics, int cx, int cy, int radius, int color
    ) {
        int radiusSquared = radius * radius;
        for (int y = -radius; y <= radius; y++) {
            int halfWidth = (int) Math.floor(Math.sqrt(
                    Math.max(0, radiusSquared - y * y)
            ));
            graphics.fill(cx - halfWidth, cy + y,
                    cx + halfWidth + 1, cy + y + 1, color);
        }
    }

    private static void drawCircleRing(
            GuiGraphicsExtractor graphics, int cx, int cy, int radius, int color
    ) {
        for (int angle = 0; angle < 360; angle += 4) {
            double radians = Math.toRadians(angle);
            int x = cx + (int) Math.round(Math.cos(radians) * radius);
            int y = cy + (int) Math.round(Math.sin(radians) * radius);
            graphics.fill(x - 1, y - 1, x + 2, y + 2, color);
        }
    }
}
