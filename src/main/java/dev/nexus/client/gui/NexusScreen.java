package dev.nexus.client.gui;

import dev.nexus.client.NexusClient;
import dev.nexus.client.combat.TargetInspectorModule;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.ModuleCategory;
import dev.nexus.client.module.ModuleManager;
import dev.nexus.client.visual.MobEspRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class NexusScreen extends Screen {
    private static final int PANEL = 0xF012191D;
    private static final int PANEL_LIGHT = 0xE91A2529;
    private static final int PANEL_DARK = 0xF00B1115;
    private static final int TEXT = 0xFFF1F7F4;
    private static final int MUTED = 0xFF91A39E;
    private static final int BORDER = 0x663C6559;

    private static final int[] THEMES = {
            0xFF35E69A, 0xFF33C7B8, 0xFF45A7F5, 0xFF8B6CFF,
            0xFFD16BFF, 0xFFFF7777, 0xFFFFB84D, 0xFFE2D85A
    };

    private enum ButtonKind { NAV, MODULE, ACTION, SWATCH }

    private record StyledButton(
            int x, int y, int width, int height, String label,
            ButtonKind kind, boolean active, int color
    ) {}

    private static int themeIndex;
    private final ModuleManager modules;
    private final long openedAtNanos = System.nanoTime();
    private final List<StyledButton> styledButtons = new ArrayList<>();

    private ModuleCategory selectedCategory = ModuleCategory.VISUALS;
    private Module selectedModule;
    private boolean targetHudSettings;
    private boolean mobEspSettings;
    private boolean enabledOnly;

    public NexusScreen(ModuleManager modules) {
        super(Component.literal("NEXUS CLIENT"));
        this.modules = modules;
    }

    private static int accent() {
        return THEMES[Math.floorMod(themeIndex, THEMES.length)];
    }

    private float animationProgress() {
        float elapsed = (System.nanoTime() - openedAtNanos) / 300_000_000.0F;
        return NexusUi.easeOutCubic(elapsed);
    }

    @Override
    protected void init() {
        ensureSelectedModule();
        rebuildNexusWidgets();
    }

    private int panelWidth() {
        return Math.max(1, Math.min(1160, width - 20));
    }

    private int panelHeight() {
        return Math.max(1, Math.min(650, height - 16));
    }

    private int panelLeft() {
        return Math.max(0, (width - panelWidth()) / 2);
    }

    private int panelTop() {
        return Math.max(0, (height - panelHeight()) / 2);
    }

    private int sidebarWidth() {
        return Math.min(152, Math.max(100, panelWidth() / 6));
    }

    private int detailsWidth() {
        return Math.min(276, Math.max(166, panelWidth() / 4));
    }

    private int contentLeft() {
        return panelLeft() + sidebarWidth() + 14;
    }

    private int detailsLeft() {
        return panelLeft() + panelWidth() - detailsWidth() - 12;
    }

    private int contentWidth() {
        return Math.max(1, detailsLeft() - contentLeft() - 12);
    }

    private void ensureSelectedModule() {
        List<Module> visible = modules.byCategory(selectedCategory);
        if (selectedModule == null || selectedModule.category() != selectedCategory) {
            selectedModule = visible.isEmpty() ? null : visible.get(0);
        }
    }

    private void addStyledButton(
            String label, int x, int y, int width, int height,
            ButtonKind kind, boolean active, int color, Runnable action
    ) {
        addRenderableWidget(Button.builder(Component.literal(""), button -> action.run())
                .bounds(x, y, width, height)
                .build());
        styledButtons.add(new StyledButton(x, y, width, height,
                label, kind, active, color));
    }

    private void rebuildNexusWidgets() {
        clearWidgets();
        styledButtons.clear();

        int left = panelLeft();
        int top = panelTop();
        int navX = left + 12;
        int navY = top + 76;
        int navWidth = Math.max(72, sidebarWidth() - 24);

        for (ModuleCategory category : ModuleCategory.values()) {
            ModuleCategory target = category;
            addStyledButton(category.title().toUpperCase(Locale.ROOT),
                    navX, navY, navWidth, 27, ButtonKind.NAV,
                    selectedCategory == category, accent(), () -> {
                        selectedCategory = target;
                        selectedModule = null;
                        targetHudSettings = false;
                        mobEspSettings = false;
                        ensureSelectedModule();
                        rebuildNexusWidgets();
                    });
            navY += 35;
        }

        if (targetHudSettings) {
            addTargetHudSettingsWidgets(top);
        } else if (mobEspSettings) {
            addMobEspSettingsWidgets(top);
        } else {
            addModuleGridWidgets(top);
            addDetailsWidgets(top);
        }

        addStyledButton(enabledOnly ? "SHOW ALL" : "ENABLED ONLY",
                contentLeft(), top + panelHeight() - 35,
                Math.min(112, Math.max(90, contentWidth() / 3)), 22,
                ButtonKind.ACTION, enabledOnly, accent(), () -> {
                    enabledOnly = !enabledOnly;
                    ensureSelectedModule();
                    rebuildNexusWidgets();
                });

        int swatchX = Math.max(contentLeft() + 124,
                detailsLeft() - (THEMES.length * 23 + 12));
        for (int i = 0; i < THEMES.length; i++) {
            final int selected = i;
            addStyledButton("", swatchX + i * 23, top + panelHeight() - 34,
                    17, 17, ButtonKind.SWATCH, themeIndex == i, THEMES[i], () -> {
                        themeIndex = selected;
                        rebuildNexusWidgets();
                    });
        }
    }

    private void addModuleGridWidgets(int top) {
        List<Module> visible = modules.byCategory(selectedCategory).stream()
                .filter(module -> !enabledOnly || module.isEnabled())
                .toList();

        int startX = contentLeft();
        int startY = top + 108;
        int columns = contentWidth() >= 360 ? 2 : 1;
        int gap = 9;
        int cellWidth = Math.max(72, (contentWidth() - (columns - 1) * gap) / columns);

        for (int i = 0; i < visible.size(); i++) {
            Module module = visible.get(i);
            int column = i % columns;
            int row = i / columns;
            int x = startX + column * (cellWidth + gap);
            int y = startY + row * 39;

            addStyledButton(module.name(), x, y, cellWidth, 32,
                    ButtonKind.MODULE, module.isEnabled(), accent(), () -> {
                        selectedModule = module;
                        module.toggle();
                        modules.saveSettings();
                        rebuildNexusWidgets();
                    });
        }

        if (selectedModule != null && enabledOnly && !selectedModule.isEnabled()) {
            selectedModule = visible.isEmpty() ? null : visible.get(0);
        }
    }

    private void addDetailsWidgets(int top) {
        if (selectedModule == null) {
            return;
        }

        int x = detailsLeft() + 12;
        int buttonWidth = Math.max(90, panelLeft() + panelWidth() - x - 24);

        addStyledButton(selectedModule.isEnabled() ? "DISABLE MODULE" : "ENABLE MODULE",
                x, top + panelHeight() - 91, buttonWidth, 27,
                ButtonKind.ACTION, selectedModule.isEnabled(), accent(), () -> {
                    selectedModule.toggle();
                    modules.saveSettings();
                    rebuildNexusWidgets();
                });

        if (selectedModule.name().equalsIgnoreCase("Target HUD")) {
            addStyledButton("HUD SETTINGS", x, top + panelHeight() - 57,
                    buttonWidth, 25, ButtonKind.ACTION, false, accent(), () -> {
                        targetHudSettings = true;
                        mobEspSettings = false;
                        rebuildNexusWidgets();
                    });
        } else if (selectedModule.name().equalsIgnoreCase("Mob ESP")) {
            addStyledButton("ESP SETTINGS", x, top + panelHeight() - 57,
                    buttonWidth, 25, ButtonKind.ACTION, false, accent(), () -> {
                        mobEspSettings = true;
                        targetHudSettings = false;
                        rebuildNexusWidgets();
                    });
        }
    }

    private void addTargetHudSettingsWidgets(int top) {
        TargetInspectorModule hud = NexusClient.TARGET_HUD;
        int x = detailsLeft() + 12;
        int buttonX = x + Math.max(108, detailsWidth() - 91);
        int row1 = top + 136;
        int row2 = top + 180;
        int row3 = top + 224;
        int row4 = top + 268;

        addSettingButton("-", buttonX, row1, () -> {
            hud.setRange(hud.getRange() - 0.5F);
            rebuildNexusWidgets();
        });
        addSettingButton("+", buttonX + 34, row1, () -> {
            hud.setRange(hud.getRange() + 0.5F);
            rebuildNexusWidgets();
        });
        addSettingButton("-", buttonX, row2, () -> {
            hud.setFov(hud.getFov() - 10.0F);
            rebuildNexusWidgets();
        });
        addSettingButton("+", buttonX + 34, row2, () -> {
            hud.setFov(hud.getFov() + 10.0F);
            rebuildNexusWidgets();
        });

        addStyledButton("CHANGE", buttonX, row3, 68, 23,
                ButtonKind.ACTION, false, accent(), () -> {
                    TargetInspectorModule.TargetSort[] values =
                            TargetInspectorModule.TargetSort.values();
                    hud.setSort(values[(hud.getSort().ordinal() + 1) % values.length]);
                    rebuildNexusWidgets();
                });
        addStyledButton("CHANGE", buttonX, row4, 68, 23,
                ButtonKind.ACTION, false, accent(), () -> {
                    hud.setHudAnchor(hud.getHudAnchor().next());
                    rebuildNexusWidgets();
                });

        int bottomY = top + panelHeight() - 92;
        addStyledButton("RESET", x, bottomY, 58, 25,
                ButtonKind.ACTION, false, accent(), () -> {
                    hud.resetSettings();
                    rebuildNexusWidgets();
                });
        addStyledButton("EDITOR", x + 64, bottomY, 70, 25,
                ButtonKind.ACTION, false, accent(), () ->
                        Minecraft.getInstance().setScreen(
                                new HudEditorScreen(hud, () ->
                                        Minecraft.getInstance().setScreen(
                                                new NexusScreen(modules)))));
        addStyledButton("SAVE", x, bottomY + 33, 58, 25,
                ButtonKind.ACTION, false, accent(), hud::saveSettings);
        addStyledButton("BACK", x + 64, bottomY + 33, 70, 25,
                ButtonKind.ACTION, false, accent(), () -> {
                    targetHudSettings = false;
                    rebuildNexusWidgets();
                });
    }

    private void addMobEspSettingsWidgets(int top) {
        int x = detailsLeft() + 12;
        int buttonX = x + Math.max(108, detailsWidth() - 94);
        int row1 = top + 140;

        addSettingButton("-", buttonX, row1, () -> {
            MobEspRenderer.setRange(MobEspRenderer.getRange() - 4);
            rebuildNexusWidgets();
        });
        addSettingButton("+", buttonX + 34, row1, () -> {
            MobEspRenderer.setRange(MobEspRenderer.getRange() + 4);
            rebuildNexusWidgets();
        });

        int rowGap = 38;
        addToggleButton("BOXES", x, top + 190, MobEspRenderer.showBoxes(),
                () -> MobEspRenderer.setShowBoxes(!MobEspRenderer.showBoxes()));
        addToggleButton("NAMES + DISTANCE", x, top + 190 + rowGap,
                MobEspRenderer.showNames(),
                () -> MobEspRenderer.setShowNames(!MobEspRenderer.showNames()));
        addToggleButton("HEALTH BARS", x, top + 190 + rowGap * 2,
                MobEspRenderer.showHealthBars(),
                () -> MobEspRenderer.setShowHealthBars(!MobEspRenderer.showHealthBars()));
        addToggleButton("TRACERS", x, top + 190 + rowGap * 3,
                MobEspRenderer.showTracers(),
                () -> MobEspRenderer.setShowTracers(!MobEspRenderer.showTracers()));

        addStyledButton("NEXT COLOR", x, top + panelHeight() - 92,
                108, 25, ButtonKind.ACTION, false, MobEspRenderer.getColor(), () -> {
                    MobEspRenderer.nextColor();
                    rebuildNexusWidgets();
                });
        addStyledButton("BACK", x + 116, top + panelHeight() - 92,
                72, 25, ButtonKind.ACTION, false, accent(), () -> {
                    mobEspSettings = false;
                    rebuildNexusWidgets();
                });
    }

    private void addToggleButton(String label, int x, int y, boolean active, Runnable action) {
        addStyledButton(label + (active ? "  ON" : "  OFF"),
                x, y, Math.max(115, detailsWidth() - 36), 26,
                ButtonKind.ACTION, active, accent(), () -> {
                    action.run();
                    rebuildNexusWidgets();
                });
    }

    private void addSettingButton(String label, int x, int y, Runnable action) {
        addStyledButton(label, x, y, 30, 23,
                ButtonKind.ACTION, false, accent(), action);
    }

    private String fit(String value, int maxWidth) {
        if (value == null || maxWidth <= 0) {
            return "";
        }
        String result = value;
        while (!result.isEmpty() && font.width(result) > maxWidth) {
            result = result.substring(0, result.length() - 1);
        }
        return result.equals(value) ? result : result + "…";
    }

    private void drawStyledButtons(
            GuiGraphicsExtractor graphics, int mouseX, int mouseY
    ) {
        for (StyledButton button : styledButtons) {
            boolean hovered = mouseX >= button.x() && mouseX <= button.x() + button.width()
                    && mouseY >= button.y() && mouseY <= button.y() + button.height();

            if (button.kind() == ButtonKind.SWATCH) {
                int inset = button.active() ? 0 : 2;
                NexusUi.roundedFill(graphics,
                        button.x(), button.y(), button.width(), button.height(), 8,
                        NexusUi.withAlpha(button.active() ? TEXT : BORDER, animationProgress()));
                NexusUi.roundedFill(graphics,
                        button.x() + inset + 1, button.y() + inset + 1,
                        button.width() - (inset + 1) * 2,
                        button.height() - (inset + 1) * 2, 6,
                        NexusUi.withAlpha(button.color(), animationProgress()));
                continue;
            }

            int background = switch (button.kind()) {
                case NAV -> button.active() ? 0xD51C4034 : 0xC9141D22;
                case MODULE -> button.active() ? 0xD51A392F : 0xD0172025;
                case ACTION -> button.active() ? 0xD51A392F : 0xD0202A2F;
                case SWATCH -> button.color();
            };
            if (hovered) {
                background = button.kind() == ButtonKind.NAV
                        ? 0xE1263D36 : 0xE0273438;
            }

            NexusUi.roundedFill(graphics,
                    button.x(), button.y(), button.width(), button.height(), 8,
                    NexusUi.withAlpha(background, animationProgress()));
            NexusUi.roundedFill(graphics,
                    button.x(), button.y(), 3, button.height(), 2,
                    NexusUi.withAlpha(button.active() ? button.color() : BORDER,
                            animationProgress()));

            if (button.kind() == ButtonKind.MODULE) {
                int textWidth = Math.max(10, button.width() - 58);
                graphics.text(font, fit(button.label(), textWidth),
                        button.x() + 10, button.y() + 11, TEXT, button.active());

                int switchX = button.x() + button.width() - 39;
                int switchY = button.y() + 9;
                int switchColor = button.active() ? button.color() : 0xFF46514F;
                NexusUi.roundedFill(graphics, switchX, switchY, 29, 14, 7,
                        NexusUi.withAlpha(switchColor, animationProgress()));
                int knobX = button.active() ? switchX + 17 : switchX + 3;
                NexusUi.roundedFill(graphics, knobX, switchY + 3, 8, 8, 4,
                        NexusUi.withAlpha(0xFFF4F8F6, animationProgress()));
            } else if (button.kind() == ButtonKind.NAV) {
                graphics.text(font, fit(button.label(), button.width() - 16),
                        button.x() + 10, button.y() + 9,
                        button.active() ? button.color() : TEXT, button.active());
            } else {
                int textX = button.x() + Math.max(6,
                        (button.width() - font.width(button.label())) / 2);
                graphics.text(font, fit(button.label(), button.width() - 10),
                        textX, button.y() + (button.height() - 9) / 2,
                        button.active() ? button.color() : TEXT, true);
            }
        }
    }

    @Override
    public void extractBackground(
            GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick
    ) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);

        int left = panelLeft();
        int top = panelTop();
        int right = left + panelWidth();
        int bottom = top + panelHeight();
        int sidebarRight = left + sidebarWidth();
        int details = detailsLeft();

        graphics.fill(0, 0, width, height, 0x8F05090C);
        float opacity = animationProgress();
        NexusUi.roundedBorder(graphics, left, top, panelWidth(), panelHeight(),
                16, 1, NexusUi.withAlpha(accent(), opacity),
                NexusUi.withAlpha(PANEL, opacity));
        NexusUi.roundedFill(graphics, left + 2, top + 2,
                sidebarWidth() - 2, panelHeight() - 4, 13,
                NexusUi.withAlpha(PANEL_DARK, opacity));
        NexusUi.roundedFill(graphics, contentLeft() - 7, top + 62,
                details - contentLeft() - 1, panelHeight() - 110, 10,
                NexusUi.withAlpha(0xA60B1216, opacity));
        NexusUi.roundedFill(graphics, details, top + 62,
                right - details - 12, panelHeight() - 110, 10,
                NexusUi.withAlpha(PANEL_LIGHT, opacity));
        graphics.fill(sidebarRight, top + 58, sidebarRight + 1, bottom - 16,
                NexusUi.withAlpha(BORDER, opacity));
        graphics.fill(details - 8, top + 62, details - 7, bottom - 48,
                NexusUi.withAlpha(BORDER, opacity));
        NexusUi.roundedFill(graphics, details, top + 62,
                right - details - 12, 2, 1,
                NexusUi.withAlpha(accent(), opacity));
        graphics.fill(left + 12, bottom - 46, right - 12, bottom - 45,
                NexusUi.withAlpha(BORDER, opacity));
    }

    @Override
    public void extractRenderState(
            GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick
    ) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        int left = panelLeft();
        int top = panelTop();
        int right = left + panelWidth();
        int bottom = top + panelHeight();

        drawStyledButtons(graphics, mouseX, mouseY);

        graphics.text(font, "N", left + 16, top + 16, accent(), true);
        graphics.text(font, "NEXUS CLIENT", left + 43, top + 16, TEXT, true);
        graphics.text(font, "LOCAL WORLD  •  BUILD 0.3.0",
                contentLeft(), top + 18, MUTED, false);
        graphics.text(font, "MODULE LIBRARY", contentLeft(), top + 67, TEXT, true);
        graphics.text(font, selectedCategory.title().toUpperCase(Locale.ROOT),
                contentLeft(), top + 85, accent(), true);
        graphics.text(font, "NEXUS", left + 20, bottom - 91, accent(), true);
        graphics.text(font, "PERFORMANCE CLIENT", left + 20, bottom - 76, MUTED, false);
        graphics.text(font, "RSHIFT  •  CLICKGUI", left + 20, bottom - 59, MUTED, false);

        if (targetHudSettings) {
            drawTargetHudDetails(graphics, top);
        } else if (mobEspSettings) {
            drawMobEspDetails(graphics, top);
        } else if (selectedModule != null) {
            drawModuleDetails(graphics, top);
        } else {
            graphics.text(font, "MODULE SETTINGS", detailsLeft() + 12,
                    top + 84, accent(), true);
            graphics.text(font, "No modules in this category.",
                    detailsLeft() + 12, top + 106, MUTED, false);
        }

        if (!targetHudSettings && !mobEspSettings
                && modules.byCategory(selectedCategory).stream()
                .filter(module -> !enabledOnly || module.isEnabled()).toList().isEmpty()) {
            graphics.text(font, "Nothing here yet.", contentLeft() + 8,
                    top + 124, MUTED, false);
        }

        graphics.text(font, enabledOnly ? "FILTER: ENABLED" : "FILTER: ALL MODULES",
                contentLeft(), bottom - 29, MUTED, false);
        graphics.text(font, "THEMES", right - 128, bottom - 29, accent(), true);
    }

    private void drawModuleDetails(GuiGraphicsExtractor graphics, int top) {
        int x = detailsLeft() + 12;
        int maxWidth = detailsWidth() - 28;

        graphics.text(font, "MODULE SETTINGS", x, top + 84, accent(), true);
        graphics.text(font, fit(selectedModule.name(), maxWidth),
                x, top + 111, TEXT, true);
        graphics.text(font, fit(selectedModule.description(), maxWidth),
                x, top + 134, MUTED, false);
        graphics.text(font,
                selectedModule.isEnabled() ? "STATUS  ENABLED" : "STATUS  DISABLED",
                x, top + 178, selectedModule.isEnabled() ? accent() : MUTED, true);
        graphics.text(font, "Tap a module card to toggle it.",
                x, top + 204, MUTED, false);

        if (selectedModule.name().equalsIgnoreCase("Combat Diagnostics")) {
            graphics.text(font, "LOCAL SINGLEPLAYER ONLY", x, top + 229, MUTED, false);
            graphics.text(font, "Players are excluded.", x, top + 244, MUTED, false);
        } else if (selectedModule.name().equalsIgnoreCase("Target HUD")) {
            graphics.text(font, "Non-player entity information", x, top + 229, MUTED, false);
        } else if (selectedModule.name().equalsIgnoreCase("Mob ESP")) {
            graphics.text(font, "VISIBLE MOBS • SINGLEPLAYER", x, top + 229, MUTED, false);
            graphics.text(font, "No player outlines or through-wall reveal.", x, top + 244, MUTED, false);
        } else if (selectedModule.name().equalsIgnoreCase("Hitbox Viewer")) {
            graphics.text(font, "ENTITY HITBOX OUTLINES", x, top + 229, MUTED, false);
            graphics.text(font, "Visible non-player mobs, local world.", x, top + 244, MUTED, false);
        }
    }

    private void drawTargetHudDetails(GuiGraphicsExtractor graphics, int top) {
        TargetInspectorModule hud = NexusClient.TARGET_HUD;
        int x = detailsLeft() + 12;
        graphics.text(font, "TARGET HUD SETTINGS", x, top + 84, TEXT, true);
        graphics.text(font, String.format(Locale.ROOT, "RANGE  %.1f BLOCKS", hud.getRange()),
                x, top + 140, MUTED, false);
        graphics.text(font, String.format(Locale.ROOT, "FOV  %.0f°", hud.getFov()),
                x, top + 184, MUTED, false);
        graphics.text(font, "SORT  " + hud.getSort().name(),
                x, top + 228, MUTED, false);
        graphics.text(font, "POSITION  " + hud.getHudAnchor().label(),
                x, top + 272, MUTED, false);
        graphics.text(font, "Local test entities only.", x, top + 300, MUTED, false);
    }

    private void drawMobEspDetails(GuiGraphicsExtractor graphics, int top) {
        int x = detailsLeft() + 12;
        graphics.text(font, "MOB ESP SETTINGS", x, top + 84, TEXT, true);
        graphics.text(font, "RANGE  " + MobEspRenderer.getRange() + " BLOCKS",
                x, top + 144, MUTED, false);
        graphics.text(font, "BOXES  " + onOff(MobEspRenderer.showBoxes()),
                x, top + 196, MUTED, false);
        graphics.text(font, "NAMES  " + onOff(MobEspRenderer.showNames()),
                x, top + 234, MUTED, false);
        graphics.text(font, "HEALTH  " + onOff(MobEspRenderer.showHealthBars()),
                x, top + 272, MUTED, false);
        graphics.text(font, "TRACERS  " + onOff(MobEspRenderer.showTracers()),
                x, top + 310, MUTED, false);
        graphics.fill(x, top + 340, x + 24, top + 346, MobEspRenderer.getColor());
        graphics.text(font, "Singleplayer; visible non-player mobs only.",
                x, top + 355, MUTED, false);
    }

    private String onOff(boolean value) {
        return value ? "ON" : "OFF";
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
