package dev.nexus.client.hud;

import dev.nexus.client.util.CrashGuard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Touch-friendly layout editor for registered HUD elements. */
public final class HudEditor extends Screen {
    private static final int GRID = 8;
    private final Screen parent;
    private HudElement selected;
    private boolean dragging;
    private boolean opacityDragging;
    private int dragOffsetX;
    private int dragOffsetY;
    private boolean snapToGrid = true;
    private boolean showGrid = true;

    public HudEditor(Screen parent) {
        super(Component.literal("NEXUS HUD EDITOR"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        clearWidgets();
        int footerY = Math.max(24, height - 68);
        int gap = 4;
        int columns = 4;
        int buttonWidth = Math.max(28, (width - 16 - gap * (columns - 1)) / columns);
        String[] labels = {
                "RESET ALL", snapToGrid ? "SNAP ON" : "SNAP OFF",
                "SCALE -", "SCALE +", "RESET ITEM", "SAVE", "CLOSE"
        };
        Runnable[] actions = {
                () -> { HudManager.INSTANCE.resetPositions(); HudManager.INSTANCE.save(); },
                () -> { snapToGrid = !snapToGrid; init(); },
                () -> changeScale(-0.1F),
                () -> changeScale(0.1F),
                this::resetSelected,
                HudManager.INSTANCE::save,
                () -> Minecraft.getInstance().setScreen(parent)
        };

        for (int i = 0; i < labels.length; i++) {
            int row = i / columns;
            int col = i % columns;
            int x = 8 + col * (buttonWidth + gap);
            int y = footerY + row * 32;
            int w = Math.min(buttonWidth, Math.max(1, width - x - 8));
            final int index = i;
            addRenderableWidget(Button.builder(Component.literal(labels[index]), b -> actions[index].run())
                    .bounds(x, y, w, 28).build());
        }
    }

    private void changeScale(float delta) {
        if (selected == null) return;
        selected.setScale(selected.getScale() + delta);
        HudManager.INSTANCE.save();
    }

    private void resetSelected() {
        if (selected == null) return;
        HudManager.INSTANCE.resetElement(selected.getId());
        HudManager.INSTANCE.save();
    }

    private int footerTop() { return Math.max(24, height - 68); }
    private int sliderLeft() { return 16; }
    private int sliderRight() { return Math.max(sliderLeft() + 1, width - 16); }
    private int sliderY() { return footerTop() - 12; }

    private void updateOpacity(double mouseX) {
        if (selected == null) return;
        double t = Math.max(0.0, Math.min(1.0,
                (mouseX - sliderLeft()) / (double) (sliderRight() - sliderLeft())));
        selected.setOpacity((float) (0.2 + t * 0.8));
        HudManager.INSTANCE.save();
    }

    private int snapped(int value) {
        return snapToGrid ? Math.round(value / (float) GRID) * GRID : value;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_1
                && Math.abs(event.y() - sliderY()) <= 7
                && event.x() >= sliderLeft() && event.x() <= sliderRight()) {
            opacityDragging = true;
            updateOpacity(event.x());
            return true;
        }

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
        if (opacityDragging && event.button() == GLFW.GLFW_MOUSE_BUTTON_1) {
            updateOpacity(event.x());
            return true;
        }
        if (dragging && selected != null && event.button() == GLFW.GLFW_MOUSE_BUTTON_1) {
            selected.setX(snapped((int) event.x() - dragOffsetX));
            selected.setY(snapped((int) event.y() - dragOffsetY));
            HudManager.INSTANCE.save();
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_1) {
            dragging = false;
            opacityDragging = false;
        }
        return super.mouseReleased(event);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor gfx, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(gfx, mouseX, mouseY, partialTick);
        CrashGuard.run("HUD Editor background", () -> {
            gfx.fill(0, 0, width, height, 0x88050A0D);
            if (showGrid) {
                for (int x = 0; x < width; x += GRID) gfx.fill(x, 0, x + 1, height, 0x182FCB83);
                for (int y = 0; y < height; y += GRID) gfx.fill(0, y, width, y + 1, 0x182FCB83);
            }
            gfx.fill(0, 0, width, 20, 0xD50A0E12);
            gfx.text(font, "NEXUS HUD EDITOR  •  DRAG TO MOVE", 10, 7, 0xFF35E69A, true);
            drawOpacitySlider(gfx);
        });
    }

    private void drawOpacitySlider(GuiGraphicsExtractor gfx) {
        int y = sliderY();
        gfx.fill(sliderLeft(), y, sliderRight(), y + 4, 0xFF34443F);
        if (selected != null) {
            int handle = sliderLeft() + Math.round((sliderRight() - sliderLeft())
                    * (selected.getOpacity() - 0.2F) / 0.8F);
            gfx.fill(sliderLeft(), y, handle, y + 4, 0xFF35E69A);
            gfx.fill(handle - 2, y - 3, handle + 3, y + 7, 0xFFFFE45C);
            gfx.text(font, String.format(java.util.Locale.ROOT, "OPACITY %.0f%%",
                    selected.getOpacity() * 100.0F), sliderLeft(), y - 12, 0xFFEAF5EF, true);
        } else {
            gfx.text(font, "SELECT ELEMENT • OPACITY", sliderLeft(), y - 12, 0xFFADB5C8, false);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gfx, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(gfx, mouseX, mouseY, partialTick);
        CrashGuard.run("HUD Editor render", () -> {
            Minecraft mc = Minecraft.getInstance();
            HudManager.INSTANCE.renderAll(gfx, mc);
            for (HudElement element : HudManager.INSTANCE.getAll()) {
                if (!element.isEnabled()) continue;
                int w = Math.max(12, Math.round(element.getWidth(mc) * element.getScale()));
                int h = Math.max(12, Math.round(element.getHeight(mc) * element.getScale()));
                int x = element.getX();
                int y = element.getY();
                int color = element == selected ? 0xFFFFE45C : 0x99FFFFFF;
                gfx.fill(x - 2, y - 2, x + w + 2, y - 1, color);
                gfx.fill(x - 2, y + h + 1, x + w + 2, y + h + 2, color);
                gfx.fill(x - 2, y - 2, x - 1, y + h + 2, color);
                gfx.fill(x + w + 1, y - 2, x + w + 2, y + h + 2, color);
            }
            if (selected != null) {
                gfx.text(font, selected.getDisplayName(),
                        selected.getX(), Math.max(22, selected.getY() - 13), 0xFFFFE45C, true);
                gfx.text(font, String.format(java.util.Locale.ROOT,
                        "SELECTED: %s  SCALE %.2f  OPACITY %.0f%%",
                        selected.getDisplayName(), selected.getScale(), selected.getOpacity() * 100.0F),
                        10, 28, 0xFFFFE45C, true);
            }
        });
    }

    @Override public boolean isPauseScreen() { return false; }
}