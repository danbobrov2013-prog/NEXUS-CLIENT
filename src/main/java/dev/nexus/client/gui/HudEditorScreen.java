package dev.nexus.client.gui;

import dev.nexus.client.combat.TargetInspectorModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Drag-and-drop editor for the NEXUS Target HUD.
 */
public final class HudEditorScreen extends Screen {
    private static final int BACKGROUND = 0xB9000000;
    private static final int PANEL = 0xF0181B27;
    private static final int ACCENT = 0xFF8B6CFF;
    private static final int TEXT = 0xFFF2F3FA;
    private static final int MUTED = 0xFFADB5C8;

    private final TargetInspectorModule hud;
    private final Runnable onBack;
    private boolean dragging;
    private double dragOffsetX;
    private double dragOffsetY;

    public HudEditorScreen(TargetInspectorModule hud, Runnable onBack) {
        super(Component.literal("NEXUS HUD EDITOR"));
        this.hud = hud;
        this.onBack = onBack;
    }

    @Override
    protected void init() {
        int centerX = width / 2;
        int bottom = height - 34;

        addRenderableWidget(Button.builder(Component.literal("SCALE -"), button -> {
            hud.setScale(hud.getScale() - 0.05F);
            rebuildEditorWidgets();
        }).bounds(centerX - 190, bottom, 76, 20).build());

        addRenderableWidget(Button.builder(Component.literal("SCALE +"), button -> {
            hud.setScale(hud.getScale() + 0.05F);
            rebuildEditorWidgets();
        }).bounds(centerX - 104, bottom, 76, 20).build());

        addRenderableWidget(Button.builder(Component.literal("RESET"), button -> {
            hud.resetSettings();
            rebuildEditorWidgets();
        }).bounds(centerX - 18, bottom, 64, 20).build());

        addRenderableWidget(Button.builder(Component.literal("SAVE"), button -> {
            hud.saveSettings();
        }).bounds(centerX + 56, bottom, 64, 20).build());

        addRenderableWidget(Button.builder(Component.literal("BACK"), button -> onBack.run())
                .bounds(centerX + 130, bottom, 64, 20).build());
    }

    private void rebuildEditorWidgets() {
        clearWidgets();
        init();
    }

    private int previewX() {
        return hud.getHudX(width);
    }

    private int previewY() {
        return hud.getHudY(height);
    }

    private boolean isOverPreview(double mouseX, double mouseY) {
        int x = previewX();
        int y = previewY();
        return mouseX >= x && mouseX <= x + hud.getHudWidth()
                && mouseY >= y && mouseY <= y + hud.getHudHeight();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && isOverPreview(mouseX, mouseY)) {
            dragging = true;
            dragOffsetX = mouseX - previewX();
            dragOffsetY = mouseY - previewY();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(
            double mouseX,
            double mouseY,
            int button,
            double dragX,
            double dragY
    ) {
        if (dragging && button == 0) {
            hud.setHudPosition(
                    (float) (mouseX - dragOffsetX),
                    (float) (mouseY - dragOffsetY),
                    width,
                    height
            );
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && dragging) {
            dragging = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void extractBackground(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, BACKGROUND);
        graphics.fill(12, 12, width - 12, 76, PANEL);
        graphics.fill(12, 12, width - 12, 14, ACCENT);
    }

    @Override
    public void extractRenderState(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        graphics.text(font, "NEXUS HUD EDITOR", 24, 26, TEXT, false);
        graphics.text(font, "Drag the preview to move it. Use SCALE +/- to resize the panel.",
                24, 45, MUTED, false);
        graphics.text(font,
                String.format(java.util.Locale.ROOT, "SCALE %.2f  |  POSITION %d, %d",
                        hud.getScale(), previewX(), previewY()),
                24, 60, MUTED, false);

        hud.renderEditorPreview(graphics, previewX(), previewY());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
