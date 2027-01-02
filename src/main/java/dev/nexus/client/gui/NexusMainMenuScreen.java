package dev.nexus.client.gui;

import dev.nexus.client.NexusClient;
import dev.nexus.client.hud.HudStatus;
import dev.nexus.client.config.ThemeManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/**
 * Responsive NEXUS title screen with a custom theme and native Minecraft flows.
 */
public final class NexusMainMenuScreen extends Screen {
    private static int BACKGROUND = 0xFF0A0E12;
    private static int PANEL = 0xF0141D22;
    private static int PANEL_DARK = 0xF00A0E12;
    private static int BORDER = 0xFF24473D;
    private static int SECONDARY = 0xFF4C9FFF;
    private static int TEXT = 0xFFF0F7F4;
    private static int MUTED = 0xFF91A39E;
    private static int ACCENT = 0xFF35E69A;
    private static int ACCENT_DARK = 0xFF173E32;

    private final long openedAtNanos = System.nanoTime();

    private static void syncTheme() {
        ThemeManager.Theme theme = ThemeManager.INSTANCE.current();
        BACKGROUND = theme.background;
        PANEL = (theme.background & 0x00FFFFFF) | 0xF0000000;
        PANEL_DARK = (theme.background & 0x00FFFFFF) | 0xF0000000;
        BORDER = theme.accent1;
        SECONDARY = theme.accent2;
        TEXT = theme.text;
        MUTED = blend(theme.text, theme.background, 0.52F);
        ACCENT = theme.accent1;
        ACCENT_DARK = blend(theme.background, theme.accent1, 0.22F);
    }

    private static int blend(int first, int second, float amount) {
        float t = Math.max(0.0F, Math.min(1.0F, amount));
        int a = (int) (((first >>> 24) & 255) * (1 - t) + ((second >>> 24) & 255) * t);
        int r = (int) (((first >>> 16) & 255) * (1 - t) + ((second >>> 16) & 255) * t);
        int g = (int) (((first >>> 8) & 255) * (1 - t) + ((second >>> 8) & 255) * t);
        int b = (int) ((first & 255) * (1 - t) + (second & 255) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private int panelWidth() {
        return Math.max(288, Math.min(980, width - 16));
    }

    private boolean compactLayout() {
        return width < 700 || height < 430;
    }

    private int panelHeight() {
        return compactLayout()
                ? Math.max(180, height - 12)
                : Math.max(320, Math.min(560, height - 24));
    }

    private int panelLeft() {
        return Math.max(6, (width - panelWidth()) / 2);
    }

    private int panelTop() {
        return Math.max(6, (height - panelHeight()) / 2);
    }

    private int sidebarWidth() {
        return compactLayout() ? 0 : Math.min(214, Math.max(176, panelWidth() / 5));
    }

    private int contentX() {
        return panelLeft() + (compactLayout() ? 14 : sidebarWidth() + 24);
    }

    private int contentWidth() {
        return Math.max(1, panelLeft() + panelWidth() - contentX()
                - (compactLayout() ? 14 : 22));
    }

    private int buttonX(int index) {
        int gap = compactLayout() ? 8 : 12;
        int columnWidth = Math.max(1, (contentWidth() - gap) / 2);
        return contentX() + (index % 2) * (columnWidth + gap);
    }

    private int buttonWidth() {
        return Math.max(1, (contentWidth() - (compactLayout() ? 8 : 12)) / 2);
    }

    private int buttonHeight() {
        return compactLayout() ? 34 : 58;
    }

    private int buttonGap() {
        return compactLayout() ? 8 : 12;
    }

    private int firstButtonY() {
        return panelTop() + (compactLayout() ? 76 : 128);
    }

    private int buttonY(int index) {
        return firstButtonY() + (index / 2) * (buttonHeight() + buttonGap());
    }

    private float animationProgress() {
        float elapsed = (System.nanoTime() - openedAtNanos) / 360_000_000.0F;
        return NexusUi.easeOutCubic(elapsed);
    }

    public NexusMainMenuScreen() {
        super(Component.literal("NEXUS CLIENT"));
    }

    @Override
    protected void init() {
        clearWidgets();

        Minecraft client = Minecraft.getInstance();

        addMenuButton("SINGLEPLAYER", 0,
                () -> client.setScreen(new SelectWorldScreen(this)));

        addMenuButton("MULTIPLAYER", 1,
                () -> client.setScreen(new JoinMultiplayerScreen(this)));

        addMenuButton("NEXUS MODULES", 2,
                () -> client.setScreen(new NexusScreen(NexusClient.MODULES)));

        addMenuButton("NEXUS TOOLS", 3,
                () -> client.setScreen(new NexusToolsScreen(this)));

        addMenuButton("NEXUS KEYBINDS", 4,
                () -> client.setScreen(new NexusKeybindScreen(this)));

        addMenuButton("SETTINGS", 5,
                () -> client.setScreen(new OptionsScreen(this, client.options, false)));

        addMenuButton("RESET ALL", 6,
                () -> client.setScreen(new NexusResetConfirmScreen(this)));

        addMenuButton("QUIT GAME", 7, client::stop);
    }

    private void addMenuButton(String label, int index, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(""), button -> action.run())
                .bounds(buttonX(index), buttonY(index), buttonWidth(), buttonHeight())
                .build());
    }

    private void drawMenuButton(
            GuiGraphicsExtractor graphics,
            String label,
            int index,
            int mouseX,
            int mouseY,
            float opacity
    ) {
        int x = buttonX(index);
        int y = buttonY(index);
        int tileWidth = buttonWidth();
        int tileHeight = buttonHeight();
        boolean hovered = mouseX >= x && mouseX <= x + tileWidth
                && mouseY >= y && mouseY <= y + tileHeight;
        boolean featured = index == 2;
        boolean utility = index == 3 || index == 4 || index == 5;
        boolean danger = index >= 6;

        int fill = featured ? 0xE51A4035 : danger ? 0xD92B1D29
                : utility ? 0xD91B2D43 : 0xD91A2529;
        if (hovered) {
            fill = featured ? 0xF027624C : danger ? 0xEA633044
                    : utility ? 0xE02B4765 : 0xE52B393D;
        }

        NexusUi.roundedFill(graphics, x, y, tileWidth, tileHeight, 9,
                NexusUi.withAlpha(fill, opacity));
        NexusUi.roundedBorder(graphics, x, y, tileWidth, tileHeight, 9, 1,
                NexusUi.withAlpha(hovered || featured ? ACCENT : BORDER, opacity),
                NexusUi.withAlpha(fill, opacity));
        NexusUi.roundedFill(graphics, x + 10, y + 8, 3, tileHeight - 16, 2,
                NexusUi.withAlpha(danger ? ThemeManager.INSTANCE.current().danger
                        : featured || hovered ? ACCENT : utility ? SECONDARY : BORDER, opacity));

        if (hovered) {
            float glow = 0.14F + 0.12F
                    * (float) Math.sin(System.nanoTime() / 140_000_000.0);
            NexusUi.roundedFill(graphics, x - 2, y - 2,
                    tileWidth + 4, tileHeight + 4, 11,
                    NexusUi.withAlpha(ACCENT, opacity * glow));
        }

        String number = String.format(Locale.ROOT, "%02d", index + 1);
        int textColor = danger ? ThemeManager.INSTANCE.current().danger
                : featured || hovered ? ACCENT : utility ? SECONDARY : TEXT;
        if (compactLayout()) {
            graphics.text(font, number, x + 22, y + 5,
                    NexusUi.withAlpha(MUTED, opacity), false);
            graphics.text(font, fitText(label, tileWidth - 54),
                    x + 22, y + (tileHeight - 9) / 2 + 3,
                    NexusUi.withAlpha(textColor, opacity), true);
        } else {
            graphics.text(font, number, x + 22, y + 8,
                    NexusUi.withAlpha(MUTED, opacity), false);
            graphics.text(font, label, x + 22, y + 22,
                    NexusUi.withAlpha(textColor, opacity), true);
            graphics.text(font, fitText(menuDescription(index), tileWidth - 56),
                    x + 22, y + 40, NexusUi.withAlpha(MUTED, opacity), false);
        }
        graphics.text(font, "›", x + tileWidth - 18,
                y + (tileHeight - 9) / 2 + 3,
                NexusUi.withAlpha(MUTED, opacity), true);
    }

    private String menuDescription(int index) {
        return switch (index) {
            case 0 -> "Open your saved and new worlds";
            case 1 -> "Browse multiplayer servers";
            case 2 -> "Modules, ESP and movement tools";
            case 3 -> "Profiles, themes and performance";
            case 4 -> "Set module shortcuts";
            case 5 -> "Minecraft video and control options";
            case 6 -> "Restore client defaults";
            default -> "Close the game";
        };
    }

    @Override
    public void extractBackground(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        syncTheme();
        super.extractBackground(graphics, mouseX, mouseY, partialTick);

        float opacity = animationProgress();
        graphics.fill(0, 0, width, height, BACKGROUND);

        // Subtle animated technical grid.
        int drift = (int) ((System.nanoTime() / 1_000_000L / 50L) % 36L);
        for (int x = -36 + drift; x < width; x += 36) {
            graphics.fill(x, 0, x + 1, height, 0x102B6654);
        }
        for (int y = 18; y < height; y += 36) {
            graphics.fill(0, y, width, y + 1, 0x0D2B6654);
        }

        int left = panelLeft();
        int top = panelTop();
        int cardWidth = panelWidth();
        int cardHeight = panelHeight();
        int sidebar = sidebarWidth();

        NexusUi.roundedFill(graphics, left - 5, top - 5,
                cardWidth + 10, cardHeight + 10, 19,
                NexusUi.withAlpha(0x2035E69A, opacity));
        NexusUi.roundedBorder(graphics, left, top, cardWidth, cardHeight,
                16, 1, NexusUi.withAlpha(BORDER, opacity),
                NexusUi.withAlpha(PANEL, opacity));

        // Brand column and divider are omitted on compact layouts.
        if (sidebar > 0) {
            NexusUi.roundedFill(graphics, left + 2, top + 2,
                    sidebar - 2, cardHeight - 4, 14,
                    NexusUi.withAlpha(PANEL_DARK, opacity));
            NexusUi.roundedFill(graphics, left + sidebar, top + 20,
                    1, cardHeight - 40, 0, NexusUi.withAlpha(BORDER, opacity));
            NexusUi.roundedFill(graphics, left + 22, top + 91,
                    sidebar - 44, 1, 0, NexusUi.withAlpha(BORDER, opacity));
        }

        // Animated accent rail.
        NexusUi.roundedFill(graphics, left + 22, top + 2,
                Math.max(2, Math.round((cardWidth - 44) * opacity)), 3, 2,
                NexusUi.withAlpha(ACCENT, opacity));

    }

    @Override
    public void extractRenderState(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        float opacity = animationProgress();
        for (int i = 0; i < 8; i++) {
            drawMenuButton(graphics,
                    new String[]{"SINGLEPLAYER", "MULTIPLAYER", "NEXUS MODULES",
                            "NEXUS TOOLS", "NEXUS KEYBINDS", "SETTINGS",
                            "RESET ALL", "QUIT GAME"}[i],
                    i, mouseX, mouseY, opacity);
        }
        int left = panelLeft();
        int top = panelTop();
        int bottom = top + panelHeight();
        int sidebar = sidebarWidth();

        HudStatus.Snapshot status = HudStatus.read(NexusClient.MODULES);
        if (compactLayout()) {
            drawLogoMark(graphics, left + 14, top + 14, opacity);
            graphics.text(font, "NEXUS CLIENT", left + 43, top + 22,
                    NexusUi.withAlpha(ACCENT, opacity), true);
            graphics.text(font, "PLAYER  " + fitText(status.playerName(), 170),
                    left + 14, bottom - 42, NexusUi.withAlpha(TEXT, opacity), false);
            String ping = status.ping() < 0 ? "--" : status.ping() + " ms";
            graphics.text(font, status.connectionState() + "  •  "
                            + status.fps() + " FPS  •  PING " + ping,
                    left + 14, bottom - 27, NexusUi.withAlpha(MUTED, opacity), false);
            graphics.text(font, "BUILD " + NexusClient.VERSION + "  •  FABRIC 26.1.2",
                    left + 14, bottom - 13, NexusUi.withAlpha(MUTED, opacity), false);
            graphics.text(font, "RSHIFT  MODULES  •  RCTRL  HUD EDITOR",
                    left + 14, top + 54, NexusUi.withAlpha(MUTED, opacity), false);
        } else {
            drawLogoMark(graphics, left + 22, top + 18, opacity);
            graphics.text(font, "NEXUS", left + 22, top + 55,
                    NexusUi.withAlpha(TEXT, opacity), true);
            graphics.text(font, "CLIENT", left + 22, top + 72,
                    NexusUi.withAlpha(ACCENT, opacity), true);
            graphics.text(font, "MINECRAFT CLIENT",
                    left + 22, top + 111, NexusUi.withAlpha(MUTED, opacity), false);

            graphics.text(font, "FABRIC", left + 22, bottom - 74,
                    NexusUi.withAlpha(MUTED, opacity), false);
            graphics.text(font, "MC 26.1.2", left + 22, bottom - 58,
                    NexusUi.withAlpha(TEXT, opacity), false);
            graphics.text(font, "BUILD " + NexusClient.VERSION, left + 22, bottom - 34,
                    NexusUi.withAlpha(MUTED, opacity), false);
            int contentX = left + sidebar + 22;
            graphics.text(font, "WELCOME BACK", contentX, top + 28,
                    NexusUi.withAlpha(ACCENT, opacity), true);
            graphics.text(font, "Choose a destination", contentX, top + 48,
                    NexusUi.withAlpha(TEXT, opacity), true);
            graphics.text(font, "Worlds, servers and client tools",
                    contentX, top + 66, NexusUi.withAlpha(MUTED, opacity), false);

            int statY = top + 88;
            int statGap = 8;
            int statWidth = Math.max(74, (contentWidth() - statGap * 2) / 3);
            String pingValue = status.ping() < 0 ? "--" : status.ping() + " ms";
            String[] statLabels = {
                    "FPS  " + status.fps(),
                    "ACTIVE  " + status.enabledModules(),
                    "PING  " + pingValue
            };
            for (int i = 0; i < statLabels.length; i++) {
                int statX = contentX + i * (statWidth + statGap);
                NexusUi.roundedFill(graphics, statX, statY, statWidth, 25, 6,
                        NexusUi.withAlpha(PANEL_DARK, opacity));
                NexusUi.roundedBorder(graphics, statX, statY, statWidth, 25, 6, 1,
                        NexusUi.withAlpha(BORDER, opacity * 0.55F),
                        NexusUi.withAlpha(PANEL_DARK, opacity));
                graphics.text(font, fitText(statLabels[i], statWidth - 12),
                        statX + 7, statY + 8,
                        NexusUi.withAlpha(i == 1 ? ACCENT : MUTED, opacity), true);
            }

            graphics.text(font, "PLAYER  " + fitText(status.playerName(), 180),
                    contentX, bottom - 42, NexusUi.withAlpha(TEXT, opacity), false);
            String ping = status.ping() < 0 ? "--" : status.ping() + " ms";
            graphics.text(font, status.connectionState() + "  •  "
                            + status.fps() + " FPS  •  PING " + ping
                            + "  •  " + status.enabledModules() + " ACTIVE",
                    contentX, bottom - 27, NexusUi.withAlpha(MUTED, opacity), false);
            graphics.text(font, "NEXUS CLIENT  •  RSHIFT FOR MODULES",
                    contentX, bottom - 13, NexusUi.withAlpha(MUTED, opacity), false);
        }
    }

    private void drawLogoMark(
            GuiGraphicsExtractor graphics, int x, int y, float opacity
    ) {
        float pulse = 0.8F + 0.2F
                * (float) Math.sin(System.nanoTime() / 190_000_000.0);
        int green = NexusUi.withAlpha(ACCENT, opacity * pulse);
        int blue = NexusUi.withAlpha(SECONDARY, opacity * pulse);
        for (int row = 0; row < 22; row++) {
            int offset = row / 3;
            graphics.fill(x + 1 + offset, y + row, x + 5 + offset, y + row + 1, green);
            graphics.fill(x + 22 - offset, y + row, x + 26 - offset, y + row + 1, blue);
        }
        graphics.fill(x + 8, y + 9, x + 19, y + 13, green);
    }

    private String fitText(String value, int maxWidth) {
        if (value == null) {
            return "";
        }
        String result = value;
        while (!result.isEmpty() && font.width(result) > maxWidth) {
            result = result.substring(0, result.length() - 1);
        }
        return result.equals(value) ? result : result + "…";
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
