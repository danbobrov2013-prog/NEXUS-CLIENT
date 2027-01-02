package dev.nexus.client.gui;

import dev.nexus.client.NexusClient;
import dev.nexus.client.config.ThemeManager;
import dev.nexus.client.hud.HudManager;
import dev.nexus.client.ui.ToastManager;
import dev.nexus.client.combat.KillAuraModule;
import dev.nexus.client.combat.TargetSelector;
import dev.nexus.client.combat.TargetInspectorModule;
import dev.nexus.client.module.Module;
import dev.nexus.client.module.ModuleCategory;
import dev.nexus.client.module.ModuleManager;
import dev.nexus.client.visual.EspRenderer;
import dev.nexus.client.visual.MobRadarRenderer;
import dev.nexus.client.gui.SearchHistory;
import dev.nexus.client.gui.NexusUiState;
import dev.nexus.client.gui.NexusChatCommands;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.lwjgl.glfw.GLFW;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class NexusScreen extends Screen {
    private static int PANEL = 0xF0141D22;
    private static int PANEL_LIGHT = 0xE91A2529;
    private static int PANEL_DARK = 0xF00A0E12;
    private static int TEXT = 0xFFF1F7F4;
    private static int MUTED = 0xFF91A39E;
    private static int BORDER = 0x66335C50;
    private static int DANGER = 0xFFFF6E82;

    private static final int[] THEMES = {
            0xFF35E69A, 0xFF33C7B8, 0xFF45A7F5, 0xFF8B6CFF,
            0xFFD16BFF, 0xFFFF7777, 0xFFFFB84D, 0xFFE2D85A
    };

    private enum ButtonKind { NAV, MODULE, ACTION, SWATCH }

    private record StyledButton(
            int x, int y, int width, int height, String label,
            ButtonKind kind, boolean active, int color, int sequence
    ) {}

    private static int themeIndex;
    private final ModuleManager modules;
    private final List<StyledButton> styledButtons = new ArrayList<>();
    private final Map<String, ToggleTransition> toggleTransitions = new HashMap<>();
    private long transitionStartedAtNanos = System.nanoTime();
    private int compactPage;
    private int panelOffsetX;
    private int panelOffsetY;
    private boolean draggingPanel;
    private double panelDragOffsetX;
    private double panelDragOffsetY;

    private ModuleCategory selectedCategory = ModuleCategory.VISUALS;
    private Module selectedModule;
    private boolean targetHudSettings;
    private boolean mobEspSettings;
    private boolean killAuraSettings;
    private boolean autoEatSettings;
    private boolean mobRadarSettings;
    private boolean enabledOnly;
    private int profileIndex;
    private String searchQuery = "";
    private boolean searchFocused;
    private boolean showSearchHistory;
    private boolean categorySwipeActive;
    private double categorySwipeStartX;
    private double categorySwipeStartY;
    private double categorySwipeLastX;
    private double categorySwipeLastY;
    private int categorySwipeStartIndex;
    private boolean genericModuleSettings;
    private boolean movementSettings;
    private Module longPressModule;
    private long longPressStartedAt;
    private int longPressStartX;
    private int longPressStartY;
    private boolean longPressTriggered;

    private static final String[] PROFILES = {"Balanced", "Performance", "Visuals"};

    private record ToggleTransition(boolean from, boolean to, long startedAtNanos) {}

    public NexusScreen(ModuleManager modules) {
        super(Component.literal("NEXUS CLIENT"));
        this.modules = modules;
    }

    private static int accent() {
        return ThemeManager.INSTANCE.current().accent1;
    }

    private static void syncTheme() {
        ThemeManager.Theme theme = ThemeManager.INSTANCE.current();
        PANEL = withAlpha(theme.background, 0.96F);
        PANEL_LIGHT = withAlpha(theme.background, 0.91F);
        PANEL_DARK = theme.background;
        TEXT = theme.text;
        MUTED = blend(theme.text, theme.background, 0.52F);
        BORDER = withAlpha(theme.accent1, 0.42F);
        DANGER = theme.danger;
    }

    private static int withAlpha(int color, float multiplier) {
        int alpha = Math.max(0, Math.min(255,
                Math.round(((color >>> 24) & 255) * multiplier)));
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private static int blend(int first, int second, float amount) {
        float t = Math.max(0.0F, Math.min(1.0F, amount));
        int a = (int) (((first >>> 24) & 255) * (1 - t) + ((second >>> 24) & 255) * t);
        int r = (int) (((first >>> 16) & 255) * (1 - t) + ((second >>> 16) & 255) * t);
        int g = (int) (((first >>> 8) & 255) * (1 - t) + ((second >>> 8) & 255) * t);
        int b = (int) ((first & 255) * (1 - t) + (second & 255) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private int searchX() {
        return contentLeft() + (compactLayout() ? 78 : 108);
    }

    private int searchY() {
        return panelTop() + (compactLayout() ? 70 : 62);
    }

    private int searchWidth() {
        return Math.max(88, Math.min(compactLayout() ? 150 : 210,
                panelLeft() + panelWidth() - searchX() - 14));
    }

    private boolean isSearchAt(double mouseX, double mouseY) {
        return mouseX >= searchX() && mouseX <= searchX() + searchWidth()
                && mouseY >= searchY() && mouseY <= searchY() + 28;
    }

    private float animationProgress(int sequence) {
        long elapsed = System.nanoTime() - transitionStartedAtNanos
                - Math.max(0, sequence) * 22_000_000L;
        return NexusUi.easeOutCubic(elapsed / 260_000_000.0F);
    }

    private float animationProgress() {
        return animationProgress(0);
    }

    private boolean compactLayout() {
        return width < 720 || height < 500;
    }

    @Override
    protected void init() {
        ensureSelectedModule();
        rebuildNexusWidgets();
    }

    private int panelWidth() {
        return Math.max(1, Math.min(1160, width - (compactLayout() ? 12 : 20)));
    }

    private int panelHeight() {
        return Math.max(1, Math.min(650, height - (compactLayout() ? 12 : 16)));
    }

    private int panelLeft() {
        return Math.max(0, Math.min(width - panelWidth(), (width - panelWidth()) / 2 + panelOffsetX));
    }

    private int panelTop() {
        return Math.max(0, Math.min(height - panelHeight(), (height - panelHeight()) / 2 + panelOffsetY));
    }

    private int sidebarWidth() {
        return compactLayout() ? 0 : Math.min(152, Math.max(100, panelWidth() / 6));
    }

    private int detailsWidth() {
        return compactLayout() ? 0 : Math.min(276, Math.max(166, panelWidth() / 4));
    }

    private int contentLeft() {
        return panelLeft() + (compactLayout() ? 10 : sidebarWidth() + 14);
    }

    private int detailsLeft() {
        return compactLayout()
                ? panelLeft() + panelWidth() - 10
                : panelLeft() + panelWidth() - detailsWidth() - 12;
    }

    private int contentWidth() {
        return compactLayout()
                ? Math.max(1, panelWidth() - 20)
                : Math.max(1, detailsLeft() - contentLeft() - 12);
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
        int touchHeight = kind == ButtonKind.NAV ? Math.max(32, height) : height;
        int touchY = y - (touchHeight - height) / 2;
        addRenderableWidget(Button.builder(Component.literal(""), button -> action.run())
                .bounds(x, touchY, width, touchHeight)
                .build());
        styledButtons.add(new StyledButton(x, touchY, width, touchHeight,
                label, kind, active, color, styledButtons.size()));
    }

    private void applyNextProfile() {
        String profile = PROFILES[profileIndex];
        modules.applyProfile(profile);
        ToastManager.INSTANCE.push("Profile: " + profile);
        profileIndex = (profileIndex + 1) % PROFILES.length;
        ensureSelectedModule();
        compactPage = 0;
        rebuildNexusWidgets();
    }

    private void panicModules() {
        NexusChatCommands.armResetAll();
    }

    private void duplicateCurrentProfile() {
        if (NexusClient.CONFIG_PROFILES == null) return;
        String created = NexusClient.CONFIG_PROFILES.duplicateActiveProfile();
        if (created.isBlank()) ToastManager.INSTANCE.push("Profile duplicate failed");
        else ToastManager.INSTANCE.push("Profile copied: " + created);
    }

    private int categoryHeaderY(int top) {
        return top + (compactLayout() ? 102 : 78);
    }

    private boolean categoryCollapsed() {
        return NexusUiState.isCollapsed(selectedCategory.name());
    }

    private void selectCategory(ModuleCategory category) {
        selectedCategory = category;
        selectedModule = null;
        compactPage = 0;
        targetHudSettings = false;
        mobEspSettings = false;
        killAuraSettings = false;
        autoEatSettings = false;
        mobRadarSettings = false;
        genericModuleSettings = false;
        ensureSelectedModule();
        rebuildNexusWidgets();
    }

    private boolean inCategoryNavigation(double x, double y) {
        int left = panelLeft();
        int top = panelTop();
        if (compactLayout()) {
            return y >= top + 42 && y <= top + 70
                    && x >= left + 10 && x <= left + panelWidth() - 10;
        }
        return x >= left + 8 && x <= left + sidebarWidth() - 4
                && y >= top + 70 && y <= top + panelHeight() - 48;
    }

    private void finishCategorySwipe(double x, double y) {
        double dx = x - categorySwipeStartX;
        double dy = y - categorySwipeStartY;
        ModuleCategory[] values = ModuleCategory.values();
        int index = categorySwipeStartIndex;
        if (compactLayout() && Math.abs(dx) > 18.0) {
            index = Math.max(0, Math.min(values.length - 1, index + (dx < 0 ? 1 : -1)));
        } else if (!compactLayout() && Math.abs(dy) > 18.0) {
            index = Math.max(0, Math.min(values.length - 1, index + (dy > 0 ? 1 : -1)));
        } else if (compactLayout()) {
            int navWidth = Math.max(1, (panelWidth() - 20) / values.length);
            index = Math.max(0, Math.min(values.length - 1,
                    (int) ((x - (panelLeft() + 10)) / navWidth)));
        } else {
            int row = Math.max(0, (int) ((y - (panelTop() + 76)) / 35.0));
            index = Math.min(values.length - 1, row);
        }
        selectCategory(values[index]);
    }

    private void saveQuickProfile() {
        if (NexusClient.PROFILES != null) {
            NexusClient.PROFILES.save("Quick Save");
        }
    }

    private void loadQuickProfile() {
        if (NexusClient.PROFILES != null
                && NexusClient.PROFILES.load("Quick Save")) {
            ensureSelectedModule();
            rebuildNexusWidgets();
        }
    }

    private void openKeybinds() {
        Minecraft.getInstance().setScreen(new NexusKeybindScreen(this));
    }

    private void openTools() {
        Minecraft.getInstance().setScreen(new NexusToolsScreen(this));
    }

    private void addMovementSettingsWidgets(int top) {
        if (selectedModule == null) return;

        int x = compactLayout() ? contentLeft() + 8 : detailsLeft() + 12;
        int buttonX = compactLayout()
                ? contentLeft() + contentWidth() - 74
                : x + Math.max(108, detailsWidth() - 91);
        boolean spider = selectedModule.name().equalsIgnoreCase("Spider");

        int row1 = top + (compactLayout() ? 80 : 136);
        int row2 = top + (compactLayout() ? 110 : 180);
        int row3 = top + (compactLayout() ? 140 : 224);
        int row4 = top + (compactLayout() ? 170 : 268);
        int row5 = top + (compactLayout() ? 200 : 312);

        if (spider) {
            addToggleButton("ADAPTIVE MODE", x, row1,
                    NexusClient.SPIDER.isAutoMode(),
                    () -> NexusClient.SPIDER.setAutoMode(!NexusClient.SPIDER.isAutoMode()));
            addStyledButton("MODE: " + NexusClient.SPIDER.getMode().toUpperCase(Locale.ROOT),
                    x, row2, Math.max(112, buttonX - x - 8), 28,
                    ButtonKind.ACTION, false, accent(), () -> {
                        String[] modes = {"Smooth", "Pulse", "Step"};
                        int current = java.util.Arrays.asList(modes)
                                .indexOf(NexusClient.SPIDER.getMode());
                        NexusClient.SPIDER.setMode(modes[(current + 1) % modes.length]);
                        rebuildNexusWidgets();
                    });
            addSettingButton("-", buttonX, row3, () -> {
                NexusClient.SPIDER.setClimbSpeed(NexusClient.SPIDER.getClimbSpeed() - 0.02F);
                rebuildNexusWidgets();
            });
            addSettingButton("+", buttonX + 34, row3, () -> {
                NexusClient.SPIDER.setClimbSpeed(NexusClient.SPIDER.getClimbSpeed() + 0.02F);
                rebuildNexusWidgets();
            });
            addSettingButton("-", buttonX, row4, () -> {
                NexusClient.SPIDER.setPulseInterval(NexusClient.SPIDER.getPulseInterval() - 1);
                rebuildNexusWidgets();
            });
            addSettingButton("+", buttonX + 34, row4, () -> {
                NexusClient.SPIDER.setPulseInterval(NexusClient.SPIDER.getPulseInterval() + 1);
                rebuildNexusWidgets();
            });
            addToggleButton("RESET FALL DISTANCE", x, row5,
                    NexusClient.SPIDER.isResetFallDistance(),
                    () -> NexusClient.SPIDER.setResetFallDistance(
                            !NexusClient.SPIDER.isResetFallDistance()));
        } else {
            addStyledButton(String.format(Locale.ROOT, "SPEED PRESET: %.1fx",
                            NexusClient.NOCLIP.getSpeed()),
                    x, row1, Math.max(130, buttonX - x - 8), 28,
                    ButtonKind.ACTION, false, accent(), () -> {
                        float[] presets = {0.5F, 1.0F, 1.5F, 2.0F, 3.0F};
                        int current = 0;
                        for (int i = 0; i < presets.length; i++) {
                            if (Math.abs(presets[i] - NexusClient.NOCLIP.getSpeed()) < 0.01F) {
                                current = i;
                                break;
                            }
                        }
                        NexusClient.NOCLIP.setSpeed(presets[(current + 1) % presets.length]);
                        rebuildNexusWidgets();
                    });
            addStyledButton("MODE: " + NexusClient.NOCLIP.getMode().toUpperCase(Locale.ROOT),
                    x, row2, Math.max(112, buttonX - x - 8), 28,
                    ButtonKind.ACTION, false, accent(), () -> {
                        NexusClient.NOCLIP.setMode(
                                "LocalOnly".equals(NexusClient.NOCLIP.getMode()) ? "Off" : "LocalOnly");
                        rebuildNexusWidgets();
                    });
            addSettingButton("-", buttonX, row3, () -> {
                NexusClient.NOCLIP.setSpeed(NexusClient.NOCLIP.getSpeed() - 0.1F);
                rebuildNexusWidgets();
            });
            addSettingButton("+", buttonX + 34, row3, () -> {
                NexusClient.NOCLIP.setSpeed(NexusClient.NOCLIP.getSpeed() + 0.1F);
                rebuildNexusWidgets();
            });
            addSettingButton("-", buttonX, row4, () -> {
                NexusClient.NOCLIP.setVerticalBoost(NexusClient.NOCLIP.getVerticalBoost() - 0.05F);
                rebuildNexusWidgets();
            });
            addSettingButton("+", buttonX + 34, row4, () -> {
                NexusClient.NOCLIP.setVerticalBoost(NexusClient.NOCLIP.getVerticalBoost() + 0.05F);
                rebuildNexusWidgets();
            });
            addToggleButton("RESET FALL DISTANCE", x, row5,
                    NexusClient.NOCLIP.isResetFall(),
                    () -> NexusClient.NOCLIP.setResetFall(!NexusClient.NOCLIP.isResetFall()));
        }

        int bottomY = top + panelHeight() - (compactLayout() ? 26 : 92);
        addStyledButton("RESET", x, bottomY, 58, 28,
                ButtonKind.ACTION, false, accent(), () -> {
                    if (spider) NexusClient.SPIDER.resetSettings();
                    else NexusClient.NOCLIP.resetSettings();
                    rebuildNexusWidgets();
                });
        addStyledButton("BACK", x + 66, bottomY, 72, 28,
                ButtonKind.ACTION, false, accent(), () -> {
                    movementSettings = false;
                    rebuildNexusWidgets();
                });
    }

    private void drawMovementDetails(GuiGraphicsExtractor graphics, int top) {
        int x = compactLayout() ? contentLeft() + 8 : detailsLeft() + 12;
        int y = top + 92;
        boolean localWorld = Minecraft.getInstance().hasSingleplayerServer();
        graphics.text(font, "INTEGRATED WORLD MOVEMENT", x, y, accent(), true);
        graphics.text(font, localWorld ? "SCOPE  LOCAL WORLD READY"
                        : "SCOPE  WAITING FOR SINGLEPLAYER",
                x, y + 24, localWorld ? accent() : MUTED, true);

        if (selectedModule.name().equalsIgnoreCase("Spider")) {
            graphics.text(font, "ADAPTIVE MODE  " + onOff(NexusClient.SPIDER.isAutoMode()),
                    x, y + 52, MUTED, false);
            graphics.text(font, "MODE  " + NexusClient.SPIDER.getMode(),
                    x, y + 72, MUTED, false);
            graphics.text(font, String.format(Locale.ROOT, "CLIMB SPEED  %.2f",
                    NexusClient.SPIDER.getClimbSpeed()), x, y + 92, MUTED, false);
            graphics.text(font, "PULSE INTERVAL  " + NexusClient.SPIDER.getPulseInterval()
                            + " TICKS", x, y + 112, MUTED, false);
            graphics.text(font, "RESET FALL  " + onOff(NexusClient.SPIDER.isResetFallDistance()),
                    x, y + 132, MUTED, false);
            graphics.text(font, "Moves only while touching a wall and pressing movement.",
                    x, y + 158, MUTED, false);
        } else {
            graphics.text(font, "MODE  " + NexusClient.NOCLIP.getMode(),
                    x, y + 52, MUTED, false);
            graphics.text(font, String.format(Locale.ROOT, "FLIGHT SPEED  %.1fx",
                    NexusClient.NOCLIP.getSpeed()), x, y + 76, MUTED, false);
            graphics.text(font, String.format(Locale.ROOT, "VERTICAL BOOST  %+.2f",
                    NexusClient.NOCLIP.getVerticalBoost()), x, y + 100, MUTED, false);
            graphics.text(font, "RESET FALL  " + onOff(NexusClient.NOCLIP.isResetFall()),
                    x, y + 124, MUTED, false);
            graphics.text(font, "SPACE ascend  •  SHIFT descend  •  WASD move",
                    x, y + 152, MUTED, false);
            graphics.text(font, "Original collision state is restored on exit.",
                    x, y + 176, MUTED, false);
        }
    }

    private void addGenericSettingsWidgets(int top) {
        if (selectedModule == null) return;
        int x = compactLayout() ? contentLeft() + 8 : detailsLeft() + 12;
        int y = top + panelHeight() - (compactLayout() ? 36 : 92);
        addStyledButton("RESET MODULE", x, y, compactLayout() ? 112 : 132, 32,
                ButtonKind.ACTION, false, accent(), this::resetSelectedModule);
        addStyledButton("BACK", x + (compactLayout() ? 120 : 140), y,
                72, 32, ButtonKind.ACTION, false, accent(), () -> {
                    genericModuleSettings = false;
                    rebuildNexusWidgets();
                });
    }

    private void resetSelectedModule() {
        if (selectedModule == null) return;
        selectedModule.setEnabled(false);
        switch (selectedModule.name()) {
            case "Spider" -> NexusClient.SPIDER.resetSettings();
            case "NoClip" -> NexusClient.NOCLIP.resetSettings();
            case "Auto Eat" -> NexusClient.AUTO_EAT.resetSettings();
            case "Target HUD" -> NexusClient.TARGET_HUD.resetSettings();
            case "Mob ESP", "Player ESP" -> {
                EspRenderer.setRange(64);
                EspRenderer.setShowBoxes(true);
                EspRenderer.setShowNames(true);
                EspRenderer.setShowHealthBars(true);
                EspRenderer.setShowTracers(false);
                EspRenderer.setShowFilledBoxes(false);
                EspRenderer.setShowDistance(true);
                EspRenderer.setThroughWalls(true);
                EspRenderer.saveSettings();
            }
            case "KillAura" -> NexusClient.KILLAURA.resetSettings();
            case "Mob Radar" -> {
                MobRadarRenderer.setRange(32);
                MobRadarRenderer.setSize(48);
                MobRadarRenderer.setShowDistance(true);
            }
            case "Fullbright" -> NexusClient.QOL.fullbright.setEnabled(
                    Minecraft.getInstance(), false);
            default -> { }
        }
        modules.saveSettings();
        ToastManager.INSTANCE.push(selectedModule.name() + " reset");
        rebuildNexusWidgets();
    }

    private void updateLongPress() {
        if (longPressModule == null || longPressTriggered) return;
        if (System.nanoTime() - longPressStartedAt < 300_000_000L) return;
        selectedModule = longPressModule;
        openSelectedSettings();
        longPressTriggered = true;
    }

    @Override
    public void tick() {
        super.tick();
        updateLongPress();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_2) {
            for (StyledButton button : styledButtons) {
                if (button.kind() != ButtonKind.MODULE) continue;
                if (event.x() >= button.x() && event.x() <= button.x() + button.width()
                        && event.y() >= button.y() && event.y() <= button.y() + button.height()) {
                    Module target = modules.find(button.label()).orElse(null);
                    if (target != null) {
                        selectedModule = target;
                        openSelectedSettings();
                        return true;
                    }
                }
            }
        }
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_1) {
            int headerLeft = panelLeft();
            int headerTop = panelTop();
            if (event.x() >= headerLeft + 8 && event.x() <= headerLeft + panelWidth() - 150
                    && event.y() >= headerTop + 4 && event.y() <= headerTop + 36) {
                draggingPanel = true;
                panelDragOffsetX = event.x() - panelLeft();
                panelDragOffsetY = event.y() - panelTop();
                return true;
            }
            if (isSearchAt(event.x(), event.y())) {
                searchFocused = true;
                showSearchHistory = true;
                return true;
            }
            List<String> history = SearchHistory.INSTANCE.recent();
            if (showSearchHistory && event.x() >= searchX()
                    && event.x() <= searchX() + searchWidth()
                    && event.y() >= searchY() + 30
                    && event.y() <= searchY() + 30 + history.size() * 28) {
                int index = (int) ((event.y() - searchY() - 30) / 28);
                if (index >= 0 && index < history.size()) {
                    searchQuery = history.get(index);
                    searchFocused = false;
                    showSearchHistory = false;
                    compactPage = 0;
                    rebuildNexusWidgets();
                }
                return true;
            }
            if (inCategoryNavigation(event.x(), event.y())) {
                categorySwipeActive = true;
                categorySwipeStartX = categorySwipeLastX = event.x();
                categorySwipeStartY = categorySwipeLastY = event.y();
                categorySwipeStartIndex = selectedCategory.ordinal();
                return true;
            }
            searchFocused = false;
            showSearchHistory = false;
            for (StyledButton button : styledButtons) {
                if (button.kind() != ButtonKind.MODULE) continue;
                if (event.x() >= button.x() && event.x() <= button.x() + button.width()
                        && event.y() >= button.y() && event.y() <= button.y() + button.height()) {
                    longPressModule = modules.find(button.label()).orElse(null);
                    longPressStartedAt = System.nanoTime();
                    longPressStartX = (int) event.x();
                    longPressStartY = (int) event.y();
                    longPressTriggered = false;
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (draggingPanel && event.button() == GLFW.GLFW_MOUSE_BUTTON_1) {
            panelOffsetX = (int) Math.round(event.x() - panelDragOffsetX - (width - panelWidth()) / 2.0);
            panelOffsetY = (int) Math.round(event.y() - panelDragOffsetY - (height - panelHeight()) / 2.0);
            panelOffsetX = Math.max(-width / 2, Math.min(width / 2, panelOffsetX));
            panelOffsetY = Math.max(-height / 2, Math.min(height / 2, panelOffsetY));
            return true;
        }
        if (categorySwipeActive) {
            categorySwipeLastX = event.x();
            categorySwipeLastY = event.y();
            return true;
        }
        if (longPressModule != null) {
            if (Math.abs(event.x() - longPressStartX) > 6
                    || Math.abs(event.y() - longPressStartY) > 6) {
                longPressModule = null;
                longPressTriggered = false;
            }
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingPanel && event.button() == GLFW.GLFW_MOUSE_BUTTON_1) {
            draggingPanel = false;
            rebuildNexusWidgets();
            return true;
        }
        if (categorySwipeActive) {
            categorySwipeActive = false;
            finishCategorySwipe(categorySwipeLastX, categorySwipeLastY);
            return true;
        }
        if (longPressModule != null) {
            updateLongPress();
            Module released = longPressModule;
            longPressModule = null;
            if (!longPressTriggered && released != null) {
                selectedModule = released;
                boolean previous = released.isEnabled();
                released.toggle();
                toggleTransitions.put(released.name(),
                        new ToggleTransition(previous, released.isEnabled(), System.nanoTime()));
                modules.saveSettings();
                rebuildNexusWidgets();
            }
            longPressTriggered = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (searchFocused && event.isAllowedChatCharacter() && searchQuery.length() < 32) {
            searchQuery += event.codepointAsString();
            showSearchHistory = false;
            compactPage = 0;
            rebuildNexusWidgets();
            searchFocused = true;
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (searchFocused && (event.key() == GLFW.GLFW_KEY_ENTER
                || event.key() == GLFW.GLFW_KEY_KP_ENTER)) {
            SearchHistory.INSTANCE.add(searchQuery);
            searchFocused = false;
            showSearchHistory = false;
            return true;
        }
        if (searchFocused && event.key() == GLFW.GLFW_KEY_BACKSPACE) {
            if (!searchQuery.isEmpty()) {
                searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
                compactPage = 0;
                rebuildNexusWidgets();
                searchFocused = true;
            }
            return true;
        }
        if (searchFocused && event.key() == GLFW.GLFW_KEY_ESCAPE) {
            searchFocused = false;
            showSearchHistory = false;
            return true;
        }
        return super.keyPressed(event);
    }

    private String categoryIcon(ModuleCategory category) {
        return switch (category) {
            case COMBAT -> "⚔";
            case MOVEMENT -> "🏃";
            case VISUALS -> "👁";
            case PLAYER -> "◉";
            case WORLD -> "◎";
            case HUD -> "▣";
            case MISC -> "🧪";
        };
    }

    private String compactCategoryLabel(ModuleCategory category) {
        return categoryIcon(category) + " " + switch (category) {
            case COMBAT -> "COM";
            case MOVEMENT -> "MOVE";
            case VISUALS -> "VIS";
            case PLAYER -> "PLY";
            case WORLD -> "WORLD";
            case HUD -> "HUD";
            case MISC -> "MISC";
        };
    }

    private void rebuildNexusWidgets() {
        syncTheme();
        clearWidgets();
        styledButtons.clear();
        transitionStartedAtNanos = System.nanoTime();

        int left = panelLeft();
        int top = panelTop();

        addStyledButton("RESET", left + panelWidth() - 110, top + 10, 64, 28,
                ButtonKind.ACTION, false, DANGER, this::panicModules);
        addStyledButton("×", left + panelWidth() - 40, top + 8, 32, 30,
                ButtonKind.ACTION, false, accent(),
                () -> Minecraft.getInstance().setScreen(null));

        if (compactLayout()) {
            int navX = left + 10;
            int navY = top + 42;
            int navWidth = Math.max(1, (panelWidth() - 20) / ModuleCategory.values().length);
            for (ModuleCategory category : ModuleCategory.values()) {
                ModuleCategory target = category;
                addStyledButton(compactCategoryLabel(category),
                        navX, navY, navWidth - 2, 28, ButtonKind.NAV,
                        selectedCategory == category, accent(), () -> {
                            selectedCategory = target;
                            selectedModule = null;
                            movementSettings = false;
                            compactPage = 0;
                            targetHudSettings = false;
                            mobEspSettings = false;
                            killAuraSettings = false;
                            mobRadarSettings = false;
                            genericModuleSettings = false;
                            ensureSelectedModule();
                            rebuildNexusWidgets();
                        });
                navX += navWidth;
            }
        } else {
            int navX = left + 12;
            int navY = top + 76;
            int navWidth = Math.max(72, sidebarWidth() - 24);

            for (ModuleCategory category : ModuleCategory.values()) {
                ModuleCategory target = category;
                addStyledButton(categoryIcon(category) + "  " + category.title().toUpperCase(Locale.ROOT),
                        navX, navY, navWidth, 28, ButtonKind.NAV,
                        selectedCategory == category, accent(), () -> {
                            selectedCategory = target;
                            selectedModule = null;
                            movementSettings = false;
                            targetHudSettings = false;
                            mobEspSettings = false;
                            killAuraSettings = false;
                            mobRadarSettings = false;
                            ensureSelectedModule();
                            rebuildNexusWidgets();
                        });
                navY += 35;
            }
        }

        int categoryY = categoryHeaderY(top);
        addStyledButton(categoryCollapsed() ? "▼" : "▲", contentLeft(),
                categoryY, 28, 28, ButtonKind.ACTION, categoryCollapsed(), accent(), () -> {
                    NexusUiState.toggle(selectedCategory.name());
                    rebuildNexusWidgets();
                });
        addStyledButton("RESET CAT", Math.max(contentLeft() + 32,
                        contentLeft() + contentWidth() - 92),
                categoryY, 88, 28, ButtonKind.ACTION, false, DANGER,
                () -> NexusChatCommands.armResetCategory(selectedCategory));

        if (targetHudSettings) {
            addTargetHudSettingsWidgets(top);
        } else if (mobEspSettings) {
            addMobEspSettingsWidgets(top);
        } else if (killAuraSettings) {
            addKillAuraSettingsWidgets(top);
        } else if (autoEatSettings) {
            addAutoEatSettingsWidgets(top);
        } else if (mobRadarSettings) {
            addMobRadarSettingsWidgets(top);
        } else if (movementSettings) {
            addMovementSettingsWidgets(top);
        } else if (genericModuleSettings) {
            addGenericSettingsWidgets(top);
        } else {
            addModuleGridWidgets(top);
            addDetailsWidgets(top);
        }

        if (compactLayout() && !targetHudSettings && !mobEspSettings
                && !killAuraSettings && !autoEatSettings && !mobRadarSettings
                && !movementSettings && !genericModuleSettings) {
            int footerY = top + panelHeight() - 31;
            int gap = 2;
            int controlWidth = Math.max(28, (panelWidth() - 20 - gap * 8) / 9);
            int x = left + 10;
            addStyledButton("PREV", x, footerY, controlWidth, 28,
                    ButtonKind.ACTION, compactPage > 0, accent(), () -> {
                        compactPage = Math.max(0, compactPage - 1);
                        rebuildNexusWidgets();
                    });
            x += controlWidth + gap;
            addStyledButton("NEXT", x, footerY, controlWidth, 28,
                    ButtonKind.ACTION, false, accent(), () -> {
                        compactPage++;
                        rebuildNexusWidgets();
                    });
            x += controlWidth + gap;
            addStyledButton(enabledOnly ? "ALL" : "ON", x, footerY, controlWidth, 28,
                    ButtonKind.ACTION, enabledOnly, accent(), () -> {
                        enabledOnly = !enabledOnly;
                        compactPage = 0;
                        rebuildNexusWidgets();
                    });
            x += controlWidth + gap;
            addStyledButton("THEME", x, footerY, controlWidth, 28,
                    ButtonKind.ACTION, false, accent(), () -> {
                        ThemeManager.Theme[] themes = ThemeManager.Theme.values();
                        ThemeManager.INSTANCE.setTheme(themes[
                                (ThemeManager.INSTANCE.current().ordinal() + 1) % themes.length
                        ]);
                        rebuildNexusWidgets();
                    });
            x += controlWidth + gap;
            addStyledButton("PROF", x, footerY, controlWidth, 28,
                    ButtonKind.ACTION, false, accent(), this::applyNextProfile);
            x += controlWidth + gap;
            addStyledButton("SAVE", x, footerY, controlWidth, 28,
                    ButtonKind.ACTION, false, accent(), this::saveQuickProfile);
            x += controlWidth + gap;
            addStyledButton("LOAD", x, footerY, controlWidth, 28,
                    ButtonKind.ACTION, false, accent(), this::loadQuickProfile);
            x += controlWidth + gap;
            addStyledButton("TOOLS", x, footerY, controlWidth, 28,
                    ButtonKind.ACTION, false, accent(), this::openTools);
            x += controlWidth + gap;
            addStyledButton("DUP", x, footerY, controlWidth, 28,
                    ButtonKind.ACTION, false, accent(), this::duplicateCurrentProfile);
        } else if (!compactLayout()) {
            int footerY = top + panelHeight() - 35;
            int gap = 4;
            int controlWidth = Math.max(32, (contentWidth() - gap * 6) / 7);
            int x = contentLeft();
            addStyledButton(enabledOnly ? "ALL" : "FILTER", x, footerY,
                    controlWidth, 28, ButtonKind.ACTION, enabledOnly, accent(), () -> {
                        enabledOnly = !enabledOnly;
                        ensureSelectedModule();
                        rebuildNexusWidgets();
                    });
            x += controlWidth + gap;
            addStyledButton("PROFILE", x, footerY, controlWidth, 28,
                    ButtonKind.ACTION, false, accent(), this::applyNextProfile);
            x += controlWidth + gap;
            addStyledButton("SAVE", x, footerY, controlWidth, 28,
                    ButtonKind.ACTION, false, accent(), this::saveQuickProfile);
            x += controlWidth + gap;
            addStyledButton("LOAD", x, footerY, controlWidth, 28,
                    ButtonKind.ACTION, false, accent(), this::loadQuickProfile);
            x += controlWidth + gap;
            addStyledButton("KEYS", x, footerY, controlWidth, 28,
                    ButtonKind.ACTION, false, accent(), this::openKeybinds);
            x += controlWidth + gap;
            addStyledButton("TOOLS", x, footerY, controlWidth, 28,
                    ButtonKind.ACTION, false, accent(), this::openTools);
            x += controlWidth + gap;
            addStyledButton("DUP", x, footerY, controlWidth, 28,
                    ButtonKind.ACTION, false, accent(), this::duplicateCurrentProfile);
        }
    }

    private void addModuleGridWidgets(int top) {
        if (categoryCollapsed()) return;
        String query = searchQuery.toLowerCase(Locale.ROOT).trim();
        List<Module> visible = modules.byCategory(selectedCategory).stream()
                .filter(module -> !enabledOnly || module.isEnabled())
                .filter(module -> query.isEmpty()
                        || module.name().toLowerCase(Locale.ROOT).contains(query)
                        || module.description().toLowerCase(Locale.ROOT).contains(query))
                .toList();

        int startX = contentLeft();
        int startY = top + (compactLayout() ? 140 : 110);
        int columns = contentWidth() >= (compactLayout() ? 300 : 360) ? 2 : 1;
        int gap = compactLayout() ? 6 : 9;
        int cellWidth = Math.max(72, (contentWidth() - (columns - 1) * gap) / columns);
        int rowHeight = compactLayout() ? 34 : 39;
        int cellHeight = compactLayout() ? 28 : 32;

        int startIndex = 0;
        int endIndex = visible.size();
        if (compactLayout()) {
            int visibleRows = Math.max(1, (panelHeight() - 171) / rowHeight);
            int pageSize = Math.max(1, visibleRows * columns);
            int pageCount = Math.max(1, (visible.size() + pageSize - 1) / pageSize);
            compactPage = Math.max(0, Math.min(compactPage, pageCount - 1));
            startIndex = compactPage * pageSize;
            endIndex = Math.min(visible.size(), startIndex + pageSize);
        } else {
            compactPage = 0;
        }

        for (int i = startIndex; i < endIndex; i++) {
            Module module = visible.get(i);
            int localIndex = i - startIndex;
            int column = localIndex % columns;
            int row = localIndex / columns;
            int x = startX + column * (cellWidth + gap);
            int y = startY + row * rowHeight;

            addStyledButton(module.name(), x, y, cellWidth, cellHeight,
                    ButtonKind.MODULE, module.isEnabled(), accent(), () -> {
                        selectedModule = module;
                        boolean previous = module.isEnabled();
                        module.toggle();
                        toggleTransitions.put(module.name(),
                                new ToggleTransition(previous, module.isEnabled(), System.nanoTime()));
                        modules.saveSettings();
                        ToastManager.INSTANCE.push(module.name() + " → "
                                + (module.isEnabled() ? "ON" : "OFF"));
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

        if (compactLayout()) {
            if (hasSettingsPage(selectedModule)) {
                addStyledButton("CFG", panelLeft() + panelWidth() - 48, top + 13,
                        36, 28, ButtonKind.ACTION, false, accent(),
                        this::openSelectedSettings);
            }
            return;
        }

        int x = detailsLeft() + 12;
        int buttonWidth = Math.max(90, panelLeft() + panelWidth() - x - 24);

        addStyledButton(selectedModule.isEnabled() ? "DISABLE MODULE" : "ENABLE MODULE",
                x, top + panelHeight() - 91, buttonWidth, 28,
                ButtonKind.ACTION, selectedModule.isEnabled(), accent(), () -> {
                    selectedModule.toggle();
                    modules.saveSettings();
                    rebuildNexusWidgets();
                });

        if (selectedModule.name().equalsIgnoreCase("Target HUD")) {
            addStyledButton("HUD SETTINGS", x, top + panelHeight() - 57,
                    buttonWidth, 28, ButtonKind.ACTION, false, accent(), () -> {
                        targetHudSettings = true;
                        mobEspSettings = false;
                        rebuildNexusWidgets();
                    });
        } else if (selectedModule.name().equalsIgnoreCase("Mob ESP")
                || selectedModule.name().equalsIgnoreCase("Player ESP")) {
            addStyledButton("ESP SETTINGS", x, top + panelHeight() - 57,
                    buttonWidth, 28, ButtonKind.ACTION, false, accent(), () -> {
                        mobEspSettings = true;
                        targetHudSettings = false;
                        killAuraSettings = false;
                        rebuildNexusWidgets();
                    });
        } else if (selectedModule.name().equalsIgnoreCase("KillAura")) {
            addStyledButton("KILLAURA SETTINGS", x, top + panelHeight() - 57,
                    buttonWidth, 28, ButtonKind.ACTION, false, accent(), () -> {
                        killAuraSettings = true;
                        targetHudSettings = false;
                        mobEspSettings = false;
                        mobRadarSettings = false;
                        rebuildNexusWidgets();
                    });
        } else if (selectedModule.name().equalsIgnoreCase("Auto Eat")) {
            addStyledButton("AUTO EAT SETTINGS", x, top + panelHeight() - 57,
                    buttonWidth, 28, ButtonKind.ACTION, false, accent(), () -> {
                        autoEatSettings = true;
                        genericModuleSettings = false;
                        rebuildNexusWidgets();
                    });
        } else if (selectedModule.name().equalsIgnoreCase("Mob Radar")) {
            addStyledButton("RADAR SETTINGS", x, top + panelHeight() - 57,
                    buttonWidth, 28, ButtonKind.ACTION, false, accent(), () -> {
                        mobRadarSettings = true;
                        targetHudSettings = false;
                        mobEspSettings = false;
                        killAuraSettings = false;
                        rebuildNexusWidgets();
                    });
        } else if (selectedModule.name().equalsIgnoreCase("Spider")
                || selectedModule.name().equalsIgnoreCase("NoClip")) {
            addStyledButton("MOVEMENT SETTINGS", x, top + panelHeight() - 57,
                    buttonWidth, 28, ButtonKind.ACTION, false, accent(),
                    this::openSelectedSettings);
        }
    }

    private boolean hasSettingsPage(Module module) {
        String name = module.name();
        return name.equalsIgnoreCase("Target HUD")
                || name.equalsIgnoreCase("Mob ESP")
                || name.equalsIgnoreCase("Player ESP")
                || name.equalsIgnoreCase("KillAura")
                || name.equalsIgnoreCase("Mob Radar")
                || name.equalsIgnoreCase("Auto Eat")
                || name.equalsIgnoreCase("Spider")
                || name.equalsIgnoreCase("NoClip");
    }

    private void openSelectedSettings() {
        if (selectedModule == null) return;
        targetHudSettings = selectedModule.name().equalsIgnoreCase("Target HUD");
        mobEspSettings = selectedModule.name().equalsIgnoreCase("Mob ESP")
                || selectedModule.name().equalsIgnoreCase("Player ESP");
        killAuraSettings = selectedModule.name().equalsIgnoreCase("KillAura");
        mobRadarSettings = selectedModule.name().equalsIgnoreCase("Mob Radar");
        autoEatSettings = selectedModule.name().equalsIgnoreCase("Auto Eat");
        movementSettings = selectedModule.name().equalsIgnoreCase("Spider")
                || selectedModule.name().equalsIgnoreCase("NoClip");
        genericModuleSettings = !targetHudSettings && !mobEspSettings
                && !killAuraSettings && !autoEatSettings && !mobRadarSettings && !movementSettings;
        rebuildNexusWidgets();
    }

    private void addTargetHudSettingsWidgets(int top) {
        TargetInspectorModule hud = NexusClient.TARGET_HUD;
        int x = compactLayout() ? contentLeft() + 8 : detailsLeft() + 12;
        int buttonX = compactLayout()
                ? contentLeft() + contentWidth() - 74
                : x + Math.max(108, detailsWidth() - 91);
        int row1 = top + (compactLayout() ? 80 : 136);
        int row2 = top + (compactLayout() ? 104 : 180);
        int row3 = top + (compactLayout() ? 128 : 224);
        int row4 = top + (compactLayout() ? 128 : 268);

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

        addStyledButton("CHANGE", buttonX, row3, 68, 28,
                ButtonKind.ACTION, false, accent(), () -> {
                    TargetInspectorModule.TargetSort[] values =
                            TargetInspectorModule.TargetSort.values();
                    hud.setSort(values[(hud.getSort().ordinal() + 1) % values.length]);
                    rebuildNexusWidgets();
                });
        if (compactLayout()) {
            addStyledButton("ANCHOR", buttonX + 36, row3, 68, 28,
                    ButtonKind.ACTION, false, accent(), () -> {
                        hud.setHudAnchor(hud.getHudAnchor().next());
                        rebuildNexusWidgets();
                    });
        } else {
            addStyledButton("CHANGE", buttonX, row4, 68, 28,
                    ButtonKind.ACTION, false, accent(), () -> {
                        hud.setHudAnchor(hud.getHudAnchor().next());
                        rebuildNexusWidgets();
                    });
        }

        int bottomY = top + panelHeight() - (compactLayout() ? 26 : 92);
        addStyledButton("RESET", x, bottomY, compactLayout() ? 48 : 58, 28,
                ButtonKind.ACTION, false, accent(), () -> {
                    hud.resetSettings();
                    rebuildNexusWidgets();
                });
        addStyledButton("EDITOR", x + (compactLayout() ? 52 : 64), bottomY,
                compactLayout() ? 56 : 70, 28,
                ButtonKind.ACTION, false, accent(), () ->
                        Minecraft.getInstance().setScreen(
                                new HudEditorScreen(hud, () ->
                                        Minecraft.getInstance().setScreen(
                                                new NexusScreen(modules)))));
        addStyledButton("SAVE", x, bottomY + 33, 58, 28,
                ButtonKind.ACTION, false, accent(), hud::saveSettings);
        addStyledButton("BACK", x + 64, bottomY + 33, 70, 28,
                ButtonKind.ACTION, false, accent(), () -> {
                    targetHudSettings = false;
                    rebuildNexusWidgets();
                });
    }

    private void addMobEspSettingsWidgets(int top) {
        int x = compactLayout() ? contentLeft() + 8 : detailsLeft() + 12;
        int buttonX = compactLayout()
                ? contentLeft() + contentWidth() - 74
                : x + Math.max(108, detailsWidth() - 94);
        int row1 = top + (compactLayout() ? 82 : 140);

        addSettingButton("-", buttonX, row1, () -> {
            EspRenderer.setRange(EspRenderer.getRange() - 4);
            rebuildNexusWidgets();
        });
        addSettingButton("+", buttonX + 34, row1, () -> {
            EspRenderer.setRange(EspRenderer.getRange() + 4);
            rebuildNexusWidgets();
        });

        if (compactLayout()) {
            int toggleWidth = Math.max(95, (contentWidth() - 30) / 2);
            int secondX = x + toggleWidth + 8;
            addToggleButton("BOXES", x, top + 108, EspRenderer.showBoxes(),
                    () -> EspRenderer.setShowBoxes(!EspRenderer.showBoxes()));
            addToggleButton("NAMES", secondX, top + 108, EspRenderer.showNames(),
                    () -> EspRenderer.setShowNames(!EspRenderer.showNames()));
            addToggleButton("HEALTH", x, top + 136, EspRenderer.showHealthBars(),
                    () -> EspRenderer.setShowHealthBars(!EspRenderer.showHealthBars()));
            addToggleButton("TRACERS", secondX, top + 136, EspRenderer.showTracers(),
                    () -> EspRenderer.setShowTracers(!EspRenderer.showTracers()));
            addToggleButton("FILL", x, top + 164, EspRenderer.showFilledBoxes(),
                    () -> EspRenderer.setShowFilledBoxes(!EspRenderer.showFilledBoxes()));
            addToggleButton("DIST", secondX, top + 164, EspRenderer.showDistance(),
                    () -> EspRenderer.setShowDistance(!EspRenderer.showDistance()));
            addToggleButton("THROUGH WALLS", x, top + 192, EspRenderer.isThroughWalls(),
                    () -> EspRenderer.setThroughWalls(!EspRenderer.isThroughWalls()));
        } else {
            int rowGap = 38;
            addToggleButton("BOXES", x, top + 190, EspRenderer.showBoxes(),
                    () -> EspRenderer.setShowBoxes(!EspRenderer.showBoxes()));
            addToggleButton("NAMES + DISTANCE", x, top + 190 + rowGap,
                    EspRenderer.showNames(),
                    () -> EspRenderer.setShowNames(!EspRenderer.showNames()));
            addToggleButton("HEALTH BARS", x, top + 190 + rowGap * 2,
                    EspRenderer.showHealthBars(),
                    () -> EspRenderer.setShowHealthBars(!EspRenderer.showHealthBars()));
            addToggleButton("TRACERS", x, top + 190 + rowGap * 3,
                    EspRenderer.showTracers(),
                    () -> EspRenderer.setShowTracers(!EspRenderer.showTracers()));
            addToggleButton("FILLED BOXES", x, top + 190 + rowGap * 4,
                    EspRenderer.showFilledBoxes(),
                    () -> EspRenderer.setShowFilledBoxes(!EspRenderer.showFilledBoxes()));
            addToggleButton("DISTANCE LABELS", x, top + 190 + rowGap * 5,
                    EspRenderer.showDistance(),
                    () -> EspRenderer.setShowDistance(!EspRenderer.showDistance()));
            addToggleButton("THROUGH WALLS • LOCAL ONLY", x, top + 190 + rowGap * 6,
                    EspRenderer.isThroughWalls(),
                    () -> EspRenderer.setThroughWalls(!EspRenderer.isThroughWalls()));
        }

        int actionY = top + panelHeight() - (compactLayout() ? 26 : 92);
        addStyledButton("COLOR", x, actionY, compactLayout() ? 62 : 108, 28,
                ButtonKind.ACTION, false, EspRenderer.getColor(), () -> {
                    EspRenderer.nextColor();
                    rebuildNexusWidgets();
                });
        addStyledButton("BACK", x + (compactLayout() ? 70 : 116), actionY,
                compactLayout() ? 56 : 72, 28, ButtonKind.ACTION, false, accent(), () -> {
                    mobEspSettings = false;
                    rebuildNexusWidgets();
                });
    }

    private void addKillAuraSettingsWidgets(int top) {
        KillAuraModule aura = NexusClient.KILLAURA;
        int x = compactLayout() ? contentLeft() + 8 : detailsLeft() + 12;
        int buttonX = compactLayout()
                ? contentLeft() + contentWidth() - 74
                : x + Math.max(108, detailsWidth() - 91);

        int rangeY = top + (compactLayout() ? 80 : 136);
        int fovY = top + (compactLayout() ? 108 : 180);
        int cpsY = top + (compactLayout() ? 136 : 224);
        int sortY = compactLayout() ? cpsY : top + 268;

        addSettingButton("-", buttonX, rangeY, () -> {
            aura.setRange(aura.getRange() - 0.5F);
            rebuildNexusWidgets();
        });
        addSettingButton("+", buttonX + 34, rangeY, () -> {
            aura.setRange(aura.getRange() + 0.5F);
            rebuildNexusWidgets();
        });
        addSettingButton("-", buttonX, fovY, () -> {
            aura.setFov(aura.getFov() - 10.0F);
            rebuildNexusWidgets();
        });
        addSettingButton("+", buttonX + 34, fovY, () -> {
            aura.setFov(aura.getFov() + 10.0F);
            rebuildNexusWidgets();
        });
        addSettingButton("-", buttonX, cpsY, () -> {
            aura.setCps(aura.getCps() - 1);
            rebuildNexusWidgets();
        });
        addSettingButton("+", buttonX + 34, cpsY, () -> {
            aura.setCps(aura.getCps() + 1);
            rebuildNexusWidgets();
        });

        addStyledButton("SORT: " + aura.getSort().name(), x, sortY, 104, 28,
                ButtonKind.ACTION, false, accent(), () -> {
                    TargetSelector.TargetSort[] values = TargetSelector.TargetSort.values();
                    aura.setSort(values[(aura.getSort().ordinal() + 1) % values.length]);
                    rebuildNexusWidgets();
                });

        if (compactLayout()) {
            int toggleWidth = Math.max(88, (contentWidth() - 30) / 2);
            int secondX = x + toggleWidth + 8;
            int rowA = top + 168;
            int rowB = top + 198;
            int rowC = top + 228;
            int rowD = top + 258;

            addToggleButton("PLAYERS", x, rowA, aura.isTargetPlayers(),
                    () -> aura.setTargetPlayers(!aura.isTargetPlayers()));
            addToggleButton("MOBS", secondX, rowA, aura.isTargetMobs(),
                    () -> aura.setTargetMobs(!aura.isTargetMobs()));
            addToggleButton("ROTATE", x, rowB, aura.isRotate(),
                    () -> aura.setRotate(!aura.isRotate()));
            addToggleButton("SMOOTH", secondX, rowB, aura.isSmoothRotation(),
                    () -> aura.setSmoothRotation(!aura.isSmoothRotation()));
            addToggleButton("ATTACK", x, rowC, aura.isAttack(),
                    () -> aura.setAttack(!aura.isAttack()));
            addToggleButton("MULTI", secondX, rowC, aura.isMultiTarget(),
                    () -> aura.setMultiTarget(!aura.isMultiTarget()));
            addToggleButton("CRITS", x, rowD, aura.isSmartCrits(),
                    () -> aura.setSmartCrits(!aura.isSmartCrits()));
            addToggleButton("AUTO JUMP", secondX, rowD, aura.isAutoJumpForCriticals(),
                    () -> aura.setAutoJumpForCriticals(!aura.isAutoJumpForCriticals()));
        } else {
            int firstToggleY = top + 306;
            int gap = 34;
            int toggleWidth = Math.max(72, (detailsWidth() - 44) / 2);
            int secondToggleX = x + toggleWidth + 8;
            addToggleButton("PLAYERS", x, firstToggleY, toggleWidth, aura.isTargetPlayers(),
                    () -> aura.setTargetPlayers(!aura.isTargetPlayers()));
            addToggleButton("MOBS", secondToggleX, firstToggleY, toggleWidth, aura.isTargetMobs(),
                    () -> aura.setTargetMobs(!aura.isTargetMobs()));
            addToggleButton("ROTATE", x, firstToggleY + gap, toggleWidth, aura.isRotate(),
                    () -> aura.setRotate(!aura.isRotate()));
            addToggleButton("SMOOTH", secondToggleX, firstToggleY + gap, toggleWidth,
                    aura.isSmoothRotation(), () -> aura.setSmoothRotation(!aura.isSmoothRotation()));
            addToggleButton("ATTACK", x, firstToggleY + gap * 2, toggleWidth, aura.isAttack(),
                    () -> aura.setAttack(!aura.isAttack()));
            addToggleButton("MULTI", secondToggleX, firstToggleY + gap * 2, toggleWidth,
                    aura.isMultiTarget(), () -> aura.setMultiTarget(!aura.isMultiTarget()));
            addToggleButton("SMART CRITS", x, firstToggleY + gap * 3, toggleWidth,
                    aura.isSmartCrits(), () -> aura.setSmartCrits(!aura.isSmartCrits()));
            addToggleButton("AUTO JUMP", secondToggleX, firstToggleY + gap * 3, toggleWidth,
                    aura.isAutoJumpForCriticals(),
                    () -> aura.setAutoJumpForCriticals(!aura.isAutoJumpForCriticals()));
        }

        int bottomY = top + panelHeight() - (compactLayout() ? 26 : 92);
        addStyledButton("RESET", x, bottomY, 58, 28,
                ButtonKind.ACTION, false, accent(), aura::resetSettings);
        addStyledButton("SAVE", x + 66, bottomY, 58, 28,
                ButtonKind.ACTION, false, accent(), aura::saveSettings);
        addStyledButton("BACK", x + 132, bottomY, 70, 28,
                ButtonKind.ACTION, false, accent(), () -> {
                    killAuraSettings = false;
                    rebuildNexusWidgets();
                });
    }

    private void addAutoEatSettingsWidgets(int top) {
        int x = compactLayout() ? contentLeft() + 8 : detailsLeft() + 12;
        int buttonX = compactLayout()
                ? contentLeft() + contentWidth() - 74
                : x + Math.max(108, detailsWidth() - 91);
        int row = top + (compactLayout() ? 94 : 154);

        addSettingButton("-", buttonX, row, () -> {
            NexusClient.AUTO_EAT.setHungerThreshold(
                    NexusClient.AUTO_EAT.getHungerThreshold() - 1);
            rebuildNexusWidgets();
        });
        addSettingButton("+", buttonX + 34, row, () -> {
            NexusClient.AUTO_EAT.setHungerThreshold(
                    NexusClient.AUTO_EAT.getHungerThreshold() + 1);
            rebuildNexusWidgets();
        });

        int bottomY = top + panelHeight() - (compactLayout() ? 26 : 92);
        addStyledButton("RESET", x, bottomY, 58, 28,
                ButtonKind.ACTION, false, accent(), () -> {
                    NexusClient.AUTO_EAT.resetSettings();
                    rebuildNexusWidgets();
                });
        addStyledButton("BACK", x + 66, bottomY, 72, 28,
                ButtonKind.ACTION, false, accent(), () -> {
                    autoEatSettings = false;
                    rebuildNexusWidgets();
                });
    }

    private void addMobRadarSettingsWidgets(int top) {
        int x = compactLayout() ? contentLeft() + 8 : detailsLeft() + 12;
        int buttonX = compactLayout()
                ? contentLeft() + contentWidth() - 74
                : x + Math.max(108, detailsWidth() - 91);
        int row1 = top + (compactLayout() ? 86 : 142);
        int row2 = top + (compactLayout() ? 116 : 190);

        addSettingButton("-", buttonX, row1, () -> {
            MobRadarRenderer.setRange(MobRadarRenderer.getRange() - 4);
            rebuildNexusWidgets();
        });
        addSettingButton("+", buttonX + 34, row1, () -> {
            MobRadarRenderer.setRange(MobRadarRenderer.getRange() + 4);
            rebuildNexusWidgets();
        });
        addSettingButton("-", buttonX, row2, () -> {
            MobRadarRenderer.setSize(MobRadarRenderer.getSize() - 4);
            rebuildNexusWidgets();
        });
        addSettingButton("+", buttonX + 34, row2, () -> {
            MobRadarRenderer.setSize(MobRadarRenderer.getSize() + 4);
            rebuildNexusWidgets();
        });

        addToggleButton("DISTANCE LABELS", x, top + (compactLayout() ? 148 : 238),
                MobRadarRenderer.showDistance(),
                () -> MobRadarRenderer.setShowDistance(!MobRadarRenderer.showDistance()));

        int bottomY = top + panelHeight() - (compactLayout() ? 26 : 92);
        addStyledButton("RESET", x, bottomY, 58, 28,
                ButtonKind.ACTION, false, accent(), () -> {
                    MobRadarRenderer.setRange(32);
                    MobRadarRenderer.setSize(48);
                    MobRadarRenderer.setShowDistance(true);
                    rebuildNexusWidgets();
                });
        addStyledButton("BACK", x + (compactLayout() ? 66 : 72), bottomY,
                compactLayout() ? 60 : 72, 28, ButtonKind.ACTION, false, accent(), () -> {
                    mobRadarSettings = false;
                    rebuildNexusWidgets();
                });
    }

    private void addToggleButton(String label, int x, int y, boolean active, Runnable action) {
        int width = compactLayout()
                ? Math.max(88, (contentWidth() - 30) / 2)
                : Math.max(115, detailsWidth() - 36);
        addToggleButton(label, x, y, width, active, action);
    }

    private void addToggleButton(String label, int x, int y, int width,
                                 boolean active, Runnable action) {
        addStyledButton(label + (active ? "  ON" : "  OFF"),
                x, y, width, 28,
                ButtonKind.ACTION, active, accent(), () -> {
                    action.run();
                    rebuildNexusWidgets();
                });
    }

    private void addSettingButton(String label, int x, int y, Runnable action) {
        addStyledButton(label, x, y, 30, 28,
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
        long now = System.nanoTime();
        for (StyledButton button : styledButtons) {
            boolean hovered = mouseX >= button.x() && mouseX <= button.x() + button.width()
                    && mouseY >= button.y() && mouseY <= button.y() + button.height();
            float progress = animationProgress(button.sequence());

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
                Module moduleForLabel = modules.find(button.label()).orElse(null);
                String renderedLabel = button.label()
                        + (moduleForLabel != null && moduleForLabel.isModified() ? " ★" : "");
                graphics.text(font, fit(renderedLabel, textWidth),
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
        try {
        syncTheme();
        super.extractBackground(graphics, mouseX, mouseY, partialTick);

        int left = panelLeft();
        int top = panelTop();
        int right = left + panelWidth();
        int bottom = top + panelHeight();
        int sidebarRight = left + sidebarWidth();
        int details = detailsLeft();

        graphics.fill(0, 0, width, height, 0x8F05090C);
        float opacity = animationProgress(0);
        NexusUi.roundedFill(graphics, left - 4, top + 5, panelWidth() + 8,
                panelHeight() + 8, 18, NexusUi.withAlpha(0xFF000000, 0.38F * opacity));
        if (compactLayout()) {
            NexusUi.roundedBorder(graphics, left, top, panelWidth(), panelHeight(),
                    13, 1, NexusUi.withAlpha(accent(), opacity),
                    NexusUi.withAlpha(PANEL, opacity));
            NexusUi.roundedFill(graphics, left + 7, top + 72,
                    panelWidth() - 14, panelHeight() - 106, 8,
                    NexusUi.withAlpha(PANEL_DARK, opacity));
            return;
        }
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
    
        } catch (Throwable error) {
            dev.nexus.client.util.CrashGuard.record("ClickGUI background", error);
        }
    }

    @Override
    public void extractRenderState(
            GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick
    ) {
        try {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        int left = panelLeft();
        int top = panelTop();
        int right = left + panelWidth();
        int bottom = top + panelHeight();

        drawStyledButtons(graphics, mouseX, mouseY);

        NexusUi.roundedFill(graphics, searchX(), searchY(), searchWidth(), 28, 6,
                searchFocused ? 0xFF233B32 : PANEL_LIGHT);
        graphics.text(font, fit(searchQuery.isEmpty() ? "SEARCH MODULES…" : searchQuery,
                searchWidth() - 14), searchX() + 7, searchY() + 8,
                searchFocused ? accent() : MUTED, true);

        graphics.text(font, "N", left + 12, top + 14, accent(), true);
        graphics.text(font, "NEXUS CLIENT", left + 34, top + 14, TEXT, true);
        if (compactLayout()) {
            graphics.text(font, "RSHIFT",
                    left + panelWidth() - 112, top + 15, MUTED, false);
            graphics.text(font, (categoryCollapsed() ? "▼ " : "▲ ")
                            + selectedCategory.title().toUpperCase(Locale.ROOT),
                    contentLeft() + 32, top + 107, accent(), true);
            if (selectedModule != null && !targetHudSettings && !mobEspSettings
                    && !killAuraSettings && !autoEatSettings && !movementSettings) {
                graphics.text(font, fit(selectedModule.name() + "  •  "
                        + (selectedModule.isEnabled() ? "ON" : "OFF"), contentWidth()),
                        contentLeft(), top + 58, TEXT, false);
            }
        } else {
            graphics.text(font, "LOCAL WORLD  •  BUILD " + NexusClient.VERSION + "",
                    contentLeft(), top + 18, MUTED, false);
            graphics.text(font, "MODULE LIBRARY", contentLeft(), top + 67, TEXT, true);
            graphics.text(font, (categoryCollapsed() ? "▼ " : "▲ ")
                            + selectedCategory.title().toUpperCase(Locale.ROOT),
                    contentLeft() + 32, top + 87, accent(), true);
            graphics.text(font, "NEXUS", left + 20, bottom - 91, accent(), true);
            graphics.text(font, "PERFORMANCE CLIENT", left + 20, bottom - 76, MUTED, false);
            graphics.text(font, "RSHIFT  •  CLICKGUI", left + 20, bottom - 59, MUTED, false);
        }

        if (showSearchHistory) {
            List<String> recentSearches = SearchHistory.INSTANCE.recent();
            for (int i = 0; i < recentSearches.size(); i++) {
                int rowY = searchY() + 30 + i * 28;
                NexusUi.roundedFill(graphics, searchX(), rowY, searchWidth(), 27, 4, 0xF0212D32);
                graphics.text(font, fit(recentSearches.get(i), searchWidth() - 12),
                        searchX() + 7, rowY + 9, TEXT, false);
            }
        }

        if (categoryCollapsed() && !targetHudSettings && !mobEspSettings
                && !killAuraSettings && !autoEatSettings && !mobRadarSettings
                && !movementSettings && !genericModuleSettings) {
            graphics.text(font, "CATEGORY COLLAPSED  •  tap the arrow to expand",
                    contentLeft() + 8, top + (compactLayout() ? 145 : 126), MUTED, false);
        }

        if (targetHudSettings) {
            drawTargetHudDetails(graphics, top);
        } else if (autoEatSettings) {
            drawAutoEatDetails(graphics, top);
        } else if (mobEspSettings) {
            drawMobEspDetails(graphics, top);
        } else if (killAuraSettings) {
            drawKillAuraDetails(graphics, top);
        } else if (mobRadarSettings) {
            drawMobRadarDetails(graphics, top);
        } else if (movementSettings && selectedModule != null) {
            drawMovementDetails(graphics, top);
        } else if (genericModuleSettings && selectedModule != null) {
            int x = compactLayout() ? contentLeft() + 8 : detailsLeft() + 12;
            graphics.text(font, "MODULE SETTINGS", x, top + 92, accent(), true);
            graphics.text(font, fit(selectedModule.name(), compactLayout()
                    ? contentWidth() - 16 : detailsWidth() - 28), x, top + 118, TEXT, true);
            graphics.text(font, fit(selectedModule.description(), compactLayout()
                    ? contentWidth() - 16 : detailsWidth() - 28), x, top + 142, MUTED, false);
            graphics.text(font, selectedModule.isEnabled() ? "STATUS  ON" : "STATUS  OFF",
                    x, top + 166, selectedModule.isEnabled() ? accent() : MUTED, true);
        } else if (compactLayout()) {
            if (selectedModule != null) {
                graphics.text(font, fit(selectedModule.description(), contentWidth()),
                        contentLeft(), top + 69, MUTED, false);
            }
        } else if (selectedModule != null) {
            drawModuleDetails(graphics, top);
        } else {
            graphics.text(font, "MODULE SETTINGS", detailsLeft() + 12,
                    top + 84, accent(), true);
            graphics.text(font, "No modules in this category.",
                    detailsLeft() + 12, top + 106, MUTED, false);
        }

        if (!targetHudSettings && !mobEspSettings && !killAuraSettings && !mobRadarSettings
                && !movementSettings && !genericModuleSettings
                && modules.byCategory(selectedCategory).stream()
                .filter(module -> !enabledOnly || module.isEnabled())
                .filter(module -> searchQuery.isBlank()
                        || module.name().toLowerCase(Locale.ROOT).contains(searchQuery.toLowerCase(Locale.ROOT))
                        || module.description().toLowerCase(Locale.ROOT).contains(searchQuery.toLowerCase(Locale.ROOT)))
                .toList().isEmpty()) {
            graphics.text(font, "Nothing here yet.", contentLeft() + 8,
                    top + 124, MUTED, false);
        }

        if (!compactLayout()) {
            graphics.text(font, enabledOnly ? "FILTER: ENABLED" : "FILTER: ALL MODULES",
                    contentLeft(), bottom - 29, MUTED, false);
            graphics.text(font, "QUICK TOOLS", right - 128, bottom - 29, accent(), true);
        }
    
        } catch (Throwable error) {
            dev.nexus.client.util.CrashGuard.record("ClickGUI render", error);
        }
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

        if (selectedModule.name().equalsIgnoreCase("Target HUD")) {
            graphics.text(font, "Non-player entity information", x, top + 229, MUTED, false);
        } else if (selectedModule.name().equalsIgnoreCase("Mob ESP")
                || selectedModule.name().equalsIgnoreCase("Player ESP")) {
            graphics.text(font, "VISIBLE ENTITY OVERLAY", x, top + 229, MUTED, false);
            graphics.text(font, "Player and mob filters are independent.", x, top + 244, MUTED, false);
            graphics.text(font, "FILLED BOXES  " + onOff(EspRenderer.showFilledBoxes()),
                    x, top + 262, MUTED, false);
        } else if (selectedModule.name().equalsIgnoreCase("Auto Eat")) {
            graphics.text(font, "HOTBAR FOOD HELPER", x, top + 229, MUTED, false);
            graphics.text(font, "HUNGER THRESHOLD  "
                            + NexusClient.AUTO_EAT.getHungerThreshold(),
                    x, top + 244, MUTED, false);
            graphics.text(font, "Integrated singleplayer only.",
                    x, top + 262, MUTED, false);
        } else if (selectedModule.name().equalsIgnoreCase("Mob Radar")) {
            graphics.text(font, "LOCAL MOB RADAR", x, top + 229, MUTED, false);
            graphics.text(font, "Visible non-player mobs only.", x, top + 244, MUTED, false);
            graphics.text(font, "Range and size are configurable.", x, top + 262, MUTED, false);
        } else if (selectedModule.name().equalsIgnoreCase("KillAura")) {
            KillAuraModule aura = NexusClient.KILLAURA;
            var target = aura.getLastTarget();
            graphics.text(font, "PLAYER + MOB TARGETING",
                    x, top + 229, MUTED, false);
            graphics.text(font, target == null ? "TARGET  NOT FOUND"
                            : "TARGET  " + fit(target.getDisplayName().getString(), maxWidth),
                    x, top + 244, target == null ? MUTED : accent(), true);
            graphics.text(font, String.format(Locale.ROOT,
                    "RANGE %.1f  FOV %.0f°  CPS %d",
                    aura.getRange(), aura.getFov(), aura.getCps()),
                    x, top + 262, MUTED, false);
            graphics.text(font, "Visible targets only; vanilla attack cooldown is respected.",
                    x, top + 280, MUTED, false);
        } else if (selectedModule.name().equalsIgnoreCase("Hitbox Viewer")) {
            graphics.text(font, "ENTITY HITBOX OUTLINES", x, top + 229, MUTED, false);
            graphics.text(font, "Visible non-player mobs, local world.", x, top + 244, MUTED, false);
        }
    }

    private void drawTargetHudDetails(GuiGraphicsExtractor graphics, int top) {
        TargetInspectorModule hud = NexusClient.TARGET_HUD;
        int x = compactLayout() ? contentLeft() + 8 : detailsLeft() + 12;
        if (compactLayout()) {
            graphics.text(font, String.format(Locale.ROOT,
                    "TARGET HUD  •  RANGE %.1f  •  FOV %.0f°",
                    hud.getRange(), hud.getFov()), x, top + 68, TEXT, true);
        } else {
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
    }

    private void drawMobEspDetails(GuiGraphicsExtractor graphics, int top) {
        int x = compactLayout() ? contentLeft() + 8 : detailsLeft() + 12;
        if (compactLayout()) {
            graphics.text(font, "ENTITY ESP  •  RANGE " + EspRenderer.getRange()
                    + " BLOCKS", x, top + 68, TEXT, true);
            graphics.text(font, "THROUGH WALLS  " + onOff(EspRenderer.isThroughWalls())
                    + "  •  LOCAL WORLD ONLY", x, top + 92, MUTED, false);
        } else {
            graphics.text(font, "ENTITY ESP SETTINGS", x, top + 84, TEXT, true);
            graphics.text(font, "RANGE  " + EspRenderer.getRange() + " BLOCKS",
                    x, top + 144, MUTED, false);
            graphics.text(font, "BOXES  " + onOff(EspRenderer.showBoxes()),
                    x, top + 196, MUTED, false);
            graphics.text(font, "NAMES  " + onOff(EspRenderer.showNames()),
                    x, top + 234, MUTED, false);
            graphics.text(font, "HEALTH  " + onOff(EspRenderer.showHealthBars()),
                    x, top + 272, MUTED, false);
            graphics.text(font, "TRACERS  " + onOff(EspRenderer.showTracers()),
                    x, top + 310, MUTED, false);
            graphics.text(font, "DISTANCE  " + onOff(EspRenderer.showDistance()),
                    x, top + 328, MUTED, false);
            graphics.fill(x, top + 352, x + 24, top + 358, EspRenderer.getColor());
            boolean throughWallsActive = EspRenderer.isThroughWallsEffective(Minecraft.getInstance());
            String wallStatus = !EspRenderer.isThroughWalls()
                    ? "OFF"
                    : throughWallsActive ? "ACTIVE" : "SINGLEPLAYER ONLY";
            graphics.text(font, "THROUGH WALLS  " + onOff(EspRenderer.isThroughWalls())
                            + "  •  " + wallStatus,
                    x, top + 366, throughWallsActive ? accent() : MUTED, false);
        }
    }

    private void drawKillAuraDetails(GuiGraphicsExtractor graphics, int top) {
        KillAuraModule aura = NexusClient.KILLAURA;
        int x = compactLayout() ? contentLeft() + 8 : detailsLeft() + 12;
        String targetName = aura.getLastTarget() == null
                ? "NO TARGET"
                : aura.getLastTarget().getDisplayName().getString();

        if (compactLayout()) {
            graphics.text(font, String.format(Locale.ROOT,
                    "KILLAURA  •  %.1f BLOCKS  •  %d CPS",
                    aura.getRange(), aura.getCps()), x, top + 68, TEXT, true);
            graphics.text(font, fit("TARGET  " + targetName, contentWidth() - 16),
                    x, top + 96, aura.getLastTarget() == null ? MUTED : accent(), true);
            graphics.text(font, "SMART CRITS  " + onOff(aura.isSmartCrits())
                            + "  •  AUTO JUMP  " + onOff(aura.isAutoJumpForCriticals()),
                    x, top + 124, MUTED, false);
            graphics.text(font, "INTEGRATED SINGLEPLAYER ONLY",
                    x, top + 148, MUTED, false);
        } else {
            graphics.text(font, "KILLAURA SETTINGS", x, top + 84, accent(), true);
            graphics.text(font, String.format(Locale.ROOT,
                    "RANGE  %.1f BLOCKS     FOV  %.0f°",
                    aura.getRange(), aura.getFov()), x, top + 132, MUTED, false);
            graphics.text(font, "ATTACK RATE  " + aura.getCps() + " CPS",
                    x, top + 168, MUTED, false);
            graphics.text(font, "SORT  " + aura.getSort().name(),
                    x, top + 204, MUTED, false);
            graphics.text(font, "PLAYERS  " + onOff(aura.isTargetPlayers())
                            + "     MOBS  " + onOff(aura.isTargetMobs()),
                    x, top + 240, MUTED, false);
            graphics.text(font, "ROTATION  " + onOff(aura.isRotate())
                            + "     SMOOTH  " + onOff(aura.isSmoothRotation()),
                    x, top + 276, MUTED, false);
            graphics.text(font, "AUTO ATTACK  " + onOff(aura.isAttack())
                            + "     MULTI  " + onOff(aura.isMultiTarget()),
                    x, top + 312, MUTED, false);
            graphics.text(font, fit("TARGET  " + targetName, detailsWidth() - 28),
                    x, top + 354, aura.getLastTarget() == null ? MUTED : accent(), true);
            if (aura.getLastTarget() != null) {
                graphics.text(font, String.format(Locale.ROOT,
                        "DISTANCE %.2f  •  ANGLE %.1f°",
                        aura.getLastTargetDistance(), aura.getLastTargetAngle()),
                        x, top + 378, MUTED, false);
            }
            graphics.text(font, "SMART CRITS  " + onOff(aura.isSmartCrits())
                            + "     AUTO JUMP  " + onOff(aura.isAutoJumpForCriticals()),
                    x, top + 402, MUTED, false);
            graphics.text(font, "LOCAL INTEGRATED WORLD ONLY",
                    x, top + 422, MUTED, false);
        }
    }

    private void drawAutoEatDetails(GuiGraphicsExtractor graphics, int top) {
        int x = compactLayout() ? contentLeft() + 8 : detailsLeft() + 12;
        int threshold = NexusClient.AUTO_EAT.getHungerThreshold();

        if (compactLayout()) {
            graphics.text(font, "AUTO EAT  •  HUNGER BELOW " + threshold,
                    x, top + 68, TEXT, true);
            graphics.text(font, "Hotbar food only. Local world only.",
                    x, top + 92, MUTED, false);
        } else {
            graphics.text(font, "AUTO EAT SETTINGS", x, top + 84, accent(), true);
            graphics.text(font, "START WHEN FOOD LEVEL IS BELOW",
                    x, top + 142, MUTED, false);
            graphics.text(font, Integer.toString(threshold),
                    x, top + 174, TEXT, true);
            graphics.text(font, "Uses food from hotbar slots 1–9.",
                    x, top + 210, MUTED, false);
            graphics.text(font, "Restores the previous slot when finished.",
                    x, top + 234, MUTED, false);
            graphics.text(font, "Integrated singleplayer only.",
                    x, top + 270, MUTED, false);
        }
    }

    private void drawMobRadarDetails(GuiGraphicsExtractor graphics, int top) {
        int x = compactLayout() ? contentLeft() + 8 : detailsLeft() + 12;
        if (compactLayout()) {
            graphics.text(font, "MOB RADAR  •  RANGE " + MobRadarRenderer.getRange()
                    + "  •  SIZE " + MobRadarRenderer.getSize(),
                    x, top + 68, TEXT, true);
        } else {
            graphics.text(font, "MOB RADAR SETTINGS", x, top + 84, TEXT, true);
            graphics.text(font, "RANGE  " + MobRadarRenderer.getRange() + " BLOCKS",
                    x, top + 142, MUTED, false);
            graphics.text(font, "SIZE  " + MobRadarRenderer.getSize(),
                    x, top + 190, MUTED, false);
            graphics.text(font, "DISTANCE LABELS  " + onOff(MobRadarRenderer.showDistance()),
                    x, top + 238, MUTED, false);
            graphics.text(font, "Singleplayer; visible mobs only.",
                    x, top + 268, MUTED, false);
        }
    }

    private String onOff(boolean value) {
        return value ? "ON" : "OFF";
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
