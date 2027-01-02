package dev.nexus.client.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;

public class AutoArmorModule {
    private boolean enabled = false;
    private long lastSwapMs = 0L;
    private static final long SWAP_COOLDOWN = 250L;

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    public void onTick(Minecraft mc, float dt) {
        if (!enabled || mc == null || mc.player == null || mc.gameMode == null) return;
        if (mc.screen != null) return;

        long now = System.currentTimeMillis();
        if (now - lastSwapMs < SWAP_COOLDOWN) return;

        Player p = mc.player;
        int containerId = p.containerMenu.containerId;

        for (EquipmentSlot slot : ARMOR_SLOTS) {
            // если слот уже занят — пропускаем (v1: только пустые слоты)
            if (!p.getItemBySlot(slot).isEmpty()) continue;

            int invSlot = findArmorForSlot(p, slot);
            if (invSlot < 0) continue;

            // QUICK_MOVE shift-кликает и автоматически кладёт в подходящий слот
            mc.gameMode.handleInventoryMouseClick(containerId, invSlot, 0, ClickType.QUICK_MOVE, p);
            lastSwapMs = now;
            return;
        }
    }

    private int findArmorForSlot(Player p, EquipmentSlot slot) {
        for (int i = 0; i < 36; i++) {
            ItemStack stack = p.getInventory().getItem(i);
            if (stack.isEmpty()) continue;
            if (isArmorForSlot(stack, slot)) return i;
        }
        return -1;
    }

    private boolean isArmorForSlot(ItemStack stack, EquipmentSlot slot) {
        // ArmorItem удалён в 26.1.2 — проверяем по тегам предметов
        return switch (slot) {
            case HEAD -> stack.is(ItemTags.HEAD_ARMOR);
            case CHEST -> stack.is(ItemTags.CHEST_ARMOR);
            case LEGS -> stack.is(ItemTags.LEG_ARMOR);
            case FEET -> stack.is(ItemTags.FOOT_ARMOR);
            default -> false;
        };
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean v) { this.enabled = v; }
    public void toggle() { setEnabled(!enabled); }
}
