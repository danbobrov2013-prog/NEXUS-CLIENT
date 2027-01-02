package dev.nexus.client.hud;

import dev.nexus.client.NexusClient;
import dev.nexus.client.config.ClientConfig;
import dev.nexus.client.hud.elements.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Properties;

public final class HudManager {
    public static final HudManager INSTANCE = new HudManager();
    private final List<HudElement> elements = new ArrayList<>();
    private long lastUpdateNanos;

    private HudManager() {}

    public synchronized void register(HudElement element) {
        if (element == null || getById(element.getId()).isPresent()) return;
        elements.add(element);
    }

    public synchronized Optional<HudElement> getById(String id) {
        return elements.stream().filter(e -> e.getId().equalsIgnoreCase(id)).findFirst();
    }

    public synchronized List<HudElement> getAll() {
        return Collections.unmodifiableList(new ArrayList<>(elements));
    }

    public synchronized void registerDefaults(Minecraft mc) {
        if (!elements.isEmpty()) return;
        // Client entrypoints run before Minecraft creates its Window (notably in FCL).
        // Use a safe initial position; HUD elements can be repositioned after startup.
        int bottom = mc.getWindow() == null
                ? 200
                : Math.max(32, mc.getWindow().getGuiScaledHeight() - 160);
        register(new WatermarkElement(4, 4));
        register(new FpsElement(4, 24));
        register(new PingElement(4, 40));
        register(new CoordinatesElement(4, 56));
        register(new DirectionElement(4, 72));
        register(new KeystrokesElement(4, bottom));
        register(new ArmorStatusElement(4, 98));
        register(new PotionEffectsElement(4, 122));
        ItemCounterElement itemCounter = new ItemCounterElement(4, 180);
        itemCounter.loadSettings();
        register(itemCounter);
        register(new CpsElement(4, 194));
        register(new ComboElement(4, 208));
        register(new ReachElement(4, 222));
        register(new ActiveModulesElement(4, 236));
        register(new MemoryElement(4, 254));
    }

    public void renderAll(GuiGraphicsExtractor gfx, Minecraft mc) {
        long now = System.nanoTime();
        boolean update = !ClientConfig.INSTANCE.isPerformanceMode()
                || now - lastUpdateNanos >= 33_333_333L;
        if (update) {
            lastUpdateNanos = now;
            for (HudElement element : getAll()) {
                if (!element.isEnabled()) continue;
                try {
                    element.update(mc);
                } catch (RuntimeException ex) {
                    NexusClient.LOGGER.warn("HUD element '{}' failed to update", element.getId(), ex);
                }
            }
        }

        // Always draw cached state. Skipping draw calls here would make HUD flash on/off.
        for (HudElement element : getAll()) {
            if (!element.isEnabled()) continue;
            gfx.pose().pushMatrix();
            try {
                gfx.pose().translate(element.getX(), element.getY());
                gfx.pose().scale(element.getScale(), element.getScale());
                element.render(gfx, mc, 0, 0, element.getScale(), element.getOpacity());
            } catch (RuntimeException ex) {
                NexusClient.LOGGER.warn("HUD element '{}' failed to render", element.getId(), ex);
            } finally {
                gfx.pose().popMatrix();
            }
        }
    }

    public synchronized boolean resetElement(String id) {
        Optional<HudElement> found = getById(id);
        if (found.isEmpty()) return false;
        HudElement element = found.get();
        if (element instanceof AbstractHudElement base) base.resetToDefaults();
        else {
            element.setX(0);
            element.setY(0);
            element.setScale(1.0F);
            element.setOpacity(1.0F);
        }
        return true;
    }

    public synchronized int enabledCount() {
        return (int) elements.stream().filter(HudElement::isEnabled).count();
    }

    public synchronized void resetPositions() {
        for (HudElement element : elements) {
            if (element instanceof AbstractHudElement base) base.resetToDefaults();
        }
    }

    public void save() {
        Properties p = new Properties();
        for (HudElement e : getAll()) {
            String k = "element." + e.getId() + ".";
            p.setProperty(k + "enabled", Boolean.toString(e.isEnabled()));
            p.setProperty(k + "x", Integer.toString(e.getX()));
            p.setProperty(k + "y", Integer.toString(e.getY()));
            p.setProperty(k + "scale", Float.toString(e.getScale()));
            p.setProperty(k + "opacity", Float.toString(e.getOpacity()));
        }
        Path path = path();
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream out = Files.newOutputStream(path)) { p.store(out, "NEXUS HUD layout"); }
        } catch (IOException ex) {
            NexusClient.LOGGER.warn("Could not save HUD layout", ex);
        }
    }

    public void load() {
        Path path = path();
        if (!Files.isRegularFile(path)) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            p.load(in);
            for (HudElement e : getAll()) {
                String k = "element." + e.getId() + ".";
                e.setEnabled(Boolean.parseBoolean(p.getProperty(k + "enabled", Boolean.toString(e.isEnabled()))));
                e.setX(parseInt(p.getProperty(k + "x"), e.getX()));
                e.setY(parseInt(p.getProperty(k + "y"), e.getY()));
                e.setScale(parseFloat(p.getProperty(k + "scale"), e.getScale()));
                e.setOpacity(parseFloat(p.getProperty(k + "opacity"), e.getOpacity()));
            }
        } catch (IOException ex) {
            NexusClient.LOGGER.warn("Could not load HUD layout", ex);
        }
    }

    private static int parseInt(String value, int fallback) {
        try { return Integer.parseInt(value); } catch (RuntimeException ex) { return fallback; }
    }
    private static float parseFloat(String value, float fallback) {
        try { return Float.parseFloat(value); } catch (RuntimeException ex) { return fallback; }
    }
    private Path path() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("nexus-hud.properties");
    }
}
