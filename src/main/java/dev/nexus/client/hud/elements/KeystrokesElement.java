package dev.nexus.client.hud.elements;

import dev.nexus.client.hud.AbstractHudElement;
import dev.nexus.client.hud.HudRenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class KeystrokesElement extends AbstractHudElement {
    private static final int SIZE = 20;
    private static final int STEP = 23;

    public KeystrokesElement(int x, int y) { super("keystrokes", "Keystrokes", false, x, y); }
    @Override public int getWidth(Minecraft mc) { return STEP * 4 - 3; }
    @Override public int getHeight(Minecraft mc) { return STEP * 3 - 3; }

    private void drawKey(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                         String label, boolean pressed, float opacity) {
        HudRenderUtil.fill(gfx, x, y, SIZE, SIZE,
                pressed ? 0xD535E69A : 0xC91A2529, opacity);
        HudRenderUtil.fill(gfx, x, y, SIZE, 1,
                pressed ? 0xFF35E69A : 0xFF46514F, opacity);
        int textX = x + (SIZE - HudRenderUtil.width(mc, label)) / 2;
        HudRenderUtil.text(gfx, mc, label, textX, y + 6, 0xFFF1F7F4, opacity);
    }

    @Override
    public void render(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                       float scale, float opacity) {
        if (mc.options == null) return;
        drawKey(gfx, mc, x + STEP, y, "W", mc.options.keyUp.isDown(), opacity);
        drawKey(gfx, mc, x, y + STEP, "A", mc.options.keyLeft.isDown(), opacity);
        drawKey(gfx, mc, x + STEP, y + STEP, "S", mc.options.keyDown.isDown(), opacity);
        drawKey(gfx, mc, x + STEP * 2, y + STEP, "D", mc.options.keyRight.isDown(), opacity);
        drawKey(gfx, mc, x, y + STEP * 2, "SP", mc.options.keyJump.isDown(), opacity);
        drawKey(gfx, mc, x + STEP, y + STEP * 2, "SH", mc.options.keyShift.isDown(), opacity);
        drawKey(gfx, mc, x + STEP * 2, y + STEP * 2, "L", mc.options.keyAttack.isDown(), opacity);
        drawKey(gfx, mc, x + STEP * 3, y + STEP * 2, "R", mc.options.keyUse.isDown(), opacity);
    }
}
