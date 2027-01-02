package dev.nexus.client.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class AutoTotemModule {
    private boolean enabled = false;
    private int hpThreshold = 10;
    private long lastSwapMs = 0L;
    private static final long SWAP_COOLDOWN = 200L;

    public void onTick(Minecraft mc, float dt) {
        if (!enabled || mc == null || mc.player == null || mc.gameMode == null) return;
        if (mc.screen != null) return;

        long now = System.currentTimeMillis();
        if (now - lastSwapMs < SWAP_COOLDOWN) return;

        Player p = mc.player;
        ItemStack offhand = p.getOffhandItem();
        if (offhand.is(Items.TOTEM_OF_UNDYING)) return;
        if (p.getHealth() > hpThreshold) return;

        int slot = findTotemSlot(p);
        if (slot < 0) return;

        int containerId = p.containerMenu.containerId;
        mc.gameMode.handleInventoryMouseClick(containerId, slot, 40, ClickType.SWAP, p);
        lastSwapMs = now;
    }

    private int findTotemSlot(Player p) {
        // 0-8 hotbar, 9-35 main inventory
        for (int i = 0; i < 36; i++) {
            if (p.getInventory().getItem(i).is(Items.TOTEM_OF_UNDYING)) return i;
        }
        return -1;
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean v) { this.enabled = v; }
    public void toggle() { setEnabled(!enabled); }
    public int getHpThreshold() { return hpThreshold; }
    public void setHpThreshold(int v) { this.hpThreshold = Math.max(1, Math.min(20, v)); }
}
