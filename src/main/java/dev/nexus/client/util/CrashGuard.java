package dev.nexus.client.util;

import dev.nexus.client.NexusClient;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** Isolates render/UI failures and writes their stack traces to config/nexus-crash.log. */
public final class CrashGuard {
    private static final ConcurrentMap<String, Long> LAST_NOTICE = new ConcurrentHashMap<>();

    private CrashGuard() {}

    public static void run(String component, Runnable action) {
        try {
            action.run();
        } catch (Throwable error) {
            if (error instanceof VirtualMachineError fatal) throw fatal;
            if (error instanceof ThreadDeath death) throw death;
            record(component, error);
        }
    }

    public static void record(String component, Throwable error) {
        StringWriter buffer = new StringWriter();
        error.printStackTrace(new PrintWriter(buffer));
        String entry = "[" + Instant.now() + "] " + component + "\n" + buffer + "\n";
        Path directory = Minecraft.getInstance().gameDirectory.toPath().resolve("config");
        try {
            Files.createDirectories(directory);
            Files.writeString(directory.resolve("nexus-crash.log"), entry,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ioException) {
            NexusClient.LOGGER.error("Could not write NEXUS crash log", ioException);
        }
        NexusClient.LOGGER.error("NEXUS guarded component failed: {}", component, error);

        long now = System.currentTimeMillis();
        long previous = LAST_NOTICE.getOrDefault(component, 0L);
        if (now - previous < 5000L) return;
        LAST_NOTICE.put(component, now);
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.player != null) {
                mc.player.displayClientMessage(Component.literal(
                        "[NEXUS] Ошибка рендера, подробности в логе"), false);
            }
        });
    }
}
