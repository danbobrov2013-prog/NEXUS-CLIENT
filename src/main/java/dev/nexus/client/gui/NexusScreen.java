package dev.nexus.client.gui;

import dev.nexus.client.module.Module;
import dev.nexus.client.module.ModuleCategory;
import dev.nexus.client.module.ModuleManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class NexusScreen extends Screen {
    private static final int PANEL = 0xF0181B27;
    private static final int PANEL_LIGHT = 0xFF202638;
    private static final int ACCENT = 0xFF8B6CFF;
    private static final int TEXT = 0xFFF2F3FA;
    private static final int MUTED = 0xFF9AA3B7;

    private final ModuleManager modules;
    private ModuleCategory selectedCategory = ModuleCategory.VISUALS;
    private String search = "";

    public NexusScreen(ModuleManager modules) {
        super(Component.literal("NEXUS CLIENT"));
        this.modules = modules;
    }

    @Override
    protected void init() {
        rebuildWidgets();
    }

    private void rebuildWidgets() {
        clearWidgets();

        int left = Math.max(18, (width - 620) / 2);
        int top = Math.max(18, (height - 390) / 2);

        int categoryY = top + 92;
        for (ModuleCategory category : ModuleCategory.values()) {
            final ModuleCategory target = category;
            addRenderableWidget(Button.builder(
                    Component.literal((selectedCategory == category ? "◆  " : "   ") + category.title()),
                    button -> {
                        selectedCategory = target;
                        rebuildWidgets();
                    })
                    .bounds(left + 18, categoryY, 142, 25)
                    .build());
            categoryY += 31;
        }

        List<Module> visible = modules.byCategory(selectedCategory).stream()
                .filter(module -> search.isBlank()
                        || module.name().toLowerCase().contains(search.toLowerCase()))
                .toList();

        int rowY = top + 92;
        for (Module module : visible) {
            addRenderableWidget(Button.builder(
                    Component.literal(module.name() + (module.isEnabled() ? "   [ON]" : "   [OFF]")),
                    button -> {
                        module.toggle();
                        rebuildWidgets();
                    })
                    .bounds(left + 190, rowY, 390, 28)
                    .build());
            rowY += 38;
        }

        addRenderableWidget(Button.builder(Component.literal("CLOSE"), button -> onClose())
                .bounds(left + 500, top + 345, 80, 25)
                .build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);

        int panelWidth = 620;
        int panelHeight = 390;
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;

        graphics.fill(left, top, left + panelWidth, top + panelHeight, PANEL);
        graphics.fill(left, top, left + panelWidth, top + 3, ACCENT);
        graphics.fill(left + 1, top + 1, left + 170, top + panelHeight - 1, PANEL_LIGHT);
        graphics.fill(left + 170, top + 54, left + 171, top + panelHeight - 18, 0x553B4358);

        graphics.drawString(font, "NEXUS", left + 20, top + 18, TEXT, false);
        graphics.drawString(font, "CLIENT  /  26.1.2", left + 78, top + 19, ACCENT, false);
        graphics.drawString(font, "MODULAR CLIENT INTERFACE", left + 20, top + 43, MUTED, false);
        graphics.drawString(font, selectedCategory.title().toUpperCase(), left + 190, top + 66, TEXT, false);
        graphics.drawString(font, "Modules are local toggles; visual tools are for worlds you control.",
                left + 190, top + 82, MUTED, false);

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
