package dev.nexus.client.qol;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class AutoToolModule {
    public void tick(Minecraft mc, boolean enabled) {
        if (!enabled || mc.player == null || !mc.hasSingleplayerServer()
                || !mc.options.keyAttack.isDown()
                || !(mc.hitResult instanceof BlockHitResult hit)) return;

        BlockState state = mc.level.getBlockState(hit.getBlockPos());
        int bestSlot = mc.player.getInventory().getSelectedSlot();
        float bestSpeed = -1.0F;

        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = mc.player.getInventory().getItem(slot);
            float speed = stack.isEmpty() ? 1.0F : stack.getDestroySpeed(state);
            if (speed > bestSpeed) {
                bestSpeed = speed;
                bestSlot = slot;
            }
        }
        mc.player.getInventory().setSelectedSlot(bestSlot);
    }
}
