package dev.nexus.client.config;

import dev.nexus.client.NexusClient;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

public final class ThemeManager {
    public enum Theme {
        NOVA(0xFF0B0D16, 0xFF8C5CFF, 0xFF35C7F4, 0xFFF1F3FA, 0xFFFFCA73, 0xFFFF5C78),
        DARK(0xFF0A0E12, 0xFF35E69A, 0xFF4C9FFF, 0xFFF1F7F4, 0xFFFFB84D, 0xFFFF6E82),
        LIGHT(0xFFF0F3F5, 0xFF168A5B, 0xFF286EC0, 0xFF172027, 0xFFB87412, 0xFFC43B50),
        NEON(0xFF080719, 0xFFFF32CE, 0xFF2DE2E6, 0xFFF7F0FF, 0xFFFFD166, 0xFFFF4F6D),
        MATRIX(0xFF020B05, 0xFF52FF65, 0xFF1BBF77, 0xFFD4FFD8, 0xFFB3D94B, 0xFFFF625A);

        public final int background, accent1, accent2, text, warning, danger;
        Theme(int background, int accent1, int accent2, int text, int warning, int danger) {
            this.background = background;
            this.accent1 = accent1;
            this.accent2 = accent2;
            this.text = text;
            this.warning = warning;
            this.danger = danger;
        }
    }

    public static final ThemeManager INSTANCE = new ThemeManager();
    private Theme current = Theme.NOVA;
    private ThemeManager() {}
    public Theme current() { return current; }

    public void setTheme(Theme theme) {
        if (theme == null) return;
        current = theme;
        save();
    }

    public void load() {
        Path path = path();
        if (!Files.isRegularFile(path)) return;
        Properties properties = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            properties.load(in);
            current = Theme.valueOf(properties.getProperty("theme", "NOVA").toUpperCase(Locale.ROOT));
        } catch (IOException | IllegalArgumentException exception) {
            NexusClient.LOGGER.warn("Could not load NEXUS theme", exception);
        }
    }

    public void save() {
        Properties p = new Properties();
        p.setProperty("theme", current.name());
        p.setProperty("background", String.format("#%08X", current.background));
        p.setProperty("accent1", String.format("#%08X", current.accent1));
        p.setProperty("accent2", String.format("#%08X", current.accent2));
        p.setProperty("text", String.format("#%08X", current.text));
        p.setProperty("warning", String.format("#%08X", current.warning));
        p.setProperty("danger", String.format("#%08X", current.danger));
        try {
            Files.createDirectories(path().getParent());
            try (OutputStream out = Files.newOutputStream(path())) { p.store(out, "NEXUS theme"); }
        } catch (IOException exception) {
            NexusClient.LOGGER.warn("Could not save NEXUS theme", exception);
        }
    }

    private Path path() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config").resolve("nexus-theme.properties");
    }
}
