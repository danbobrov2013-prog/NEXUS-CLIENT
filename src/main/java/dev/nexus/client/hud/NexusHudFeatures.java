package dev.nexus.client.hud;

import dev.nexus.client.NexusClient;
import dev.nexus.client.combat.KillAuraModule;
import dev.nexus.client.gui.NexusUi;
import dev.nexus.client.module.Module;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.Locale;

public final class NexusHudFeatures {
    private static final int ACCENT = 0xFF35E69A;
    private static final int TEXT = 0xFFF1F7F4;
    private static final int MUTED = 0xFFB0C0BA;
    private static final int KEY_ON = 0xD51B5944;
    private static final int KEY_OFF = 0xC9182226;
    private static final long SESSION_START_NANOS = System.nanoTime();

    private NexusHudFeatures() {}

    public static void register() {
        HudElementRegistry.addLast(id("fps"), NexusHudFeatures::renderFps);
        HudElementRegistry.addLast(id("coordinates"), NexusHudFeatures::renderCoordinates);
        HudElementRegistry.addLast(id("movement_stats"), NexusHudFeatures::renderMovementStats);
        HudElementRegistry.addLast(id("world_info"), NexusHudFeatures::renderWorldInfo);
        HudElementRegistry.addLast(id("keystrokes"), NexusHudFeatures::renderKeystrokes);
        HudElementRegistry.addLast(id("direction"), NexusHudFeatures::renderDirection);
        HudElementRegistry.addLast(id("ping"), NexusHudFeatures::renderPing);
        HudElementRegistry.addLast(id("armor_status"), NexusHudFeatures::renderArmorStatus);
        HudElementRegistry.addLast(id("potion_effects"), NexusHudFeatures::renderPotionEffects);
        HudElementRegistry.addLast(id("session_timer"), NexusHudFeatures::renderSessionTimer);
        HudElementRegistry.addLast(id("mob_focus_preview"), NexusHudFeatures::renderMobFocusPreview);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(NexusClient.MOD_ID, path);
    }

    private static boolean enabled(String name) {
        return NexusClient.MODULES.find(name)
                .map(Module::isEnabled)
                .orElse(false);
    }

    private static Minecraft client() {
        return Minecraft.getInstance();
    }

    private static void draw(
            GuiGraphicsExtractor graphics,
            String text,
            int x,
            int y,
            int color
    ) {
        graphics.text(client().font, text, x, y, color, true);
    }

    private static void renderFps(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft mc = client();
        if (enabled("FPS Counter")) {
            draw(graphics, "NEXUS  " + mc.getFps() + " FPS", 8, 8, ACCENT);
        }
    }

    private static void renderCoordinates(
            GuiGraphicsExtractor graphics,
            DeltaTracker deltaTracker
    ) {
        Minecraft mc = client();
        if (!enabled("Coordinates") || mc.player == null) {
            return;
        }

        var pos = mc.player.blockPosition();
        draw(graphics,
                String.format(Locale.ROOT, "XYZ  %d  %d  %d",
                        pos.getX(), pos.getY(), pos.getZ()),
                8, 21, TEXT);
    }

    private static void renderMovementStats(
            GuiGraphicsExtractor graphics,
            DeltaTracker deltaTracker
    ) {
        Minecraft mc = client();
        if (!enabled("Movement Stats") || mc.player == null) {
            return;
        }

        var velocity = mc.player.getDeltaMovement();
        double bps = Math.sqrt(
                velocity.x * velocity.x + velocity.z * velocity.z
        ) * 20.0;

        draw(graphics, String.format(Locale.ROOT, "SPEED  %.2f BPS", bps),
                8, 34, TEXT);
    }

    private static void renderWorldInfo(
            GuiGraphicsExtractor graphics,
            DeltaTracker deltaTracker
    ) {
        Minecraft mc = client();
        if (!enabled("World Info") || mc.level == null) {
            return;
        }

        String dimension;
        if (mc.level.dimension().equals(Level.OVERWORLD)) {
            dimension = "OVERWORLD";
        } else if (mc.level.dimension().equals(Level.NETHER)) {
            dimension = "NETHER";
        } else if (mc.level.dimension().equals(Level.END)) {
            dimension = "THE END";
        } else {
            dimension = "CUSTOM";
        }

        long dayTime = Math.floorMod(mc.level.getDefaultClockTime(), 24000L);
        int hour = (int) (((dayTime / 1000L) + 6L) % 24L);
        int minute = (int) ((dayTime % 1000L) * 60L / 1000L);

        draw(graphics,
                String.format(Locale.ROOT, "%s  •  %02d:%02d",
                        dimension, hour, minute),
                8, 47, MUTED);
    }

    private static void renderKeystrokes(
            GuiGraphicsExtractor graphics,
            DeltaTracker deltaTracker
    ) {
        Minecraft mc = client();
        if (!enabled("Keystrokes") || mc.player == null) {
            return;
        }

        int x = 8;
        int y = 80;
        drawKey(graphics, x + 22, y, 20, 18, "W", mc.options.keyUp.isDown());
        drawKey(graphics, x, y + 21, 20, 18, "A", mc.options.keyLeft.isDown());
        drawKey(graphics, x + 22, y + 21, 20, 18, "S", mc.options.keyDown.isDown());
        drawKey(graphics, x + 44, y + 21, 20, 18, "D", mc.options.keyRight.isDown());
        drawKey(graphics, x, y + 42, 64, 15, "SPACE", mc.options.keyJump.isDown());
    }

    private static void drawKey(
            GuiGraphicsExtractor graphics,
            int x,
            int y,
            int width,
            int height,
            String label,
            boolean pressed
    ) {
        graphics.fill(x, y, x + width, y + height, pressed ? KEY_ON : KEY_OFF);
        graphics.fill(x, y, x + width, y + 1, pressed ? ACCENT : 0xFF35413E);
        int textX = x + Math.max(2, (width - client().font.width(label)) / 2);
        int textY = y + Math.max(2, (height - 9) / 2);
        graphics.text(client().font, label, textX, textY,
                pressed ? TEXT : MUTED, true);
    }

    private static void renderDirection(
            GuiGraphicsExtractor graphics,
            DeltaTracker deltaTracker
    ) {
        Minecraft mc = client();
        if (!enabled("Direction") || mc.player == null) {
            return;
        }

        String[] compass = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
        int index = Math.floorMod(Math.round(mc.player.getYRot() / 45.0F), 8);
        draw(graphics,
                String.format(Locale.ROOT, "FACING  %s  •  YAW %.1f°",
                        compass[index], mc.player.getYRot()),
                8, 60, TEXT);
    }

    private static void renderPing(
            GuiGraphicsExtractor graphics,
            DeltaTracker deltaTracker
    ) {
        Minecraft mc = client();
        if (!enabled("Ping Display") || mc.player == null || mc.getConnection() == null) {
            return;
        }

        var playerInfo = mc.getConnection().getPlayerInfo(mc.player.getUUID());
        if (playerInfo != null) {
            draw(graphics, "PING  " + playerInfo.getLatency() + " MS",
                    8, 73, MUTED);
        }
    }

    private static void renderArmorStatus(
            GuiGraphicsExtractor graphics,
            DeltaTracker deltaTracker
    ) {
        Minecraft mc = client();
        if (!enabled("Armor Status") || mc.player == null) {
            return;
        }

        int remaining = 0;
        int maximum = 0;
        int pieces = 0;

        ItemStack[] armor = {
                mc.player.getItemBySlot(EquipmentSlot.HEAD),
                mc.player.getItemBySlot(EquipmentSlot.CHEST),
                mc.player.getItemBySlot(EquipmentSlot.LEGS),
                mc.player.getItemBySlot(EquipmentSlot.FEET)
        };
        for (ItemStack stack : armor) {
            if (stack.isEmpty()) {
                continue;
            }
            pieces++;
            if (stack.isDamageableItem()) {
                int itemMax = stack.getMaxDamage();
                maximum += itemMax;
                remaining += Math.max(0, itemMax - stack.getDamageValue());
            }
        }

        String value = maximum <= 0
                ? "ARMOR  " + pieces + " PIECES"
                : String.format(Locale.ROOT, "ARMOR  %d%%",
                Math.round(remaining * 100.0F / maximum));
        draw(graphics, value, 8, 99, ACCENT);
    }

    private static void renderPotionEffects(
            GuiGraphicsExtractor graphics,
            DeltaTracker deltaTracker
    ) {
        Minecraft mc = client();
        if (!enabled("Potion Effects") || mc.player == null) {
            return;
        }

        int y = 116;
        int count = 0;
        for (MobEffectInstance effect : mc.player.getActiveEffects()) {
            if (count >= 6) {
                break;
            }

            String name = net.minecraft.network.chat.Component
                    .translatable(effect.getDescriptionId()).getString();
            String amplifier = effect.getAmplifier() > 0
                    ? " " + (effect.getAmplifier() + 1)
                    : "";
            String duration = effect.isInfiniteDuration()
                    ? "∞"
                    : formatDuration(effect.getDuration());

            draw(graphics, name + amplifier + "  " + duration,
                    8, y, MUTED);
            y += 12;
            count++;
        }
    }

    private static String formatDuration(int ticks) {
        int seconds = Math.max(0, ticks) / 20;
        return String.format(Locale.ROOT, "%02d:%02d",
                seconds / 60, seconds % 60);
    }

    private static void renderSessionTimer(
            GuiGraphicsExtractor graphics,
            DeltaTracker deltaTracker
    ) {
        if (!enabled("Session Timer")) {
            return;
        }

        long elapsed = Math.max(0L,
                (System.nanoTime() - SESSION_START_NANOS) / 1_000_000_000L);
        long hours = elapsed / 3600L;
        long minutes = (elapsed % 3600L) / 60L;
        long seconds = elapsed % 60L;

        draw(graphics,
                String.format(Locale.ROOT, "SESSION  %02d:%02d:%02d",
                        hours, minutes, seconds),
                8, 190, TEXT);
    }

    /**
     * Display-only focus card. It is intentionally local-singleplayer-only.
     * Preview yaw/pitch values are never written to player rotation.
     */
    private static void renderMobFocusPreview(
            GuiGraphicsExtractor graphics,
            DeltaTracker deltaTracker
    ) {
        Minecraft mc = client();
        if (!enabled("KillAura")
                || !mc.hasSingleplayerServer()
                || mc.player == null) {
            return;
        }

        KillAuraModule focus = NexusClient.KILLAURA;
        var target = focus.getLastTarget();
        if (!focus.isTargetHud() || target == null) {
            return;
        }

        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        int panelWidth = Math.min(226, Math.max(176, width - 16));
        int x = (width - panelWidth) / 2;
        int y = Math.max(8, height - 67);
        int accent = 0xFF35E69A;

        NexusUi.roundedFill(graphics, x, y, panelWidth, 56, 9, 0xDD101A1D);
        NexusUi.roundedFill(graphics, x, y, panelWidth, 2, 1, accent);
        graphics.text(mc.font, "KILLAURA  •  LOCAL",
                x + 9, y + 7, accent, true);

        String name = target.getDisplayName().getString();
        if (mc.font.width(name) > panelWidth - 18) {
            while (!name.isEmpty() && mc.font.width(name + "…") > panelWidth - 18) {
                name = name.substring(0, name.length() - 1);
            }
            name += "…";
        }
        graphics.text(mc.font, name, x + 9, y + 20, TEXT, true);
        graphics.text(mc.font,
                String.format(Locale.ROOT, "DIST %.1fm   ANGLE %.1f°",
                        focus.getLastTargetDistance(), focus.getLastTargetAngle()),
                x + 9, y + 33, MUTED, false);
        graphics.text(mc.font,
                String.format(Locale.ROOT, "ΔYAW %+.1f°   ΔPITCH %+.1f°",
                        focus.getYawDelta(), focus.getPitchDelta()),
                x + 9, y + 45, MUTED, false);
    }
}
