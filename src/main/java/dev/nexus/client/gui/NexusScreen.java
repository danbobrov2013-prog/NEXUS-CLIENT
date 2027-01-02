package dev.nexus.client.gui;

import dev.nexus.client.NexusClient;
import dev.nexus.client.combat.TargetInspectorModule;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.ModuleCategory;
import dev.nexus.client.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

/**
 * NEXUS Client multi-column ClickGUI.
 * All module rows are local client toggles; diagnostic entity features remain singleplayer-only.
 */
public final class NexusScreen extends Screen {
    private static final int PANEL = 0xF014191D;
    private static final int PANEL_LIGHT = 0xE91C2529;
    private static final int PANEL_DARK = 0xE60C1115;
    private static final int TEXT = 0xFFF1F5F3;
    private static final int MUTED = 0xFF9AA9A5;
    private static final int GREEN = 0xFF35E69A;

    private static final int[] THEMES = {
            0xFF35E69A,
            0xFF33C7B8,
            0xFF45A7F5,
            0xFF8B6CFF,
            0xFFD16BFF,
            0xFFFF7777,
            0xFFFFB84D,
            0xFFE2D85A
    };

    private static int themeIndex;

    private final ModuleManager modules;
    private ModuleCategory selectedCategory = ModuleCategory.VISUALS;
    private Module selectedModule;
    private boolean targetHudSettings;

    public NexusScreen(ModuleManager modules) {
        super(Component.literal("NEXUS CLIENT"));
        this.modules = modules;
    }

    private static int accent() {
        return THEMES[themeIndex % THEMES.length];
    }

    @Override
    protected void init() {
        ensureSelectedModule();
        rebuildNexusWidgets();
    }

    private int panelWidth() {
        return Math.min(900, Math.max(560, width - 24));
    }

    private int panelHeight() {
        return Math.min(500, Math.max(340, height - 24));
    }

    private int panelLeft() {
        return Math.max(12, (width - panelWidth()) / 2);
    }

    private int panelTop() {
        return Math.max(12, (height - panelHeight()) / 2);
    }

    private int detailsLeft() {
        return panelLeft() + panelWidth() - 232;
    }

    private void ensureSelectedModule() {
        List<Module> visible = modules.byCategory(selectedCategory);
        if (selectedModule == null || selectedModule.category() != selectedCategory) {
            selectedModule = visible.isEmpty() ? null : visible.get(0);
        }
    }

    private void rebuildNexusWidgets() {
        clearWidgets();

        int left = panelLeft();
        int top = panelTop();

        int navY = top + 78;
        for (ModuleCategory category : ModuleCategory.values()) {
            ModuleCategory target = category;
            addRenderableWidget(Button.builder(
                    Component.literal(
                            (selectedCategory == category ? "◆  " : "   ")
                                    + category.title().toUpperCase(Locale.ROOT)
                    ),
                    button -> {
                        selectedCategory = target;
                        selectedModule = null;
                        targetHudSettings = false;
                        ensureSelectedModule();
                        rebuildNexusWidgets();
                    })
                    .bounds(left + 14, navY, 132, 23)
                    .build());
            navY += 31;
        }

        if (targetHudSettings) {
            addTargetHudSettingsWidgets(left, top);
        } else {
            addModuleGridWidgets(left, top);
            addDetailsWidgets(left, top);
        }

        addRenderableWidget(Button.builder(
                Component.literal("THEME  ●"),
                button -> {
                    themeIndex = (themeIndex + 1) % THEMES.length;
                    rebuildNexusWidgets();
                })
                .bounds(left + panelWidth() - 112, top + panelHeight() - 34, 96, 22)
                .build());
    }

    private void addModuleGridWidgets(int left, int top) {
        List<Module> visible = modules.byCategory(selectedCategory);

        int startX = left + 162;
        int startY = top + 108;
        int availableWidth = Math.max(180, detailsLeft() - startX - 14);
        int gap = 8;
        int cellWidth = Math.max(86, (availableWidth - gap) / 2);

        if (visible.isEmpty()) {
            return;
        }

        for (int i = 0; i < visible.size(); i++) {
            Module module = visible.get(i);
            int column = i % 2;
            int row = i / 2;
            int x = startX + column * (cellWidth + gap);
            int y = startY + row * 34;

            String state = module.isEnabled() ? "  [ON]" : "  [OFF]";
            String marker = module == selectedModule ? "◆ " : "   ";

            addRenderableWidget(Button.builder(
                    Component.literal(marker + module.name() + state),
                    button -> {
                        selectedModule = module;
                        rebuildNexusWidgets();
                    })
                    .bounds(x, y, cellWidth, 27)
                    .build());
        }
    }

    private void addDetailsWidgets(int left, int top) {
        if (selectedModule == null) {
            return;
        }

        int x = detailsLeft() + 12;
        int width = Math.max(150, panelLeft() + panelWidth() - x - 12);

        addRenderableWidget(Button.builder(
                Component.literal(selectedModule.isEnabled() ? "DISABLE MODULE" : "ENABLE MODULE"),
                button -> {
                    selectedModule.toggle();
                    rebuildNexusWidgets();
                })
                .bounds(x, top + 288, width, 24)
                .build());

        if (selectedModule.name().equalsIgnoreCase("Target HUD")) {
            addRenderableWidget(Button.builder(
                    Component.literal("OPEN SETTINGS"),
                    button -> {
                        targetHudSettings = true;
                        rebuildNexusWidgets();
                    })
                    .bounds(x, top + 320, width, 24)
                    .build());
        }

        if (selectedModule.name().equalsIgnoreCase("Combat Diagnostics")
                || selectedModule.name().equalsIgnoreCase("Target Inspector")) {
            // Diagnostic modules are deliberately display-only and player-excluding.
        }
    }

    private void addTargetHudSettingsWidgets(int left, int top) {
        TargetInspectorModule hud = NexusClient.TARGET_HUD;
        int x = detailsLeft() + 18;
        int row1 = top + 130;
        int row2 = top + 174;
        int row3 = top + 218;
        int row4 = top + 262;

        addRenderableWidget(Button.builder(Component.literal("-"), button -> {
            hud.setRange(hud.getRange() - 0.5F);
            rebuildNexusWidgets();
        }).bounds(x + 130, row1, 32, 20).build());

        addRenderableWidget(Button.builder(Component.literal("+"), button -> {
            hud.setRange(hud.getRange() + 0.5F);
            rebuildNexusWidgets();
        }).bounds(x + 170, row1, 32, 20).build());

        addRenderableWidget(Button.builder(Component.literal("-"), button -> {
            hud.setFov(hud.getFov() - 10.0F);
            rebuildNexusWidgets();
        }).bounds(x + 130, row2, 32, 20).build());

        addRenderableWidget(Button.builder(Component.literal("+"), button -> {
            hud.setFov(hud.getFov() + 10.0F);
            rebuildNexusWidgets();
        }).bounds(x + 170, row2, 32, 20).build());

        addRenderableWidget(Button.builder(Component.literal("CHANGE"), button -> {
            TargetInspectorModule.TargetSort[] values = TargetInspectorModule.TargetSort.values();
            hud.setSort(values[(hud.getSort().ordinal() + 1) % values.length]);
            rebuildNexusWidgets();
        }).bounds(x + 130, row3, 90, 20).build());

        addRenderableWidget(Button.builder(Component.literal("CHANGE"), button -> {
            hud.setHudAnchor(hud.getHudAnchor().next());
            rebuildNexusWidgets();
        }).bounds(x + 130, row4, 90, 20).build());

        addRenderableWidget(Button.builder(Component.literal("RESET"), button -> {
            hud.resetSettings();
            rebuildNexusWidgets();
        }).bounds(x, top + 310, 70, 20).build());

        addRenderableWidget(Button.builder(Component.literal("HUD EDITOR"), button ->
                Minecraft.getInstance().setScreen(
                        new HudEditorScreen(hud, () ->
                                Minecraft.getInstance().setScreen(new NexusScreen(modules)))
                )).bounds(x + 78, top + 310, 110, 20).build());

        addRenderableWidget(Button.builder(Component.literal("SAVE"), button -> hud.saveSettings())
                .bounds(x, top + 340, 70, 20).build());

        addRenderableWidget(Button.builder(Component.literal("BACK"), button -> {
            targetHudSettings = false;
            rebuildNexusWidgets();
        }).bounds(x + 78, top + 340, 110, 20).build());
    }

    @Override
    public void extractBackground(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);

        int left = panelLeft();
        int top = panelTop();
        int right = left + panelWidth();
        int bottom = top + panelHeight();

        graphics.fill(0, 0, width, height, 0xA9000000);
        graphics.fill(left, top, right, bottom, PANEL);
        graphics.fill(left, top, right, top + 3, accent());
        graphics.fill(left + 1, top + 1, left + 150, bottom - 1, PANEL_DARK);
        graphics.fill(left + 154, top + 58, left + 155, bottom - 16, 0x553A5550);
        graphics.fill(detailsLeft(), top + 66, right - 12, bottom - 48, PANEL_LIGHT);
        graphics.fill(detailsLeft(), top + 66, right - 12, top + 68, accent());
        graphics.fill(left + 12, bottom - 44, right - 12, bottom - 42, 0x553A5550);
    }

    @Override
    public void extractRenderState(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        int left = panelLeft();
        int top = panelTop();
        int right = left + panelWidth();
        int bottom = top + panelHeight();

        graphics.text(font, "N", left + 18, top + 17, accent(), true);
        graphics.text(font, "NEXUS CLIENT", left + 48, top + 17, TEXT, true);
        graphics.text(font, "LOCAL WORLD  •  BUILD 0.1.0",
                left + Math.max(210, panelWidth() / 2 - 80), top + 19, MUTED, false);
        graphics.text(font, "MODULE LIBRARY", left + 162, top + 66, TEXT, true);
        graphics.text(font, selectedCategory.title().toUpperCase(Locale.ROOT),
                left + 162, top + 84, accent(), false);

        graphics.text(font, "NEXUS", left + 24, bottom - 87, accent(), true);
        graphics.text(font, "LOCAL CLIENT", left + 24, bottom - 71, MUTED, false);

        if (targetHudSettings) {
            TargetInspectorModule hud = NexusClient.TARGET_HUD;
            graphics.text(font, "TARGET HUD SETTINGS",
                    detailsLeft() + 18, top + 88, TEXT, true);
            graphics.text(font, String.format(Locale.ROOT, "RANGE   %.1f BLOCKS", hud.getRange()),
                    detailsLeft() + 18, top + 134, MUTED, false);
            graphics.text(font, String.format(Locale.ROOT, "FOV   %.0f°", hud.getFov()),
                    detailsLeft() + 18, top + 178, MUTED, false);
            graphics.text(font, "SORT   " + hud.getSort().name(),
                    detailsLeft() + 18, top + 222, MUTED, false);
            graphics.text(font, "POSITION   " + hud.getHudAnchor().label(),
                    detailsLeft() + 18, top + 266, MUTED, false);
            graphics.text(font, "Local singleplayer; player entities excluded.",
                    detailsLeft() + 18, top + 294, MUTED, false);
        } else if (selectedModule != null) {
            graphics.text(font, "MODULE SETTINGS",
                    detailsLeft() + 14, top + 88, accent(), true);
            graphics.text(font, selectedModule.name(),
                    detailsLeft() + 14, top + 116, TEXT, true);
            graphics.text(font, selectedModule.description(),
                    detailsLeft() + 14, top + 140, MUTED, false);
            graphics.text(font,
                    selectedModule.isEnabled() ? "STATUS  ENABLED" : "STATUS  DISABLED",
                    detailsLeft() + 14, top + 202,
                    selectedModule.isEnabled() ? accent() : MUTED, false);

            if (selectedModule.name().equalsIgnoreCase("Target HUD")) {
                graphics.text(font, "Range, FOV, sort and editor options",
                        detailsLeft() + 14, top + 232, MUTED, false);
            }
        } else {
            graphics.text(font, "MODULE SETTINGS", detailsLeft() + 14, top + 88, accent(), true);
            graphics.text(font, "No modules in this category yet.",
                    detailsLeft() + 14, top + 116, MUTED, false);
        }

        graphics.text(font, "RIGHT SHIFT  •  TOGGLE MENU",
                left + 162, bottom - 29, MUTED, false);
        graphics.text(font, "THEME", right - 158, bottom - 29, accent(), false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
