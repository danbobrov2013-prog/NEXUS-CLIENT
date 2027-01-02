package dev.nexus.client.config;

import dev.nexus.client.NexusClient;
import dev.nexus.client.visual.EspRenderer;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class ClientConfig {
    public static final ClientConfig INSTANCE = new ClientConfig();
    private boolean performanceMode;
    private boolean performanceOverridesApplied;
    private boolean previousTracers;
    private boolean previousFilledBoxes;

    private ClientConfig() {}

    public boolean isPerformanceMode() { return performanceMode; }

    public void setPerformanceMode(boolean enabled) {
        performanceMode = enabled;
        applyPerformanceMode();
        save();
    }

    public void applyPerformanceMode() {
        if (performanceMode) {
            if (!performanceOverridesApplied) {
                previousTracers = EspRenderer.showTracers();
                previousFilledBoxes = EspRenderer.showFilledBoxes();
                performanceOverridesApplied = true;
            }
            EspRenderer.setShowTracers(false);
            EspRenderer.setShowFilledBoxes(false);
        } else if (performanceOverridesApplied) {
            EspRenderer.setShowTracers(previousTracers);
            EspRenderer.setShowFilledBoxes(previousFilledBoxes);
            performanceOverridesApplied = false;
        }
    }

    public void load() {
        Path path = path();
        if (!Files.isRegularFile(path)) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            p.load(in);
            performanceMode = Boolean.parseBoolean(p.getProperty("performanceMode", "false"));
        } catch (IOException exception) {
            NexusClient.LOGGER.warn("Could not load client config", exception);
        }
    }

    public void save() {
        Properties p = new Properties();
        p.setProperty("performanceMode", Boolean.toString(performanceMode));
        try {
            Files.createDirectories(path().getParent());
            try (OutputStream out = Files.newOutputStream(path())) { p.store(out, "NEXUS client config"); }
        } catch (IOException exception) {
            NexusClient.LOGGER.warn("Could not save client config", exception);
        }
    }

    private Path path() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config").resolve("nexus-client.properties");
    }
}
