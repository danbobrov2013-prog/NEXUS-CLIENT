package dev.nexus.client.update;

import dev.nexus.client.NexusClient;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Optional version check. It never downloads or installs files. */
public final class UpdateChecker {
    private static final Pattern VERSION_PATTERN =
            Pattern.compile("\\d+\\.\\d+\\.\\d+(?:[-+][A-Za-z0-9.-]+)?");
    private static final Pattern JSON_VERSION =
            Pattern.compile("\"version\"\\s*:\\s*\"([^\"]+)\"", Pattern.CASE_INSENSITIVE);
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private UpdateChecker() {}

    public static void check() {
        String url = readUpdateUrl();
        if (url.isBlank()) return;

        final URI uri;
        try {
            uri = URI.create(url);
            if (!"https".equalsIgnoreCase(uri.getScheme())
                    && !"http".equalsIgnoreCase(uri.getScheme())) return;
        } catch (IllegalArgumentException exception) {
            NexusClient.LOGGER.warn("Invalid NEXUS update_url", exception);
            return;
        }

        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(6))
                .header("User-Agent", "NEXUS-CLIENT/" + NexusClient.VERSION)
                .GET()
                .build();

        CompletableFuture.runAsync(() -> {
            try {
                HttpResponse<String> response = HTTP.send(request,
                        HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() < 200 || response.statusCode() >= 300) return;
                String candidate = extractVersion(response.body());
                if (!candidate.isBlank() && compareVersions(candidate, NexusClient.VERSION) > 0) {
                    Minecraft.getInstance().execute(() -> {
                        Minecraft mc = Minecraft.getInstance();
                        if (mc.player != null) {
                            mc.player.displayClientMessage(Component.literal(
                                    "[NEXUS] Доступна версия " + candidate), false);
                        }
                    });
                }
            } catch (IOException exception) {
                NexusClient.LOGGER.debug("NEXUS update check failed: {}", exception.toString());
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            } catch (RuntimeException exception) {
                NexusClient.LOGGER.debug("NEXUS update check failed", exception);
            }
        });
    }

    private static String readUpdateUrl() {
        Path path = Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config").resolve("nexus-update.properties");
        if (!Files.isRegularFile(path)) return "";
        Properties properties = new Properties();
        try (var input = Files.newInputStream(path)) {
            properties.load(input);
            return properties.getProperty("update_url", "").trim();
        } catch (IOException exception) {
            NexusClient.LOGGER.warn("Could not read NEXUS update config", exception);
            return "";
        }
    }

    private static String extractVersion(String body) {
        if (body == null || body.isBlank()) return "";
        Matcher json = JSON_VERSION.matcher(body);
        if (json.find()) {
            Matcher version = VERSION_PATTERN.matcher(json.group(1));
            return version.find() ? version.group() : "";
        }
        Matcher matcher = VERSION_PATTERN.matcher(body);
        return matcher.find() ? matcher.group() : "";
    }

    private static int compareVersions(String first, String second) {
        int[] a = numericParts(first);
        int[] b = numericParts(second);
        for (int i = 0; i < 3; i++) {
            int comparison = Integer.compare(a[i], b[i]);
            if (comparison != 0) return comparison;
        }
        boolean aRelease = !first.contains("-");
        boolean bRelease = !second.contains("-");
        return Boolean.compare(aRelease, bRelease);
    }

    private static int[] numericParts(String version) {
        String base = version.split("[-+]", 2)[0];
        String[] parts = base.split("\\.");
        int[] result = new int[3];
        for (int i = 0; i < Math.min(3, parts.length); i++) {
            try { result[i] = Integer.parseInt(parts[i]); }
            catch (NumberFormatException ignored) { result[i] = 0; }
        }
        return result;
    }
}
