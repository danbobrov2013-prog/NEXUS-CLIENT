package dev.nexus.client.hud.elements;

import dev.nexus.client.hud.AbstractHudElement;
import dev.nexus.client.hud.HudRenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class ItemCounterElement extends AbstractHudElement {
    public ItemCounterElement(int x, int y) { super("items", "Item Counter", false, x, y); }
    @Override public int getWidth(Minecraft mc) { return 150; }
    @Override public int getHeight(Minecraft mc) { return 10; }

    @Override
    public void render(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                       float scale, float opacity) {
        if (mc.player == null) return;
        int arrows = 0;
        int food = 0;
        int totems = 0;
        for (ItemStack stack : mc.player.getInventory().getNonEquipmentItems()) {
            if (stack.isEmpty()) continue;
            if (stack.is(Items.ARROW) || stack.is(Items.SPECTRAL_ARROW)
                    || stack.is(Items.TIPPED_ARROW)) arrows += stack.getCount();
            if (stack.get(DataComponents.FOOD) != null) food += stack.getCount();
            if (stack.is(Items.TOTEM_OF_UNDYING)) totems += stack.getCount();
        }
        String value = "AR " + arrows + "  FOOD " + food + "  TOTEM " + totems;
        HudRenderUtil.text(gfx, mc, value, x, y, 0xFFF1F7F4, opacity);
    }
}
