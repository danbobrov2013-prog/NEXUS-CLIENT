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

/**
 * Custom NEXUS title screen.
 *
 * The screen keeps Minecraft's native world, server and options flows and
 * only replaces the visual entry point.
 */
public final class NexusMainMenuScreen extends Screen {
    private static final int BACKGROUND = 0xFF080D11;
    private static final int CARD = 0xF0141D22;
    private static final int CARD_DARK = 0xF00C1217;
    private static final int CARD_LINE = 0xFF26353A;
    private static final int TEXT = 0xFFF0F7F4;
    private static final int MUTED = 0xFF91A39E;
    private static final int ACCENT = 0xFF35E69A;
    private static final int ACCENT_DARK = 0xFF153F34;

    private static final int CARD_WIDTH = 510;
    private static final int CARD_HEIGHT = 330;
    private static final int BUTTON_WIDTH = 224;
    private static final int BUTTON_HEIGHT = 25;

    public NexusMainMenuScreen() {
        super(Component.literal("NEXUS CLIENT"));
    }

    private int cardLeft() {
        return (width - CARD_WIDTH) / 2;
    }

    private int cardTop() {
        return (height - CARD_HEIGHT) / 2;
    }

    @Override
    protected void init() {
        clearWidgets();

        Minecraft client = Minecraft.getInstance();
        int left = cardLeft();
        int top = cardTop();
        int buttonX = left + 252;
        int firstButtonY = top + 111;

        addRenderableWidget(Button.builder(Component.literal("SINGLEPLAYER"), button ->
                client.setScreen(new SelectWorldScreen(this)))
                .bounds(buttonX, firstButtonY, BUTTON_WIDTH, BUTTON_HEIGHT)
                .build());

        addRenderableWidget(Button.builder(Component.literal("MULTIPLAYER"), button ->
                client.setScreen(new JoinMultiplayerScreen(this)))
                .bounds(buttonX, firstButtonY + 34, BUTTON_WIDTH, BUTTON_HEIGHT)
                .build());

        addRenderableWidget(Button.builder(Component.literal("NEXUS MODULES"), button ->
                client.setScreen(new NexusScreen(NexusClient.MODULES)))
                .bounds(buttonX, firstButtonY + 68, BUTTON_WIDTH, BUTTON_HEIGHT)
                .build());

        addRenderableWidget(Button.builder(Component.literal("SETTINGS"), button ->
                client.setScreen(new OptionsScreen(this, client.options, false)))
                .bounds(buttonX, firstButtonY + 102, BUTTON_WIDTH, BUTTON_HEIGHT)
                .build());

        addRenderableWidget(Button.builder(Component.literal("QUIT GAME"), button ->
                client.stop())
                .bounds(buttonX, firstButtonY + 136, BUTTON_WIDTH, BUTTON_HEIGHT)
                .build());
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

        // Subtle technical grid.
        for (int x = 18; x < width; x += 36) {
            graphics.fill(x, 0, x + 1, height, 0x102B6654);
        }
        for (int y = 18; y < height; y += 36) {
            graphics.fill(0, y, width, y + 1, 0x0D2B6654);
        }

        int left = cardLeft();
        int top = cardTop();
        int right = left + CARD_WIDTH;
        int bottom = top + CARD_HEIGHT;

        // Ambient accent behind the main card.
        graphics.fill(left - 5, top - 5, right + 5, bottom + 5, 0x1435E69A);
        graphics.fill(left, top, right, bottom, CARD);
        graphics.fill(left, top, left + 184, bottom, CARD_DARK);

        // Card outline and accent rails.
        graphics.fill(left, top, right, top + 2, ACCENT);
        graphics.fill(left, bottom - 1, right, bottom, CARD_LINE);
        graphics.fill(left, top, left + 1, bottom, CARD_LINE);
        graphics.fill(right - 1, top, right, bottom, CARD_LINE);
        graphics.fill(left + 184, top + 18, left + 185, bottom - 18, CARD_LINE);
        graphics.fill(left + 22, top + 82, left + 162, top + 83, CARD_LINE);

        // Minimal decorative bars on the brand side.
        graphics.fill(left + 22, top + 247, left + 58, top + 250, ACCENT);
        graphics.fill(left + 63, top + 247, left + 91, top + 250, ACCENT_DARK);
        graphics.fill(left + 96, top + 247, left + 119, top + 250, CARD_LINE);

        // Low-contrast button lanes, kept behind the native accessible buttons.
        int buttonX = left + 252;
        int firstButtonY = top + 111;
        for (int index = 0; index < 5; index++) {
            int y = firstButtonY + index * 34;
            graphics.fill(buttonX - 4, y - 2,
                    buttonX + BUTTON_WIDTH + 4, y + BUTTON_HEIGHT + 2,
                    0x70202D31);
            graphics.fill(buttonX - 4, y - 2, buttonX - 2,
                    y + BUTTON_HEIGHT + 2, index == 0 ? ACCENT : CARD_LINE);
        }
    }

    @Override
    public void extractRenderState(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        int left = cardLeft();
        int top = cardTop();
        int bottom = top + CARD_HEIGHT;

        graphics.text(font, "N", left + 24, top + 24, ACCENT, true);
        graphics.text(font, "NEXUS", left + 24, top + 58, TEXT, true);
        graphics.text(font, "CLIENT", left + 24, top + 73, ACCENT, true);
        graphics.text(font, "A DIFFERENT WAY TO PLAY", left + 24, top + 101, MUTED, false);

        graphics.text(font, "FABRIC CLIENT", left + 24, top + 218, MUTED, false);
        graphics.text(font, "MINECRAFT 26.1.2", left + 24, top + 232, TEXT, false);
        graphics.text(font, "BUILD 0.1.0", left + 24, top + 265, MUTED, false);

        graphics.text(font, "WELCOME TO NEXUS", left + 208, top + 34, ACCENT, true);
        graphics.text(font, "Choose your destination", left + 208, top + 55, TEXT, true);
        graphics.text(font, "Your world. Your settings. Your style.",
                left + 208, top + 72, MUTED, false);

        graphics.text(font, "LOCAL CLIENT UI", left + 208, bottom - 31, MUTED, false);
        graphics.text(font, "NEXUS", left + CARD_WIDTH - 69, bottom - 31, ACCENT, true);
        graphics.text(font, "RSHIFT  •  MODULES IN-GAME",
                left + 24, bottom - 24, MUTED, false);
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
