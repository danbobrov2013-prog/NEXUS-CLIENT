package dev.nexus.client.gui;

import dev.nexus.client.combat.TargetInspectorModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * Drag-and-drop editor for the NEXUS Target HUD.
 */
public final class HudEditorScreen extends Screen {
    private static final int BACKGROUND = 0xB9000000;
    private static final int PANEL = 0xF012191D;
    private static final int ACCENT = 0xFF35E69A;
    private static final int TEXT = 0xFFF2F3FA;
    private static final int MUTED = 0xFFADB5C8;

    private final TargetInspectorModule hud;
    private final Runnable onBack;
    private boolean dragging;
    private boolean snapToGrid = true;
    private double dragOffsetX;
    private double dragOffsetY;

    public HudEditorScreen(TargetInspectorModule hud, Runnable onBack) {
        super(Component.literal("NEXUS HUD EDITOR"));
        this.hud = hud;
        this.onBack = onBack;
    }

    @Override
    protected void init() {
        int left = Math.max(4, (width - 388) / 2);
        int bottom = height - 40;
        int gap = 4;
        int x = left;

        addRenderableWidget(Button.builder(Component.literal("SCALE -"), button -> {
            hud.setScale(hud.getScale() - 0.05F);
            rebuildEditorWidgets();
        }).bounds(x, bottom, 58, 32).build());
        x += 62;

        addRenderableWidget(Button.builder(Component.literal("SCALE +"), button -> {
            hud.setScale(hud.getScale() + 0.05F);
            rebuildEditorWidgets();
        }).bounds(x, bottom, 58, 32).build());
        x += 62;

        addRenderableWidget(Button.builder(Component.literal("RESET"), button -> {
            hud.resetSettings();
            rebuildEditorWidgets();
        }).bounds(x, bottom, 58, 32).build());
        x += 62;

        addRenderableWidget(Button.builder(Component.literal(snapToGrid ? "SNAP 16: ON" : "SNAP 16: OFF"), button -> {
            snapToGrid = !snapToGrid;
            rebuildEditorWidgets();
        }).bounds(x, bottom, 76, 32).build());
        x += 80;

        addRenderableWidget(Button.builder(Component.literal("SAVE"), button -> {
            hud.saveSettings();
        }).bounds(x, bottom, 58, 32).build());
        x += 62;

        addRenderableWidget(Button.builder(Component.literal("BACK"), button -> onBack.run())
                .bounds(x, bottom, 58, 32).build());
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
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT
                && isOverPreview(event.x(), event.y())) {
            dragging = true;
            dragOffsetX = event.x() - previewX();
            dragOffsetY = event.y() - previewY();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (dragging && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            float nextX = (float) (event.x() - dragOffsetX);
            float nextY = (float) (event.y() - dragOffsetY);
            if (snapToGrid) {
                nextX = Math.round(nextX / 16.0F) * 16.0F;
                nextY = Math.round(nextY / 16.0F) * 16.0F;
            }
            hud.setHudPosition(nextX, nextY, width, height);
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && dragging) {
            dragging = false;
            return true;
        }
        return super.mouseReleased(event);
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
        graphics.text(font, "Drag the preview to move it. SNAP 16 toggles 16 px grid alignment.",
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
