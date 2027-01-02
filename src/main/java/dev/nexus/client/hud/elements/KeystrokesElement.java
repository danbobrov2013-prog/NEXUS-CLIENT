package dev.nexus.client.hud.elements;

import dev.nexus.client.hud.AbstractHudElement;
import dev.nexus.client.hud.HudRenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class KeystrokesElement extends AbstractHudElement {
    private static final int SIZE = 20;
    private static final int STEP = 23;
    private final boolean[] pressed = new boolean[8];

    public KeystrokesElement(int x, int y) { super("keystrokes", "Keystrokes", false, x, y); }
    @Override public int getWidth(Minecraft mc) { return STEP * 4 - 3; }
    @Override public int getHeight(Minecraft mc) { return STEP * 3 - 3; }
    @Override public void update(Minecraft mc) {
        if (mc.options == null) return;
        pressed[0] = mc.options.keyUp.isDown();
        pressed[1] = mc.options.keyLeft.isDown();
        pressed[2] = mc.options.keyDown.isDown();
        pressed[3] = mc.options.keyRight.isDown();
        pressed[4] = mc.options.keyJump.isDown();
        pressed[5] = mc.options.keyShift.isDown();
        pressed[6] = mc.options.keyAttack.isDown();
        pressed[7] = mc.options.keyUse.isDown();
    }

    private void drawKey(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                         String label, boolean active, float opacity) {
        HudRenderUtil.fill(gfx, x, y, SIZE, SIZE, active ? 0xD535E69A : 0xC91A2529, opacity);
        HudRenderUtil.fill(gfx, x, y, SIZE, 1, active ? 0xFF35E69A : 0xFF46514F, opacity);
        int textX = x + (SIZE - HudRenderUtil.width(mc, label)) / 2;
        HudRenderUtil.text(gfx, mc, label, textX, y + 6, 0xFFF1F7F4, opacity);
    }

    @Override public void render(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                                 float scale, float opacity) {
        drawKey(gfx, mc, x + STEP, y, "W", pressed[0], opacity);
        drawKey(gfx, mc, x, y + STEP, "A", pressed[1], opacity);
        drawKey(gfx, mc, x + STEP, y + STEP, "S", pressed[2], opacity);
        drawKey(gfx, mc, x + STEP * 2, y + STEP, "D", pressed[3], opacity);
        drawKey(gfx, mc, x, y + STEP * 2, "SP", pressed[4], opacity);
        drawKey(gfx, mc, x + STEP, y + STEP * 2, "SH", pressed[5], opacity);
        drawKey(gfx, mc, x + STEP * 2, y + STEP * 2, "L", pressed[6], opacity);
        drawKey(gfx, mc, x + STEP * 3, y + STEP * 2, "R", pressed[7], opacity);
    }
}
