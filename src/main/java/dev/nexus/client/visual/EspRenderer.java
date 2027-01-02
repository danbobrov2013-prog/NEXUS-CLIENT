package dev.nexus.client.visual;

import dev.nexus.client.NexusClient;
import dev.nexus.client.module.Module;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Camera;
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
import java.util.function.Predicate;

/**
 * Native Minecraft 26.1.2 HUD ESP renderer.
 * Uses real render camera + partial tick + options FOV for projection.
 */
public final class EspRenderer {
    private static final int[] COLORS = {
            0xFF35E69A, 0xFF36C8D2, 0xFF4C9FFF,
            0xFFAA7BFF, 0xFFFFB84D, 0xFFFF6E82
    };
    private static final Identifier HUD_ID =
            Identifier.fromNamespaceAndPath(NexusClient.MOD_ID, "native_esp");
    private static final EspRenderer HUD_RENDERER = new EspRenderer();

    private static int range = 64;
    private static int colorIndex;
    private static int color = COLORS[0];
    private static boolean boxes = true;
    private static boolean filledBoxes;
    private static boolean names = true;
    private static boolean healthBars = true;
    private static boolean tracers;
    private static boolean distance = true;

    private float maxDistance = 128.0F;

    public EspRenderer() {}

    public static void register() {
        HudElementRegistry.addLast(HUD_ID, EspRenderer::renderHud);
    }

    private static void renderHud(
            GuiGraphicsExtractor graphics,
            DeltaTracker deltaTracker
    ) {
        Minecraft mc = Minecraft.getInstance();
        boolean mobEsp = moduleEnabled("Mob ESP");
        boolean hitboxViewer = moduleEnabled("Hitbox Viewer");
        boolean playerEsp = moduleEnabled("Player ESP");

        if ((!mobEsp && !hitboxViewer && !playerEsp)
                || mc.player == null
                || mc.level == null
                || mc.options.hideGui) {
            return;
        }

        Predicate<LivingEntity> filter;
        if (playerEsp && mobEsp) {
            filter = entity -> true;
        } else if (playerEsp) {
            filter = entity -> entity instanceof Player;
        } else if (mobEsp) {
            filter = entity -> !(entity instanceof Player);
        } else {
            filter = entity -> true;
        }

        float partialTick = deltaTracker != null
                ? deltaTracker.getGameTimeDeltaPartialTick(false)
                : 1.0F;

        HUD_RENDERER.renderInternal(
                graphics, mc, range, filter,
                mobEsp || playerEsp, hitboxViewer, partialTick
        );
    }

    private static boolean moduleEnabled(String name) {
        return NexusClient.MODULES.find(name)
                .map(Module::isEnabled)
                .orElse(false);
    }

    public void render(
            GuiGraphicsExtractor gfx,
            Minecraft mc,
            float range,
            Predicate<LivingEntity> filter
    ) {
        renderInternal(gfx, mc, range, filter, true, false, 1.0F);
    }

    private void renderInternal(
            GuiGraphicsExtractor gfx,
            Minecraft mc,
            float requestedRange,
            Predicate<LivingEntity> filter,
            boolean drawMobEsp,
            boolean drawHitboxes,
            float partialTick
    ) {
        if (gfx == null || mc == null
                || mc.player == null || mc.level == null
                || mc.options.hideGui
                || !Float.isFinite(requestedRange)
                || requestedRange <= 0.0F) {
            return;
        }

        float effectiveRange = Math.min(
                Mth.clamp(requestedRange, 1.0F, 128.0F),
                maxDistance
        );
        if (effectiveRange < 1.0F) return;

        Predicate<LivingEntity> activeFilter =
                filter != null ? filter : entity -> true;

        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        if (width <= 0 || height <= 0) return;

        Projection projection = createProjection(mc, width, height, partialTick);
        if (projection == null) return;

        AABB searchBox = mc.player.getBoundingBox().inflate(effectiveRange);
        List<LivingEntity> entities = mc.level.getEntitiesOfClass(
                LivingEntity.class,
                searchBox,
                entity -> entity != null
                        && entity != mc.player
                        && !(entity instanceof ArmorStand)
                        && entity.isAlive()
                        && entity.getHealth() > 0.0F
                        && mc.player.distanceTo(entity) <= effectiveRange
                        && activeFilter.test(entity)
        );

        int rendered = 0;
        for (LivingEntity entity : entities) {
            if (rendered >= 64) break;

            ScreenBounds bounds = project(entity.getBoundingBox(), projection);
            if (bounds == null) continue;

            int x1 = Mth.clamp((int) Math.floor(bounds.minX), 0, width - 1);
            int y1 = Mth.clamp((int) Math.floor(bounds.minY), 0, height - 1);
            int x2 = Mth.clamp((int) Math.ceil(bounds.maxX), 0, width - 1);
            int y2 = Mth.clamp((int) Math.ceil(bounds.maxY), 0, height - 1);
            if (x2 - x1 < 2 || y2 - y1 < 3) continue;

            if (drawMobEsp && tracers) {
                drawLine(gfx, width / 2, height - 4, (x1 + x2) / 2, y2, color);
            }
            if (drawMobEsp && boxes && filledBoxes) {
                gfx.fill(x1 + 1, y1 + 1, x2 - 1, y2 - 1, withAlpha(color, 42));
            }
            if ((drawMobEsp && boxes) || drawHitboxes) {
                drawOutline(gfx, x1, y1, x2, y2, color);
            }
            if (drawMobEsp && healthBars) {
                drawHealthBar(gfx, entity, x1, y1, y2);
            }
            if (drawMobEsp && names) {
                drawName(gfx, mc, entity, x1, y1, x2, width);
            }
            if (drawMobEsp && distance) {
                drawDistance(gfx, mc, entity, x1, x2, y2, height);
            }

            rendered++;
        }
    }

    private static Projection createProjection(
            Minecraft mc,
            int width,
            int height,
            float partialTick
    ) {
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 camPos = camera.getPosition();

        // getLookVector() возвращает org.joml.Vector3f
        org.joml.Vector3f look = camera.getLookVector();
        Vec3 forward = new Vec3(look.x, look.y, look.z).normalize();

        Vec3 right = forward.cross(new Vec3(0.0, 1.0, 0.0));
        if (right.lengthSqr() < 1.0E-6) {
            right = new Vec3(1.0, 0.0, 0.0);
        } else {
            right = right.normalize();
        }
        Vec3 up = right.cross(forward).normalize();

        // getFov() приватный, берём FOV из настроек
        float fov = mc.options.fov().get();
        double tanHalfFov = Math.tan(Math.toRadians(fov * 0.5));

        // aspect по GUI-размеру, т.к. width/height — это GUI-координаты
        double aspect = width / (double) Math.max(1, height);

        return new Projection(
                camPos, forward, right, up,
                tanHalfFov, aspect, width, height
        );
    }

    private static ScreenBounds project(AABB box, Projection p) {
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        int projected = 0;

        for (int corner = 0; corner < 8; corner++) {
            double x = (corner & 1) == 0 ? box.minX : box.maxX;
            double y = (corner & 2) == 0 ? box.minY : box.maxY;
            double z = (corner & 4) == 0 ? box.minZ : box.maxZ;

            Vec3 relative = new Vec3(x, y, z).subtract(p.camera);
            double depth = relative.dot(p.forward);
            if (depth <= 0.05) continue;

            double cameraX = relative.dot(p.right);
            double cameraY = relative.dot(p.up);
            double normalizedX = cameraX / (depth * p.tanHalfFov * p.aspect);
            double normalizedY = cameraY / (depth * p.tanHalfFov);

            double sx = (normalizedX * 0.5 + 0.5) * p.width;
            double sy = (0.5 - normalizedY * 0.5) * p.height;

            minX = Math.min(minX, sx);
            minY = Math.min(minY, sy);
            maxX = Math.max(maxX, sx);
            maxY = Math.max(maxY, sy);
            projected++;
        }

        if (projected < 8) return null;
        if (maxX < 0 || maxY < 0 || minX >= p.width || minY >= p.height) {
            return null;
        }

        return new ScreenBounds(
                Mth.clamp((float) minX, 0.0F, p.width),
                Mth.clamp((float) minY, 0.0F, p.height),
                Mth.clamp((float) maxX, 0.0F, p.width),
                Mth.clamp((float) maxY, 0.0F, p.height)
        );
    }

    private static void drawOutline(
            GuiGraphicsExtractor gfx, int x1, int y1, int x2, int y2, int argb
    ) {
        gfx.fill(x1, y1, x2, y1 + 1, argb);
        gfx.fill(x1, y2 - 1, x2, y2, argb);
        gfx.fill(x1, y1, x1 + 1, y2, argb);
        gfx.fill(x2 - 1, y1, x2, y2, argb);
    }

    private static void drawHealthBar(
            GuiGraphicsExtractor gfx, LivingEntity entity,
            int x1, int y1, int y2
    ) {
        float ratio = Mth.clamp(
                entity.getHealth() / Math.max(1.0F, entity.getMaxHealth()),
                0.0F, 1.0F
        );
        int barX = Math.max(1, x1 - 4);
        int total = Math.max(1, y2 - y1);
        int fill = Math.round(total * ratio);

        gfx.fill(barX, y1, barX + 2, y2, 0xB8202528);
        if (fill > 0) {
            gfx.fill(barX, y2 - fill, barX + 2, y2,
                    ratio > 0.5F ? 0xFF35E69A : 0xFFFFB84D);
        }
    }

    private static void drawName(
            GuiGraphicsExtractor gfx, Minecraft mc, LivingEntity entity,
            int x1, int y1, int x2, int screenWidth
    ) {
        String label = entity.getDisplayName().getString();
        int textWidth = mc.font.width(label);
        int tx = Mth.clamp(
                (x1 + x2 - textWidth) / 2,
                2,
                Math.max(2, screenWidth - textWidth - 2)
        );
        int ty = Math.max(2, y1 - 12);
        gfx.fill(tx - 2, ty - 1, tx + textWidth + 2, ty + 10, 0x99080D10);
        gfx.text(mc.font, label, tx, ty, 0xFFF1F7F4, true);
    }

    private static void drawDistance(
            GuiGraphicsExtractor gfx, Minecraft mc, LivingEntity entity,
            int x1, int x2, int y2, int screenHeight
    ) {
        String label = String.format(Locale.ROOT, "%.1fm",
                mc.player.distanceTo(entity));
        int textWidth = mc.font.width(label);
        int tx = (x1 + x2 - textWidth) / 2;
        int ty = Math.min(screenHeight - 10, y2 + 3);
        gfx.text(mc.font, label, tx, ty, withAlpha(color, 235), true);
    }

    private static void drawLine(
            GuiGraphicsExtractor gfx, int x1, int y1, int x2, int y2, int argb
    ) {
        int dx = x2 - x1;
        int dy = y2 - y1;
        int steps = Math.min(256, Math.max(Math.abs(dx), Math.abs(dy)));
        if (steps <= 0) {
            gfx.fill(x1, y1, x1 + 2, y1 + 2, argb);
            return;
        }
        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps;
            int x = Math.round(x1 + dx * t);
            int y = Math.round(y1 + dy * t);
            gfx.fill(x, y, x + 2, y + 2, argb);
        }
    }

    private static int withAlpha(int argb, int alpha) {
        return (argb & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    private static Path settingsPath() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config")
                .resolve("nexus-esp.properties");
    }

    private static int parseInt(Properties p, String key, int fallback) {
        try {
            return Integer.parseInt(p.getProperty(key, Integer.toString(fallback)));
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    public static void loadSettings() {
        Path path = settingsPath();
        if (!Files.isRegularFile(path)) return;

        Properties p = new Properties();
        try (InputStream input = Files.newInputStream(path)) {
            p.load(input);
            range = Mth.clamp(parseInt(p, "range", 64), 8, 128);
            colorIndex = Math.floorMod(parseInt(p, "colorIndex", 0), COLORS.length);
            color = parseInt(p, "color", COLORS[colorIndex]);
            boxes = Boolean.parseBoolean(p.getProperty("boxes", "true"));
            names = Boolean.parseBoolean(p.getProperty("names", "true"));
            healthBars = Boolean.parseBoolean(p.getProperty("healthBars", "true"));
            tracers = Boolean.parseBoolean(p.getProperty("tracers", "false"));
            filledBoxes = Boolean.parseBoolean(p.getProperty("filledBoxes", "false"));
            distance = Boolean.parseBoolean(p.getProperty("distance", "true"));
        } catch (IOException exception) {
            NexusClient.LOGGER.error("Could not load ESP settings", exception);
        }
    }

    public static void saveSettings() {
        Properties p = new Properties();
        p.setProperty("range", Integer.toString(range));
        p.setProperty("colorIndex", Integer.toString(colorIndex));
        p.setProperty("color", Integer.toString(color));
        p.setProperty("boxes", Boolean.toString(boxes));
        p.setProperty("names", Boolean.toString(names));
        p.setProperty("healthBars", Boolean.toString(healthBars));
        p.setProperty("tracers", Boolean.toString(tracers));
        p.setProperty("filledBoxes", Boolean.toString(filledBoxes));
        p.setProperty("distance", Boolean.toString(distance));

        Path path = settingsPath();
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream output = Files.newOutputStream(path)) {
                p.store(output, "NEXUS ESP settings");
            }
        } catch (IOException exception) {
            NexusClient.LOGGER.error("Could not save ESP settings", exception);
        }
    }

    public static int getRange() { return range; }
    public static void setRange(int value) {
        range = Mth.clamp(value, 8, 128);
        saveSettings();
    }

    public static boolean showBoxes() { return boxes; }
    public static void setShowBoxes(boolean value) {
        boxes = value;
        saveSettings();
    }

    public static boolean showNames() { return names; }
    public static void setShowNames(boolean value) {
        names = value;
        saveSettings();
    }

    public static boolean showHealthBars() { return healthBars; }
    public static void setShowHealthBars(boolean value) {
        healthBars = value;
        saveSettings();
    }

    public static boolean showTracers() { return tracers; }
    public static void setShowTracers(boolean value) {
        tracers = value;
        saveSettings();
    }

    public static boolean showFilledBoxes() { return filledBoxes; }
    public static void setShowFilledBoxes(boolean value) {
        filledBoxes = value;
        saveSettings();
    }

    public static boolean showDistance() { return distance; }
    public static void setShowDistance(boolean value) {
        distance = value;
        saveSettings();
    }

    public static int getColor() { return color; }
    public static void setColor(int argb) {
        color = argb;
        saveSettings();
    }

    public static void nextColor() {
        colorIndex = (colorIndex + 1) % COLORS.length;
        color = COLORS[colorIndex];
        saveSettings();
    }

    public void setMaxDistance(float value) {
        if (Float.isFinite(value)) {
            maxDistance = Mth.clamp(value, 1.0F, 128.0F);
        }
    }

    public float getMaxDistance() {
        return maxDistance;
    }

    private record Projection(
            Vec3 camera, Vec3 forward, Vec3 right, Vec3 up,
            double tanHalfFov, double aspect, int width, int height
    ) {}

    private record ScreenBounds(
            float minX, float minY, float maxX, float maxY
    ) {}
}
