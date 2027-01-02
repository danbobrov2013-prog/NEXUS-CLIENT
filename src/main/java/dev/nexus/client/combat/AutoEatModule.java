package dev.nexus.client.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;

public class AutoEatModule {
    private boolean enabled = false;
    private int hungerThreshold = 14;
    private long eatingStartMs = 0L;
    private boolean eating = false;

    public void onTick(Minecraft mc, float dt) {
        if (!enabled || mc == null || mc.player == null || mc.gameMode == null) return;
        if (mc.screen != null) return;

        Player p = mc.player;
        FoodData food = p.getFoodData();

        if (food.getFoodLevel() > hungerThreshold) {
            eating = false;
            return;
        }

        int foodSlot = findFoodSlot(p);
        if (foodSlot < 0) return;

        // В 26.1.2 selectedSlot приватный — используем сеттер
        if (p.getInventory().getSelectedSlot() != foodSlot) {
            p.getInventory().setSelectedSlot(foodSlot);
        }

        long now = System.currentTimeMillis();
        if (!eating) {
            eating = true;
            eatingStartMs = now;
        }

        // держим useItem на 1.6 сек
        if (now - eatingStartMs < 1600) {
            mc.gameMode.useItem(p, InteractionHand.MAIN_HAND);
        } else {
            eating = false;
        }
    }

    private int findFoodSlot(Player p) {
        // сначала хотбар
        for (int i = 0; i < 9; i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (!s.isEmpty() && s.has(DataComponents.FOOD)) return i;
        }
        // потом инвентарь
        for (int i = 9; i < 36; i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (!s.isEmpty() && s.has(DataComponents.FOOD)) return i;
        }
        return -1;
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean v) { this.enabled = v; if (!v) eating = false; }
    public void toggle() { setEnabled(!enabled); }
    public int getHungerThreshold() { return hungerThreshold; }
    public void setHungerThreshold(int v) { this.hungerThreshold = Math.max(1, Math.min(20, v)); }
}
