package dev.nexus.client.hud.elements;

import dev.nexus.client.hud.AbstractHudElement;
import dev.nexus.client.hud.HudRenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

public final class ArmorStatusElement extends AbstractHudElement {
    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final String[] LABELS = {"H", "C", "L", "B"};

    public ArmorStatusElement(int x, int y) { super("armor", "Armor Status", false, x, y); }
    @Override public int getWidth(Minecraft mc) { return 5 * 34 - 4; }
    @Override public int getHeight(Minecraft mc) { return 24; }

    private void drawSlot(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                          String label, ItemStack stack, float opacity) {
        HudRenderUtil.fill(gfx, x, y, 30, 20, 0xCC111A1E, opacity);
        HudRenderUtil.text(gfx, mc, label, x + 3, y + 2, 0xFF4C9FFF, opacity);
        float ratio = stack.isEmpty() || !stack.isDamageableItem()
                ? 0.0F
                : (float) Math.max(0, stack.getMaxDamage() - stack.getDamageValue())
                / Math.max(1, stack.getMaxDamage());
        HudRenderUtil.fill(gfx, x + 2, y + 15, 26, 3, 0xFF303B40, opacity);
        int color = ratio > 0.5F ? 0xFF35E69A : ratio > 0.2F ? 0xFFFFB84D : 0xFFFF6E82;
        HudRenderUtil.fill(gfx, x + 2, y + 15, Math.round(26 * ratio), 3, color, opacity);
    }

    @Override
    public void render(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                       float scale, float opacity) {
        if (mc.player == null) return;
        for (int i = 0; i < SLOTS.length; i++) {
            drawSlot(gfx, mc, x + i * 34, y, LABELS[i],
                    mc.player.getItemBySlot(SLOTS[i]), opacity);
        }
        ItemStack mainHand = mc.player.getMainHandItem();
        drawSlot(gfx, mc, x + 4 * 34, y, "T", mainHand, opacity);
    }
}
