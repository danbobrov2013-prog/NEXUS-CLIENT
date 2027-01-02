package dev.nexus.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class HudEditor extends Screen {
    private final Screen parent;
    private HudElement selected;
    private boolean dragging;
    private int dragOffsetX;
    private int dragOffsetY;
    private boolean showGrid = true;

    public HudEditor(Screen parent) {
        super(Component.literal("NEXUS HUD EDITOR"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        clearWidgets();
        int footerY = Math.max(0, height - 40);
        int gap = 6;
        int leftW = Math.max(100, Math.min(142, width / 3));
        int middleW = Math.max(70, Math.min(94, width / 4));
        int rightW = Math.max(58, Math.min(76, width / 5));

        addRenderableWidget(Button.builder(Component.literal("RESET POSITIONS"), b -> {
            HudManager.INSTANCE.resetPositions();
            HudManager.INSTANCE.save();
        }).bounds(8, footerY, leftW, 32).build());

        addRenderableWidget(Button.builder(Component.literal(showGrid ? "GRID ON" : "GRID OFF"), b -> {
            showGrid = !showGrid;
            init();
        }).bounds(8 + leftW + gap, footerY, middleW, 32).build());

        addRenderableWidget(Button.builder(Component.literal("SAVE"), b -> {
            HudManager.INSTANCE.save();
        }).bounds(Math.max(8, width - rightW * 2 - gap - 8), footerY, rightW, 32).build());

        addRenderableWidget(Button.builder(Component.literal("CLOSE"), b ->
                Minecraft.getInstance().setScreen(parent))
                .bounds(Math.max(8, width - rightW - 8), footerY, rightW, 32).build());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_1) {
            int mx = (int) event.x();
            int my = (int) event.y();
            for (HudElement element : HudManager.INSTANCE.getAll()) {
                if (!element.isEnabled()) continue;
                int w = Math.max(12, Math.round(element.getWidth(Minecraft.getInstance()) * element.getScale()));
                int h = Math.max(12, Math.round(element.getHeight(Minecraft.getInstance()) * element.getScale()));
                if (mx >= element.getX() - 3 && mx <= element.getX() + w + 3
                        && my >= element.getY() - 3 && my <= element.getY() + h + 3) {
                    selected = element;
                    dragging = true;
                    dragOffsetX = mx - element.getX();
                    dragOffsetY = my - element.getY();
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging && selected != null && event.button() == GLFW.GLFW_MOUSE_BUTTON_1) {
            selected.setX((int) event.x() - dragOffsetX);
            selected.setY((int) event.y() - dragOffsetY);
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_1) {
            dragging = false;
            selected = null;
        }
        return super.mouseReleased(event);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor gfx, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(gfx, mouseX, mouseY, partialTick);
        gfx.fill(0, 0, width, height, 0x88050A0D);
        if (showGrid) {
            for (int x = 0; x < width; x += 16) gfx.fill(x, 0, x + 1, height, 0x182FCB83);
            for (int y = 0; y < height; y += 16) gfx.fill(0, y, width, y + 1, 0x182FCB83);
        }
        gfx.fill(0, 0, width, 20, 0xD50A0E12);
        gfx.text(font, "NEXUS HUD EDITOR  •  DRAG ELEMENTS TO MOVE",
                10, 7, 0xFF35E69A, true);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gfx, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(gfx, mouseX, mouseY, partialTick);
        HudManager.INSTANCE.renderAll(gfx, Minecraft.getInstance());

        for (HudElement element : HudManager.INSTANCE.getAll()) {
            if (!element.isEnabled()) continue;
            int w = Math.max(12, Math.round(element.getWidth(Minecraft.getInstance()) * element.getScale()));
            int h = Math.max(12, Math.round(element.getHeight(Minecraft.getInstance()) * element.getScale()));
            int x = element.getX();
            int y = element.getY();
            int color = element == selected ? 0xFFFFFF55 : 0x99FFFFFF;
            gfx.fill(x - 2, y - 2, x + w + 2, y - 1, color);
            gfx.fill(x - 2, y + h + 1, x + w + 2, y + h + 2, color);
            gfx.fill(x - 2, y - 2, x - 1, y + h + 2, color);
            gfx.fill(x + w + 1, y - 2, x + w + 2, y + h + 2, color);
            gfx.text(font, element.getDisplayName(), x, Math.max(22, y - 13), 0xFFFFFF55, true);
        }
    }

    @Override public boolean isPauseScreen() { return false; }
}
