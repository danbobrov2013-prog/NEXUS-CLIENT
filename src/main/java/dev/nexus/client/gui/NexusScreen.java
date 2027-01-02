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
    private boolean mobFocusSettings;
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
        mobFocusSettings = false;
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
            addToggleButton("AUTO LOCAL PROFILE", x, row1,
                    NexusClient.SPIDER.isAutoMode(),
                    () -> NexusClient.SPIDER.setAutoMode(!NexusClient.SPIDER.isAutoMode()));
            addStyledButton("MODE: " + NexusClient.SPIDER.getMode().toUpperCase(Locale.ROOT),
                    x, row2, Math.max(112, buttonX - x - 8), 28,
                    ButtonKind.ACTION, false, accent(), () -> {
                        NexusClient.SPIDER.setMode(
                                "Local".equals(NexusClient.SPIDER.getMode()) ? "Off" : "Local");
                        rebuildNexusWidgets();
                    });
            addSettingButton("-", buttonX, row3, () -> {
                NexusClient.SPIDER.setClimbSpeed(NexusClient.SPIDER.getClimbSpeed() - 0.05F);
                rebuildNexusWidgets();
            });
            addSettingButton("+", buttonX + 34, row3, () -> {
                NexusClient.SPIDER.setClimbSpeed(NexusClient.SPIDER.getClimbSpeed() + 0.05F);
                rebuildNexusWidgets();
            });
        } else {
            addToggleButton("AUTO LOCAL PROFILE", x, row1,
                    NexusClient.NOCLIP.isAutoMode(),
                    () -> NexusClient.NOCLIP.setAutoMode(!NexusClient.NOCLIP.isAutoMode()));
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
        graphics.text(font, "LOCAL MOVEMENT TEST", x, y, accent(), true);

        if (selectedModule.name().equalsIgnoreCase("Spider")) {
            graphics.text(font, "Auto profile: " + (NexusClient.SPIDER.isAutoMode() ? "ON" : "OFF"),
                    x, y + 28, MUTED, false);
            graphics.text(font, "Mode: " + NexusClient.SPIDER.getMode(),
                    x, y + 48, MUTED, false);
            graphics.text(font, String.format(Locale.ROOT, "Climb speed: %.2f",
                    NexusClient.SPIDER.getClimbSpeed()), x, y + 68, MUTED, false);
        } else {
            graphics.text(font, "Auto profile: " + (NexusClient.NOCLIP.isAutoMode() ? "ON" : "OFF"),
                    x, y + 28, MUTED, false);
            graphics.text(font, "Mode: " + NexusClient.NOCLIP.getMode(),
                    x, y + 48, MUTED, false);
            graphics.text(font, String.format(Locale.ROOT, "Horizontal cap: %.1fx",
                    NexusClient.NOCLIP.getSpeed()), x, y + 68, MUTED, false);
            graphics.text(font, String.format(Locale.ROOT, "Vertical boost: %.2f",
                    NexusClient.NOCLIP.getVerticalBoost()), x, y + 88, MUTED, false);
            graphics.text(font, "Reset fall distance: "
                    + (NexusClient.NOCLIP.isResetFall() ? "ON" : "OFF"),
                    x, y + 108, MUTED, false);
        }

        graphics.text(font, "Integrated singleplayer world only.", x, y + 132, MUTED, false);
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
            case "Target HUD" -> NexusClient.TARGET_HUD.resetSettings();
            case "Mob ESP" -> {
                EspRenderer.setRange(64);
                EspRenderer.setShowBoxes(true);
                EspRenderer.setShowNames(true);
                EspRenderer.setShowHealthBars(true);
                EspRenderer.setShowTracers(false);
                EspRenderer.setShowFilledBoxes(false);
                EspRenderer.setShowDistance(true);
                EspRenderer.saveSettings();
            }
            case "Mob Radar" -> {
                MobRadarRenderer.setRange(32);
                MobRadarRenderer.setSize(48);
                MobRadarRenderer.setShowDistance(true);
            }
            case "KillAura" -> NexusClient.KILLAURA.resetSettings();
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
                    selectedModule = modules.find(button.label()).orElse(null);
                    if (selectedModule != null) {
                        openSelectedSettings();
                    }
                    return true;
                }
            }
            return super.mouseClicked(event, doubleClick);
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
                            mobFocusSettings = false;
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
                            mobFocusSettings = false;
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
        } else if (mobFocusSettings) {
            addMobFocusSettingsWidgets(top);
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
                && !mobFocusSettings && !mobRadarSettings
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
        } else if (selectedModule.name().equalsIgnoreCase("Mob ESP")) {
            addStyledButton("ESP SETTINGS", x, top + panelHeight() - 57,
                    buttonWidth, 28, ButtonKind.ACTION, false, accent(), () -> {
                        mobEspSettings = true;
                        targetHudSettings = false;
                        mobFocusSettings = false;
                        rebuildNexusWidgets();
                    });
        } else if (selectedModule.name().equalsIgnoreCase("KillAura")) {
            KillAuraModule aura = NexusClient.KILLAURA;
            var target = aura.getLastTarget();
            graphics.text(font, "LOCAL SINGLEPLAYER • COMBAT PRACTICE",
                    x, top + 229, MUTED, false);
            graphics.text(font, target == null ? "TARGET  NOT FOUND"
                            : "TARGET  " + fit(target.getDisplayName().getString(), maxWidth),
                    x, top + 244, target == null ? MUTED : accent(), true);
            graphics.text(font, String.format(Locale.ROOT,
                    "RANGE %.1f  FOV %.0f°  CPS %d",
                    aura.getRange(), aura.getFov(), aura.getCps()),
                    x, top + 262, MUTED, false);
            graphics.text(font, "Players: " + onOff(aura.isIncludePlayers())
                            + "  Mobs: " + onOff(aura.isIncludeMobs()),
                    x, top + 280, MUTED, false);
            graphics.text(font, "Uses vanilla interaction distance and cooldown.",
                    x, top + 298, MUTED, false);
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
            graphics.text(font, "MOB ESP  •  RANGE " + EspRenderer.getRange()
                    + " BLOCKS", x, top + 68, TEXT, true);
        } else {
            graphics.text(font, "MOB ESP SETTINGS", x, top + 84, TEXT, true);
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
            graphics.text(font, "Native HUD; local visible non-player mobs only.",
                    x, top + 366, MUTED, false);
        }
    }

    private void drawMobFocusDetails(GuiGraphicsExtractor graphics, int top) {
        KillAuraModule aura = NexusClient.KILLAURA;
        int x = compactLayout() ? contentLeft() + 8 : detailsLeft() + 12;
        var target = aura.getLastTarget();

        graphics.text(font, String.format(Locale.ROOT,
                "KILLAURA  •  RANGE %.1f  •  FOV %.0f°",
                aura.getRange(), aura.getFov()), x, top + 68, TEXT, true);

        if (!compactLayout()) {
            graphics.text(font, "LOCAL COMBAT SETTINGS", x, top + 100, accent(), true);
            graphics.text(font, "SORT  " + aura.getSort().name()
                    + "  •  CPS " + aura.getCps(), x, top + 132, MUTED, false);
            graphics.text(font, "ROTATION  " + onOff(aura.isRotate())
                    + "  •  SMOOTH " + onOff(aura.isSmoothRotation()),
                    x, top + 156, MUTED, false);
            graphics.text(font, "ATTACK  " + onOff(aura.isAttack())
                    + "  •  MULTI " + onOff(aura.isMultiTarget()),
                    x, top + 180, MUTED, false);
            graphics.text(font, "PLAYERS  " + onOff(aura.isIncludePlayers())
                    + "  •  MOBS " + onOff(aura.isIncludeMobs()),
                    x, top + 204, MUTED, false);
            graphics.text(font, "LINE OF SIGHT  " + onOff(aura.isRequireLineOfSight())
                    + "  •  MAX TARGETS " + aura.getMaxTargets(),
                    x, top + 228, MUTED, false);
            graphics.text(font, "ROTATION SPEED  "
                    + String.format(Locale.ROOT, "%.0f°/s", aura.getRotationSpeed()),
                    x, top + 252, MUTED, false);
        }

        graphics.text(font, target == null ? "TARGET  NOT FOUND"
                : "TARGET  " + fit(target.getDisplayName().getString(),
                        compactLayout() ? contentWidth() - 16 : detailsWidth() - 28),
                x, top + (compactLayout() ? 92 : 288),
                target == null ? MUTED : accent(), true);

        if (target != null) {
            graphics.text(font, String.format(Locale.ROOT,
                    "DIST %.2fm  •  ANGLE %.1f°  •  HP %.1f/%.1f",
                    aura.getLastTargetDistance(), aura.getLastTargetAngle(),
                    target.getHealth(), target.getMaxHealth()),
                    x, top + (compactLayout() ? 110 : 312), MUTED, false);
        } else {
            graphics.text(font, "Integrated singleplayer world only.",
                    x, top + (compactLayout() ? 110 : 312), MUTED, false);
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
