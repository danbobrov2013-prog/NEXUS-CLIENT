package dev.nexus.client.visual;

import imgui.ImDrawList;
import imgui.ImVec2;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Screen-space renderer adapter for Dear ImGui.
 *
 * Call render() while an ImGui frame is active and pass that frame's draw list.
 * This class does not create or own an ImGui context or rendering backend.
 *
 * It is restricted to a local singleplayer world. It does not send packets,
 * modify camera rotation, or interact with entities.
 *
 * The filter is the caller's entity policy. No line-of-sight test is performed:
 * every matching entity in the local search volume is passed to the callback.
 */
public final class EntityEspRenderer {
    private static final float MIN_DISTANCE = 1.0F;
    private static final float DEFAULT_MAX_DISTANCE = 64.0F;
    private static final float MIN_FOV = 30.0F;
    private static final float MAX_FOV = 110.0F;

    // Dear ImGui IM_COL32 packing: R bits 0..7, G 8..15, B 16..23, A 24..31.
    private int color = rgba(53, 230, 154, 255);
    private float maxDistance = DEFAULT_MAX_DISTANCE;

    private Predicate<LivingEntity> defaultFilter;
    private Consumer<LivingEntity> renderCallback;

    private ImDrawList currentDrawList;
    private Minecraft currentMinecraft;
    private LivingEntity currentEntity;
    private ScreenBounds currentBounds;

    private int viewportWidth;
    private int viewportHeight;

    private Vec3 cameraPosition;
    private Vec3 forward;
    private Vec3 right;
    private Vec3 cameraUp;
    private double tanHalfFov;
    private double aspectRatio;

    public EntityEspRenderer(
            Predicate<LivingEntity> filter,
            Consumer<LivingEntity> renderCallback
    ) {
        this.defaultFilter = filter != null ? filter : entity -> true;
        this.renderCallback = renderCallback != null ? renderCallback : entity -> {};
    }

    public EntityEspRenderer(Predicate<LivingEntity> filter) {
        this(filter, entity -> {});
    }

    public EntityEspRenderer(Consumer<LivingEntity> renderCallback) {
        this(entity -> true, renderCallback);
    }

    public EntityEspRenderer() {
        this(entity -> true, entity -> {});
    }

    public void setFilter(Predicate<LivingEntity> filter) {
        this.defaultFilter = filter != null ? filter : entity -> true;
    }

    public void setRenderCallback(Consumer<LivingEntity> callback) {
        this.renderCallback = callback != null ? callback : entity -> {};
    }

    /**
     * Sets an ImGui packed color. Use rgba(r, g, b, a) to create one.
     */
    public void setColor(int rgba) {
        this.color = rgba;
    }

    public int getColor() {
        return color;
    }

    public static int rgba(int red, int green, int blue, int alpha) {
        return (red & 0xFF)
                | ((green & 0xFF) << 8)
                | ((blue & 0xFF) << 16)
                | ((alpha & 0xFF) << 24);
    }

    public void setMaxDistance(float distance) {
        if (!Float.isFinite(distance)) {
            return;
        }
        this.maxDistance = Mth.clamp(distance, MIN_DISTANCE, 256.0F);
    }

    public float getMaxDistance() {
        return maxDistance;
    }

    /**
     * Iterates LivingEntity instances in the supplied radius and invokes
     * renderCallback for every entity accepted by the filter.
     *
     * No line-of-sight check is performed. This renderer only runs when
     * mc.hasSingleplayerServer() is true.
     */
    public void render(
            ImDrawList dl,
            Minecraft mc,
            float range,
            Predicate<LivingEntity> filter
    ) {
        if (dl == null || mc == null || !mc.hasSingleplayerServer()
                || mc.player == null || mc.level == null
                || !Float.isFinite(range) || range <= 0.0F) {
            return;
        }

        float effectiveRange = Math.min(range, maxDistance);
        if (effectiveRange < MIN_DISTANCE) {
            return;
        }

        Predicate<LivingEntity> activeFilter =
                filter != null ? filter : defaultFilter;

        prepareFrame(dl, mc);

        AABB searchBox = mc.player.getBoundingBox().inflate(effectiveRange);
        List<LivingEntity> entities = mc.level.getEntitiesOfClass(
                LivingEntity.class,
                searchBox,
                entity -> entity != null
                        && entity.isAlive()
                        && entity.getHealth() > 0.0F
                        && mc.player.distanceTo(entity) <= effectiveRange
                        && activeFilter.test(entity)
        );

        try {
            for (LivingEntity entity : entities) {
                currentEntity = entity;
                currentBounds = project(entity.getBoundingBox());

                // Callback runs for each entity accepted by the search predicate.
                // Draw helpers no-op if the entity is not currently on screen.
                renderCallback.accept(entity);
            }
        } finally {
            currentEntity = null;
            currentBounds = null;
            currentDrawList = null;
            currentMinecraft = null;
        }
    }

    private void prepareFrame(ImDrawList dl, Minecraft mc) {
        currentDrawList = dl;
        currentMinecraft = mc;

        viewportWidth = mc.getWindow().getGuiScaledWidth();
        viewportHeight = mc.getWindow().getGuiScaledHeight();

        cameraPosition = mc.player.getEyePosition();
        forward = mc.player.getViewVector(1.0F).normalize();

        Vec3 worldUp = new Vec3(0.0, 1.0, 0.0);
        right = worldUp.cross(forward);
        if (right.lengthSqr() < 1.0E-6) {
            right = new Vec3(1.0, 0.0, 0.0);
        } else {
            right = right.normalize();
        }
        cameraUp = forward.cross(right).normalize();

        double fov = Mth.clamp(mc.options.fov().get(), MIN_FOV, MAX_FOV);
        tanHalfFov = Math.tan(Math.toRadians(fov * 0.5));
        aspectRatio = viewportHeight > 0
                ? viewportWidth / (double) viewportHeight
                : 1.0;
    }

    public void drawBox(LivingEntity entity) {
        ScreenBounds bounds = boundsFor(entity);
        if (bounds == null) return;

        currentDrawList.AddRect(
                point(bounds.minX, bounds.minY),
                point(bounds.maxX, bounds.maxY),
                color,
                2.0F,
                0,
                1.25F
        );
    }

    public void drawFilledBox(LivingEntity entity) {
        ScreenBounds bounds = boundsFor(entity);
        if (bounds == null) return;

        currentDrawList.AddRectFilled(
                point(bounds.minX + 1.0F, bounds.minY + 1.0F),
                point(bounds.maxX - 1.0F, bounds.maxY - 1.0F),
                withAlpha(color, 48),
                2.0F,
                0
        );
    }

    public void drawName(LivingEntity entity) {
        ScreenBounds bounds = boundsFor(entity);
        if (bounds == null) return;

        currentDrawList.AddText(
                point(bounds.centerX(), Math.max(2.0F, bounds.minY - 13.0F)),
                color,
                entity.getDisplayName().getString(),
                null
        );
    }

    public void drawHealthBar(LivingEntity entity) {
        ScreenBounds bounds = boundsFor(entity);
        if (bounds == null) return;

        float height = Math.max(1.0F, bounds.maxY - bounds.minY);
        float ratio = Mth.clamp(
                entity.getHealth() / Math.max(1.0F, entity.getMaxHealth()),
                0.0F,
                1.0F
        );

        float barX = Math.max(1.0F, bounds.minX - 5.0F);
        currentDrawList.AddRectFilled(
                point(barX, bounds.minY),
                point(barX + 2.0F, bounds.maxY),
                rgba(24, 30, 32, 210),
                1.0F,
                0
        );

        if (ratio > 0.0F) {
            int healthColor = ratio > 0.5F
                    ? rgba(53, 230, 154, 245)
                    : rgba(255, 184, 77, 245);
            float filledHeight = height * ratio;

            currentDrawList.AddRectFilled(
                    point(barX, bounds.maxY - filledHeight),
                    point(barX + 2.0F, bounds.maxY),
                    healthColor,
                    1.0F,
                    0
            );
        }
    }

    public void drawTracer(LivingEntity entity) {
        ScreenBounds bounds = boundsFor(entity);
        if (bounds == null) return;

        currentDrawList.AddLine(
                point(viewportWidth * 0.5F, viewportHeight - 2.0F),
                point(bounds.centerX(), bounds.maxY),
                color,
                1.0F
        );
    }

    public void drawDistance(LivingEntity entity) {
        ScreenBounds bounds = boundsFor(entity);
        if (bounds == null || currentMinecraft == null
                || currentMinecraft.player == null) {
            return;
        }

        float distance = currentMinecraft.player.distanceTo(entity);
        String label = String.format(Locale.ROOT, "%.1fm", distance);

        currentDrawList.AddText(
                point(bounds.centerX(),
                        Math.min(viewportHeight - 10.0F, bounds.maxY + 3.0F)),
                withAlpha(color, 230),
                label,
                null
        );
    }

    public void renderAllFeatures(LivingEntity entity) {
        drawFilledBox(entity);
        drawBox(entity);
        drawName(entity);
        drawHealthBar(entity);
        drawTracer(entity);
        drawDistance(entity);
    }

    private ScreenBounds boundsFor(LivingEntity entity) {
        if (entity == null || entity != currentEntity || currentDrawList == null) {
            return null;
        }
        return currentBounds;
    }

    private ScreenBounds project(AABB box) {
        if (viewportWidth <= 0 || viewportHeight <= 0 || tanHalfFov <= 0.0) {
            return null;
        }

        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        int projectedCorners = 0;

        for (int corner = 0; corner < 8; corner++) {
            double x = (corner & 1) == 0 ? box.minX : box.maxX;
            double y = (corner & 2) == 0 ? box.minY : box.maxY;
            double z = (corner & 4) == 0 ? box.minZ : box.maxZ;

            Vec3 relative = new Vec3(x, y, z).subtract(cameraPosition);
            double depth = relative.dot(forward);
            if (depth <= 0.05) {
                continue;
            }

            double cameraX = relative.dot(right);
            double cameraY = relative.dot(cameraUp);
            double normalizedX = cameraX / (depth * tanHalfFov * aspectRatio);
            double normalizedY = cameraY / (depth * tanHalfFov);

            double screenX = (normalizedX * 0.5 + 0.5) * viewportWidth;
            double screenY = (0.5 - normalizedY * 0.5) * viewportHeight;

            minX = Math.min(minX, screenX);
            minY = Math.min(minY, screenY);
            maxX = Math.max(maxX, screenX);
            maxY = Math.max(maxY, screenY);
            projectedCorners++;
        }

        if (projectedCorners == 0
                || maxX < 0.0 || maxY < 0.0
                || minX >= viewportWidth || minY >= viewportHeight) {
            return null;
        }

        return new ScreenBounds(
                (float) Math.max(0.0, minX),
                (float) Math.max(0.0, minY),
                (float) Math.min(viewportWidth, maxX),
                (float) Math.min(viewportHeight, maxY)
        );
    }

    private static ImVec2 point(float x, float y) {
        return new ImVec2(x, y);
    }

    private static int withAlpha(int packedColor, int alpha) {
        return (packedColor & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    private record ScreenBounds(float minX, float minY, float maxX, float maxY) {
        float centerX() {
            return (minX + maxX) * 0.5F;
        }
    }
}
