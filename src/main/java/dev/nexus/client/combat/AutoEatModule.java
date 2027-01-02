package dev.nexus.client.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Automatically consumes food from the hotbar in an integrated singleplayer world.
 * The original selected slot is restored when eating finishes or the module stops.
 */
public final class AutoEatModule {
    private boolean enabled;
    private int hungerThreshold = 14;

    private boolean eating;
    private int previousSlot = -1;
    private int foodSlot = -1;
    private long nextUseAttemptMs;

    public void onTick(Minecraft mc, float deltaTimeSec) {
        if (!enabled || mc == null || mc.player == null || mc.gameMode == null
                || mc.screen != null || !mc.hasSingleplayerServer()) {
            stopEating(mc);
            return;
        }

        Player player = mc.player;
        FoodData food = player.getFoodData();

        if (food.getFoodLevel() > hungerThreshold || player.isSpectator()
                || player.isPassenger() || player.getAbilities().instabuild) {
            stopEating(mc);
            return;
        }

        if (player.isUsingItem() && !eating) {
            // Never take over a manually active item-use action.
            return;
        }

        if (!eating) {
            int slot = findHotbarFood(player);
            if (slot < 0) return;

            previousSlot = player.getInventory().getSelectedSlot();
            foodSlot = slot;
            eating = true;
            player.getInventory().setSelectedSlot(foodSlot);
            nextUseAttemptMs = 0L;
        }

        if (foodSlot < 0 || foodSlot > 8) {
            stopEating(mc);
            return;
        }

        ItemStack held = player.getMainHandItem();
        if (held.isEmpty() || !held.has(DataComponents.FOOD)) {
            stopEating(mc);
            return;
        }

        long now = System.currentTimeMillis();
        if (!player.isUsingItem() && now >= nextUseAttemptMs) {
            mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
            nextUseAttemptMs = now + 250L;
        }
    }

    private int findHotbarFood(Player player) {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!stack.isEmpty() && stack.has(DataComponents.FOOD)) {
                return slot;
            }
        }
        return -1;
    }

    private void stopEating(Minecraft mc) {
        if (eating && mc != null && mc.player != null
                && foodSlot >= 0
                && mc.player.getInventory().getSelectedSlot() == foodSlot
                && previousSlot >= 0 && previousSlot < 9) {
            mc.player.getInventory().setSelectedSlot(previousSlot);
        }
        eating = false;
        previousSlot = -1;
        foodSlot = -1;
        nextUseAttemptMs = 0L;
    }

    public boolean isEnabled() { return enabled; }

    public void setEnabled(boolean value) {
        enabled = value;
        if (!value) stopEating(Minecraft.getInstance());
    }

    public void onDisable() {
        enabled = false;
        stopEating(Minecraft.getInstance());
    }

    public void toggle() { setEnabled(!enabled); }

    public int getHungerThreshold() { return hungerThreshold; }

    public void setHungerThreshold(int value) {
        hungerThreshold = Math.max(1, Math.min(19, value));
        saveSettings();
    }

    public void loadSettings() {
        Path path = settingsPath();
        if (!Files.isRegularFile(path)) return;
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
            try {
                hungerThreshold = Math.max(1, Math.min(19,
                        Integer.parseInt(properties.getProperty("hungerThreshold", "14"))));
            } catch (NumberFormatException ignored) {
                hungerThreshold = 14;
            }
        } catch (IOException exception) {
            System.err.println("[NEXUS] Could not load Auto Eat settings: "
                    + exception.getMessage());
        }
    }

    public void saveSettings() {
        Properties properties = new Properties();
        properties.setProperty("hungerThreshold", Integer.toString(hungerThreshold));
        Path path = settingsPath();
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream output = Files.newOutputStream(path)) {
                properties.store(output, "NEXUS Auto Eat settings");
            }
        } catch (IOException exception) {
            System.err.println("[NEXUS] Could not save Auto Eat settings: "
                    + exception.getMessage());
        }
    }

    public void resetSettings() {
        hungerThreshold = 14;
        saveSettings();
    }

    private Path settingsPath() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config").resolve("nexus-auto-eat.properties");
    }
}
