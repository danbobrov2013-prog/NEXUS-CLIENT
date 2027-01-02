package dev.nexus.client.visual;

import dev.nexus.client.NexusClient;
import dev.nexus.client.module.Module;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/**
 * Screen-space mob visualizer for local singleplayer test worlds.
 *
 * It only outlines visible non-player entities. It deliberately does not
 * reveal entities through blocks, and it does not render player entities.
 */
public final class MobEspRenderer {
    private static final int[] COLORS = {
            0xFF35E69A,
            0xFF36C8D2,
            0xFF4C9FFF,
            0xFFAA7BFF,
            0xFFFFB84D,
            0xFFFF6E82
    };

    private static final Identifier HUD_ID =
            Identifier.fromNamespaceAndPath(NexusClient.MOD_ID, "mob_esp");

    private static int range = 32;
    private static int colorIndex;
    private static boolean boxes = true;
    private static boolean names = true;
    private static boolean healthBars = true;
    private static boolean tracers;
    private static boolean filledBoxes;

    private MobEspRenderer() {}

    public static void register() {
        HudElementRegistry.addLast(HUD_ID, MobEspRenderer::render);
    }

    public static int getRange() {
        return range;
    }

    public static void setRange(int value) {
        range = Mth.clamp(value, 8, 64);
        saveSettings();
    }

    public static boolean showBoxes() {
        return boxes;
    }

    public static void setShowBoxes(boolean value) {
        boxes = value;
        saveSettings();
    }

    public static boolean showNames() {
        return names;
    }

    public static void setShowNames(boolean value) {
        names = value;
        saveSettings();
    }

    public static boolean showHealthBars() {
        return healthBars;
    }

    public static void setShowHealthBars(boolean value) {
        healthBars = value;
        saveSettings();
    }

    public static boolean showTracers() {
        return tracers;
    }

    public static void setShowTracers(boolean value) {
        tracers = value;
        saveSettings();
    }

    public static boolean showFilledBoxes() {
        return filledBoxes;
    }

    public static void setShowFilledBoxes(boolean value) {
        filledBoxes = value;
        saveSettings();
    }

    public static int getColor() {
        return COLORS[Math.floorMod(colorIndex, COLORS.length)];
    }

    public static void nextColor() {
        colorIndex = (colorIndex + 1) % COLORS.length;
        saveSettings();
    }

    public static void loadSettings() {
        Path path = settingsPath();
        if (!Files.isRegularFile(path)) {
            return;
        }

        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
            range = Mth.clamp(parseInt(properties, "range", 32), 8, 64);
            colorIndex = Math.floorMod(parseInt(properties, "color", 0), COLORS.length);
            boxes = Boolean.parseBoolean(properties.getProperty("boxes", "true"));
            names = Boolean.parseBoolean(properties.getProperty("names", "true"));
            healthBars = Boolean.parseBoolean(properties.getProperty("healthBars", "true"));
            tracers = Boolean.parseBoolean(properties.getProperty("tracers", "false"));
            filledBoxes = Boolean.parseBoolean(properties.getProperty("filledBoxes", "false"));
        } catch (IOException exception) {
            NexusClient.LOGGER.error("Could not load Mob ESP settings", exception);
        }
    }

    public static void saveSettings() {
        Properties properties = new Properties();
        properties.setProperty("range", Integer.toString(range));
        properties.setProperty("color", Integer.toString(colorIndex));
        properties.setProperty("boxes", Boolean.toString(boxes));
        properties.setProperty("names", Boolean.toString(names));
        properties.setProperty("healthBars", Boolean.toString(healthBars));
        properties.setProperty("tracers", Boolean.toString(tracers));
        properties.setProperty("filledBoxes", Boolean.toString(filledBoxes));

        Path path = settingsPath();
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream output = Files.newOutputStream(path)) {
                properties.store(output, "NEXUS Mob ESP settings");
            }
        } catch (IOException exception) {
            NexusClient.LOGGER.error("Could not save Mob ESP settings", exception);
        }
    }

    private static int parseInt(Properties properties, String key, int fallback) {
        try {
            return Integer.parseInt(properties.getProperty(key, Integer.toString(fallback)));
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static Path settingsPath() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config")
                .resolve("nexus-mob-esp.properties");
    }

    private static boolean enabled() {
        return NexusClient.MODULES.find("Mob ESP")
                .map(Module::isEnabled)
                .orElse(false);
    }

    private static boolean hitboxViewerEnabled() {
        return NexusClient.MODULES.find("Hitbox Viewer")
                .map(Module::isEnabled)
                .orElse(false);
    }

    private static void render(
            GuiGraphicsExtractor graphics,
            DeltaTracker deltaTracker
    ) {
        Minecraft mc = Minecraft.getInstance();
        boolean mobEspEnabled = enabled();
        boolean hitboxesEnabled = hitboxViewerEnabled();
        if ((!mobEspEnabled && !hitboxesEnabled) || !mc.hasSingleplayerServer()
                || mc.player == null || mc.level == null
                || mc.options.hideGui) {
            return;
        }

        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int screenHeight = mc.getWindow().getGuiScaledHeight();
        if (screenWidth <= 0 || screenHeight <= 0) {
            return;
        }

        Vec3 camera = mc.player.getEyePosition();
        Vec3 forward = mc.player.getViewVector(1.0F).normalize();
        Vec3 right = forward.cross(new Vec3(0.0, 1.0, 0.0));
        if (right.lengthSqr() < 1.0E-6) {
            right = new Vec3(1.0, 0.0, 0.0);
        } else {
            right = right.normalize();
        }
        Vec3 up = right.cross(forward).normalize();

        double fov = Mth.clamp(mc.options.fov().get(), 30, 110);
        double tanHalfFov = Math.tan(Math.toRadians(fov * 0.5));
        double aspect = screenWidth / (double) screenHeight;

        List<LivingEntity> entities = mc.level.getEntitiesOfClass(
                LivingEntity.class,
                mc.player.getBoundingBox().inflate(range),
                entity -> entity != mc.player
                        && !(entity instanceof Player)
                        && !(entity instanceof ArmorStand)
                        && entity.isAlive()
                        && entity.getHealth() > 0.0F
                        && mc.player.distanceTo(entity) <= range
                        && mc.player.hasLineOfSight(entity)
        );

        int rendered = 0;
        for (LivingEntity entity : entities) {
            if (rendered >= 24) {
                break;
            }

            ScreenBounds bounds = project(
                    entity.getBoundingBox(),
                    camera,
                    forward,
                    right,
                    up,
                    tanHalfFov,
                    aspect,
                    screenWidth,
                    screenHeight
            );
            if (bounds == null) {
                continue;
            }

            int color = getColor();
            int x1 = Mth.clamp((int) Math.floor(bounds.minX()), 0, screenWidth - 1);
            int y1 = Mth.clamp((int) Math.floor(bounds.minY()), 0, screenHeight - 1);
            int x2 = Mth.clamp((int) Math.ceil(bounds.maxX()), 0, screenWidth - 1);
            int y2 = Mth.clamp((int) Math.ceil(bounds.maxY()), 0, screenHeight - 1);

            if (x2 - x1 < 2 || y2 - y1 < 3) {
                continue;
            }

            if (mobEspEnabled && tracers) {
                drawLine(graphics, screenWidth / 2, screenHeight - 8,
                        (x1 + x2) / 2, y2, color);
            }

            if (mobEspEnabled && boxes && filledBoxes) {
                int fillColor = (color & 0x00FFFFFF) | 0x38000000;
                graphics.fill(x1 + 1, y1 + 1, x2 - 1, y2 - 1, fillColor);
            }

            if ((mobEspEnabled && boxes) || hitboxesEnabled) {
                drawOutline(graphics, x1, y1, x2, y2, color);
            }

            if (mobEspEnabled && healthBars) {
                float ratio = Mth.clamp(
                        entity.getHealth() / Math.max(1.0F, entity.getMaxHealth()),
                        0.0F,
                        1.0F
                );
                int barHeight = Math.max(1, y2 - y1);
                int barX = Math.max(0, x1 - 4);
                graphics.fill(barX, y1, barX + 2, y2, 0xAA202020);
                int filled = Math.round(barHeight * ratio);
                if (filled > 0) {
                    graphics.fill(barX, y2 - filled, barX + 2, y2,
                            ratio > 0.5F ? 0xFF35E69A : 0xFFFFB84D);
                }
            }

            if (mobEspEnabled && names) {
                String label = entity.getDisplayName().getString()
                        + "  " + String.format(Locale.ROOT, "%.1fm",
                        mc.player.distanceTo(entity));
                int textWidth = mc.font.width(label);
                int labelX = Mth.clamp((x1 + x2 - textWidth) / 2,
                        2, Math.max(2, screenWidth - textWidth - 2));
                int labelY = Math.max(2, y1 - 12);
                graphics.fill(labelX - 2, labelY - 1,
                        labelX + textWidth + 2, labelY + 10, 0x99080D10);
                graphics.text(mc.font, label, labelX, labelY, 0xFFF1F7F4, true);
            }

            rendered++;
        }
    }

    private static ScreenBounds project(
            AABB box,
            Vec3 camera,
            Vec3 forward,
            Vec3 right,
            Vec3 up,
            double tanHalfFov,
            double aspect,
            int width,
            int height
    ) {
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        int projected = 0;

        for (int corner = 0; corner < 8; corner++) {
            double x = (corner & 1) == 0 ? box.minX : box.maxX;
            double y = (corner & 2) == 0 ? box.minY : box.maxY;
            double z = (corner & 4) == 0 ? box.minZ : box.maxZ;

            Vec3 relative = new Vec3(x, y, z).subtract(camera);
            double depth = relative.dot(forward);
            if (depth <= 0.05) {
                continue;
            }

            double cameraX = relative.dot(right);
            double cameraY = relative.dot(up);
            double normalizedX = cameraX / (depth * tanHalfFov * aspect);
            double normalizedY = cameraY / (depth * tanHalfFov);

            double screenX = (normalizedX * 0.5 + 0.5) * width;
            double screenY = (0.5 - normalizedY * 0.5) * height;

            minX = Math.min(minX, screenX);
            minY = Math.min(minY, screenY);
            maxX = Math.max(maxX, screenX);
            maxY = Math.max(maxY, screenY);
            projected++;
        }

        if (projected < 2 || maxX < 0 || maxY < 0 || minX >= width || minY >= height) {
            return null;
        }

        return new ScreenBounds(minX, minY, maxX, maxY);
    }

    private static void drawOutline(
            GuiGraphicsExtractor graphics,
            int x1,
            int y1,
            int x2,
            int y2,
            int color
    ) {
        graphics.fill(x1, y1, x2, y1 + 1, color);
        graphics.fill(x1, y2 - 1, x2, y2, color);
        graphics.fill(x1, y1, x1 + 1, y2, color);
        graphics.fill(x2 - 1, y1, x2, y2, color);

        graphics.fill(x1 + 1, y1 + 1, x2 - 1, y1 + 2, 0x5535E69A);
        graphics.fill(x1 + 1, y2 - 2, x2 - 1, y2 - 1, 0x5535E69A);
    }

    private static void drawLine(
            GuiGraphicsExtractor graphics,
            int x1,
            int y1,
            int x2,
            int y2,
            int color
    ) {
        int dx = x2 - x1;
        int dy = y2 - y1;
        int steps = Math.min(256, Math.max(Math.abs(dx), Math.abs(dy)));
        if (steps <= 0) {
            graphics.fill(x1, y1, x1 + 2, y1 + 2, color);
            return;
        }

        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps;
            int x = Math.round(x1 + dx * t);
            int y = Math.round(y1 + dy * t);
            graphics.fill(x, y, x + 2, y + 2, color);
        }
    }

    private record ScreenBounds(double minX, double minY, double maxX, double maxY) {}
}
