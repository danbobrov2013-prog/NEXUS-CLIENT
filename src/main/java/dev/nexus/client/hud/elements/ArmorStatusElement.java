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
    private final float[] durability = new float[5];

    public ArmorStatusElement(int x, int y) { super("armor", "Armor Status", false, x, y); }
    @Override public int getWidth(Minecraft mc) { return 5 * 34 - 4; }
    @Override public int getHeight(Minecraft mc) { return 24; }

    @Override public void update(Minecraft mc) {
        if (mc.player == null) {
            java.util.Arrays.fill(durability, 0.0F);
            return;
        }
        for (int i = 0; i < SLOTS.length; i++) {
            durability[i] = ratio(mc.player.getItemBySlot(SLOTS[i]));
        }
        durability[4] = ratio(mc.player.getMainHandItem());
    }

    private float ratio(ItemStack stack) {
        if (stack.isEmpty() || !stack.isDamageableItem()) return 0.0F;
        return (float) Math.max(0, stack.getMaxDamage() - stack.getDamageValue())
                / Math.max(1, stack.getMaxDamage());
    }

    private void drawSlot(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                          String label, float ratio, float opacity) {
        HudRenderUtil.fill(gfx, x, y, 30, 20, 0xCC111A1E, opacity);
        HudRenderUtil.text(gfx, mc, label, x + 3, y + 2, 0xFF4C9FFF, opacity);
        HudRenderUtil.fill(gfx, x + 2, y + 15, 26, 3, 0xFF303B40, opacity);
        int color = ratio > 0.5F ? 0xFF35E69A : ratio > 0.2F ? 0xFFFFB84D : 0xFFFF6E82;
        HudRenderUtil.fill(gfx, x + 2, y + 15, Math.round(26 * ratio), 3, color, opacity);
    }

    @Override public void render(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                                 float scale, float opacity) {
        for (int i = 0; i < SLOTS.length; i++) {
            drawSlot(gfx, mc, x + i * 34, y, LABELS[i], durability[i], opacity);
        }
        drawSlot(gfx, mc, x + 4 * 34, y, "T", durability[4], opacity);
    }
}
