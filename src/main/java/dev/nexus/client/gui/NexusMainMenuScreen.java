package dev.nexus.client.gui;

import dev.nexus.client.NexusClient;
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
    private static final int BACKGROUND = 0xFF070C10;
    private static final int PANEL = 0xF0141D22;
    private static final int PANEL_DARK = 0xF00B1317;
    private static final int BORDER = 0xFF284138;
    private static final int TEXT = 0xFFF0F7F4;
    private static final int MUTED = 0xFF91A39E;
    private static final int ACCENT = 0xFF35E69A;
    private static final int ACCENT_DARK = 0xFF173E32;

    private final long openedAtNanos = System.nanoTime();

    private int panelWidth() {
        return Math.max(300, Math.min(620, width - 20));
    }

    private boolean compactLayout() {
        return width < 560 || height < 330;
    }

    private int panelHeight() {
        return compactLayout()
                ? Math.max(160, height - 12)
                : Math.max(270, Math.min(390, height - 20));
    }

    private int panelLeft() {
        return Math.max(10, (width - panelWidth()) / 2);
    }

    private int panelTop() {
        return Math.max(10, (height - panelHeight()) / 2);
    }

    private int sidebarWidth() {
        return compactLayout() ? 0 : Math.min(190, Math.max(112, panelWidth() * 31 / 100));
    }

    private int buttonX() {
        return panelLeft() + (compactLayout() ? 14 : sidebarWidth() + 22);
    }

    private int buttonWidth() {
        return Math.max(96, panelWidth() - (compactLayout() ? 28 : sidebarWidth() + 44));
    }

    private int buttonHeight() {
        return compactLayout() ? 20 : panelHeight() < 310 ? 25 : 29;
    }

    private int firstButtonY() {
        return panelTop() + (compactLayout() ? 44 : 112);
    }

    private int buttonY(int index) {
        int gap = compactLayout() ? 4 : 8;
        return firstButtonY() + index * (buttonHeight() + gap);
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

        addMenuButton("SETTINGS", 3,
                () -> client.setScreen(new OptionsScreen(this, client.options, false)));

        addMenuButton("QUIT GAME", 4, client::stop);
    }

    private void addMenuButton(String label, int index, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(""), button -> action.run())
                .bounds(buttonX(), buttonY(index), buttonWidth(), buttonHeight())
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
        int x = buttonX();
        int y = buttonY(index);
        int buttonWidth = buttonWidth();
        int buttonHeight = buttonHeight();
        boolean hovered = mouseX >= x && mouseX <= x + buttonWidth
                && mouseY >= y && mouseY <= y + buttonHeight;
        boolean featured = index == 2;

        int fill = featured ? 0xE51A4035 : 0xD91A2529;
        if (hovered) {
            fill = featured ? 0xF027624C : 0xE52B393D;
        }

        NexusUi.roundedFill(graphics, x, y, buttonWidth, buttonHeight, 8,
                NexusUi.withAlpha(fill, opacity));
        NexusUi.roundedFill(graphics, x + 10, y + 6, 3, buttonHeight - 12, 2,
                NexusUi.withAlpha(featured || hovered ? ACCENT : BORDER, opacity));

        int textWidth = font.width(label);
        int textX = x + (buttonWidth - textWidth) / 2;
        int textY = y + (buttonHeight - 9) / 2;
        int textColor = featured || hovered ? ACCENT : TEXT;
        if (hovered) {
            float glow = 0.20F + 0.16F
                    * (float) Math.sin(System.nanoTime() / 140_000_000.0);
            NexusUi.roundedFill(graphics, x - 2, y - 2,
                    buttonWidth + 4, buttonHeight + 4, 10,
                    NexusUi.withAlpha(ACCENT, opacity * glow));
        }
        graphics.text(font, label, textX, textY,
                NexusUi.withAlpha(textColor, opacity), true);

        String arrow = "›";
        graphics.text(font, arrow, x + buttonWidth - 19, textY,
                NexusUi.withAlpha(MUTED, opacity), true);
    }

    @Override
    public void extractBackground(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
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

        // Brand column and divider.
        NexusUi.roundedFill(graphics, left + 2, top + 2,
                sidebar, cardHeight - 4, 14,
                NexusUi.withAlpha(PANEL_DARK, opacity));
        NexusUi.roundedFill(graphics, left + sidebar, top + 20,
                1, cardHeight - 40, 0, NexusUi.withAlpha(BORDER, opacity));
        NexusUi.roundedFill(graphics, left + 22, top + 91,
                sidebar - 44, 1, 0, NexusUi.withAlpha(BORDER, opacity));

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
        for (int i = 0; i < 5; i++) {
            drawMenuButton(graphics,
                    new String[]{"SINGLEPLAYER", "MULTIPLAYER", "NEXUS MODULES",
                            "SETTINGS", "QUIT GAME"}[i],
                    i, mouseX, mouseY, opacity);
        }
        int left = panelLeft();
        int top = panelTop();
        int bottom = top + panelHeight();
        int sidebar = sidebarWidth();

        if (compactLayout()) {
            graphics.text(font, "NEXUS CLIENT", left + 14, top + 22,
                    NexusUi.withAlpha(ACCENT, opacity), true);
            graphics.text(font, "WORLD  •  SERVERS  •  MODULES",
                    left + 14, bottom - 17,
                    NexusUi.withAlpha(MUTED, opacity), false);
        } else {
            graphics.text(font, "N", left + 22, top + 22,
                    NexusUi.withAlpha(ACCENT, opacity), true);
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
            graphics.text(font, "BUILD 0.5.0", left + 22, bottom - 34,
                    NexusUi.withAlpha(MUTED, opacity), false);
            int contentX = left + sidebar + 22;
            graphics.text(font, "WELCOME BACK", contentX, top + 28,
                    NexusUi.withAlpha(ACCENT, opacity), true);
            graphics.text(font, "Choose a destination", contentX, top + 48,
                    NexusUi.withAlpha(TEXT, opacity), true);
            graphics.text(font, "Worlds, servers and client tools",
                    contentX, top + 66, NexusUi.withAlpha(MUTED, opacity), false);
            graphics.text(font, "NEXUS CLIENT  •  RSHIFT FOR MODULES",
                    contentX, bottom - 27, NexusUi.withAlpha(MUTED, opacity), false);
        }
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
