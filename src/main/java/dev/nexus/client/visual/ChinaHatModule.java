package dev.nexus.client.visual;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.nexus.client.NexusClient;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Cosmetic cone hat renderer. It never changes entity state or sends packets. */
public final class ChinaHatModule {
    public static final ChinaHatModule INSTANCE = new ChinaHatModule();
    private static final int SEGMENTS = 48;
    private static final RenderType FILL_TYPE = RenderType.create(
            "nexus:chinahat_fill",
            RenderSetup.builder(RenderPipelines.DEBUG_TRIANGLE_FAN).createRenderSetup()
    );
    private static final RenderType LINE_TYPE = RenderType.create(
            "nexus:chinahat_lines",
            RenderSetup.builder(RenderPipelines.LINES).createRenderSetup()
    );

    private boolean enabled;
    private float radius = 0.72F;
    private float height = 0.34F;
    private int color = 0xDFFF3030;
    private boolean outline = true;
    private boolean showOnSelf = true;
    private boolean showOnOthers;

    private ChinaHatModule() {}

    public static void register() {
        LevelRenderEvents.END_MAIN.register(ChinaHatModule::render);
    }

    public boolean isEnabled() {
        return NexusClient.MODULES.find("ChinaHat")
                .map(module -> module.isEnabled())
                .orElse(enabled);
    }

    public void setEnabled(boolean value) {
        enabled = value;
        NexusClient.MODULES.find("ChinaHat").ifPresent(module -> module.setEnabled(value));
        saveSettings();
    }

    public void toggle() { setEnabled(!isEnabled()); }

    /** Called by the shared module state when ClickGUI or a profile toggles this module. */
    public void onModuleToggle(boolean value) {
        enabled = value;
        saveSettings();
    }
    public float getRadius() { return radius; }
    public void setRadius(float value) { radius = Mth.clamp(value, 0.3F, 1.5F); saveSettings(); }
    public float getHeight() { return height; }
    public void setHeight(float value) { height = Mth.clamp(value, 0.2F, 1.0F); saveSettings(); }
    public int getColor() { return color; }
    public void setColor(int value) { color = value; saveSettings(); }
    public boolean isOutline() { return outline; }
    public void setOutline(boolean value) { outline = value; saveSettings(); }
    public boolean isShowOnSelf() { return showOnSelf; }
    public void setShowOnSelf(boolean value) { showOnSelf = value; saveSettings(); }
    public boolean isShowOnOthers() { return showOnOthers; }
    public void setShowOnOthers(boolean value) { showOnOthers = value; saveSettings(); }

    public void loadSettings() {
        Path path = settingsPath();
        if (!Files.isRegularFile(path)) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            p.load(in);
            enabled = Boolean.parseBoolean(p.getProperty("enabled", "false"));
            radius = Mth.clamp(parseFloat(p, "radius", 0.72F), 0.3F, 1.5F);
            height = Mth.clamp(parseFloat(p, "height", 0.34F), 0.2F, 1.0F);
            color = parseInt(p, "color", 0xDFFF3030);
            outline = Boolean.parseBoolean(p.getProperty("outline", "true"));
            showOnSelf = Boolean.parseBoolean(p.getProperty("showOnSelf", "true"));
            showOnOthers = Boolean.parseBoolean(p.getProperty("showOnOthers", "false"));
            NexusClient.MODULES.find("ChinaHat").ifPresent(module -> module.setEnabled(enabled));
        } catch (IOException ex) {
            NexusClient.LOGGER.warn("Could not load ChinaHat settings", ex);
        }
    }

    public void saveSettings() {
        Properties p = new Properties();
        p.setProperty("enabled", Boolean.toString(isEnabled()));
        p.setProperty("radius", Float.toString(radius));
        p.setProperty("height", Float.toString(height));
        p.setProperty("color", Integer.toUnsignedString(color));
        p.setProperty("outline", Boolean.toString(outline));
        p.setProperty("showOnSelf", Boolean.toString(showOnSelf));
        p.setProperty("showOnOthers", Boolean.toString(showOnOthers));
        Path path = settingsPath();
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream out = Files.newOutputStream(path)) {
                p.store(out, "NEXUS ChinaHat cosmetic settings");
            }
        } catch (IOException ex) {
            NexusClient.LOGGER.warn("Could not save ChinaHat settings", ex);
        }
    }

    private static float parseFloat(Properties p, String key, float fallback) {
        try { return Float.parseFloat(p.getProperty(key, Float.toString(fallback))); }
        catch (RuntimeException ex) { return fallback; }
    }

    private static int parseInt(Properties p, String key, int fallback) {
        try { return (int) Long.parseUnsignedLong(p.getProperty(key, Integer.toUnsignedString(fallback))); }
        catch (RuntimeException ex) { return fallback; }
    }

    private static Path settingsPath() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config").resolve("nexus-chinahat.properties");
    }

    private static void render(LevelRenderContext context) {
        ChinaHatModule self = INSTANCE;
        Minecraft mc = Minecraft.getInstance();
        if (!self.isEnabled() || mc.level == null || mc.player == null
                || mc.options.hideGui || context == null || context.bufferSource() == null) return;

        Vec3 camera = mc.gameRenderer.getMainCamera().position();
        PoseStack poseStack = context.poseStack();
        Matrix4f pose = poseStack.last().pose();
        VertexConsumer fill = context.bufferSource().getBuffer(FILL_TYPE);
        VertexConsumer lines = self.outline
                ? context.bufferSource().getBuffer(LINE_TYPE) : null;

        for (Player player : mc.level.players()) {
            if (player == null || !player.isAlive()
                    || (player == mc.player ? !self.showOnSelf : !self.showOnOthers)
                    || player.distanceToSqr(mc.player) > 64.0 * 64.0
                    || player.isSwimming() || player.isFallFlying() || player.isCrouching()) continue;

            Vec3 eye = player.getEyePosition();
            double baseX = eye.x - camera.x;
            double baseY = eye.y - camera.y + 0.04;
            double baseZ = eye.z - camera.z;
            drawCone(fill, lines, pose, baseX, baseY, baseZ,
                    self.radius, self.height, self.color, self.outline);
        }
    }

    private static void drawCone(
            VertexConsumer fill, VertexConsumer lines, Matrix4f pose,
            double x, double y, double z, float radius, float height,
            int argb, boolean drawOutline
    ) {
        int alpha = (argb >>> 24) & 255;
        int red = (argb >>> 16) & 255;
        int green = (argb >>> 8) & 255;
        int blue = argb & 255;
        int dark = shade(red, green, blue, 0.55F, alpha);
        int light = shade(red, green, blue, 1.18F, alpha);
        float tipY = (float) (y + height);
        float baseY = (float) y;

        // DEBUG_TRIANGLE_FAN expects one apex followed by the base-ring vertices.
        vertex(fill, pose, (float) x, tipY, (float) z, light);
        for (int i = 0; i <= SEGMENTS; i++) {
            double angle = Math.PI * 2.0 * (i % SEGMENTS) / SEGMENTS;
            float ringX = (float) (x + Math.cos(angle) * radius);
            float ringZ = (float) (z + Math.sin(angle) * radius);
            int face = (i & 1) == 0 ? dark : light;
            vertex(fill, pose, ringX, baseY, ringZ, face);
        }

        if (drawOutline && lines != null) {
            for (int i = 0; i < SEGMENTS; i++) {
                double a0 = Math.PI * 2.0 * i / SEGMENTS;
                double a1 = Math.PI * 2.0 * (i + 1) / SEGMENTS;
                float x0 = (float) (x + Math.cos(a0) * radius);
                float z0 = (float) (z + Math.sin(a0) * radius);
                float x1 = (float) (x + Math.cos(a1) * radius);
                float z1 = (float) (z + Math.sin(a1) * radius);
                line(lines, pose, x0, baseY, z0, x1, baseY, z1, 0xEFFFFFFF);
                line(lines, pose, x0, baseY, z0, (float) x, tipY, (float) z, 0xBFFFFFFF);
            }
        }
    }

    private static void vertex(VertexConsumer consumer, Matrix4f pose,
                               float x, float y, float z, int color) {
        consumer.addVertex(pose, x, y, z).setColor(color);
    }

    private static void line(VertexConsumer consumer, Matrix4f pose,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2, int color) {
        consumer.addVertex(pose, x1, y1, z1).setColor(color).setNormal(0.0F, 1.0F, 0.0F);
        consumer.addVertex(pose, x2, y2, z2).setColor(color).setNormal(0.0F, 1.0F, 0.0F);
    }

    private static int shade(int r, int g, int b, float scale, int alpha) {
        int rr = Mth.clamp(Math.round(r * scale), 0, 255);
        int gg = Mth.clamp(Math.round(g * scale), 0, 255);
        int bb = Mth.clamp(Math.round(b * scale), 0, 255);
        return (alpha << 24) | (rr << 16) | (gg << 8) | bb;
    }
}
