package dev.nexus.client.gui;

import dev.nexus.client.NexusClient;
import dev.nexus.client.module.KeybindManager;
import dev.nexus.client.module.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * Touch-friendly keybind editor with paged rows and next-key capture.
 */
public final class NexusKeybindScreen extends Screen {
    private static final int BACKGROUND = 0xFF0A0E12;
    private static final int PANEL = 0xF0141D22;
    private static final int TEXT = 0xFFF1F7F4;
    private static final int MUTED = 0xFF91A39E;
    private static final int ACCENT = 0xFF35E69A;
    private static final int DANGER = 0xFFFF6E82;

    private final Screen parent;
    private int page;

    public NexusKeybindScreen(Screen parent) {
        super(Component.literal("NEXUS KEYBINDS"));
        this.parent = parent;
    }

    private boolean compactLayout() {
        return width < 720 || height < 500;
    }

    private int panelLeft() {
        return Math.max(6, (width - Math.min(760, width - 12)) / 2);
    }

    private int panelWidth() {
        return Math.max(1, Math.min(760, width - 12));
    }

    private int panelTop() {
        return Math.max(24, (height - Math.min(680, height - 32)) / 2);
    }

    private int panelHeight() {
        return Math.max(1, Math.min(680, height - 32));
    }

    private int pageSize() {
        int available = panelHeight() - 142
                - (NexusClient.KEYBINDS != null && NexusClient.KEYBINDS.hasPendingConflict() ? 38 : 0);
        int rows = Math.max(1, available / (compactLayout() ? 39 : 42));
        return Math.min(compactLayout() ? 7 : 10, rows);
    }

    @Override
    protected void init() {
        clearWidgets();

        List<Module> all = NexusClient.MODULES.all();
        int size = pageSize();
        int pages = Math.max(1, (all.size() + size - 1) / size);
        page = Math.max(0, Math.min(page, pages - 1));

        int left = panelLeft();
        int right = left + panelWidth();
        int top = panelTop();
        int rowHeight = compactLayout() ? 32 : 34;
        int gap = compactLayout() ? 6 : 7;
        boolean conflictPending = NexusClient.KEYBINDS.hasPendingConflict();
        if (conflictPending) {
            addRenderableWidget(Button.builder(Component.literal("REPLACE"), button -> {
                NexusClient.KEYBINDS.confirmConflictReplacement();
                init();
            }).bounds(left + 12, top + 78, 104, 32).build());
            addRenderableWidget(Button.builder(Component.literal("CANCEL"), button -> {
                NexusClient.KEYBINDS.cancelConflictReplacement();
                init();
            }).bounds(left + 122, top + 78, 92, 32).build());
        }

        int startY = top + (conflictPending ? 132 : 104);
        int bindWidth = compactLayout() ? 58 : 70;
        int clearWidth = compactLayout() ? 54 : 62;

        for (int i = page * size; i < Math.min(all.size(), (page + 1) * size); i++) {
            Module module = all.get(i);
            int row = i - page * size;
            int y = startY + row * (rowHeight + gap);
            int clearX = right - 12 - clearWidth;
            int bindX = clearX - 6 - bindWidth;

            addRenderableWidget(Button.builder(Component.literal("BIND"), button ->
                    NexusClient.KEYBINDS.beginCapture(module.name()))
                    .bounds(bindX, y, bindWidth, rowHeight)
                    .build());

            addRenderableWidget(Button.builder(Component.literal("CLEAR"), button ->
                    NexusClient.KEYBINDS.clear(module.name()))
                    .bounds(clearX, y, clearWidth, rowHeight)
                    .build());
        }

        int footerY = top + panelHeight() - 42;
        addRenderableWidget(Button.builder(Component.literal("BACK"), button ->
                Minecraft.getInstance().setScreen(parent))
                .bounds(left + 12, footerY, 76, 30)
                .build());

        addRenderableWidget(Button.builder(Component.literal("PREV"), button -> {
                    page = Math.max(0, page - 1);
                    init();
                })
                .bounds(right - 174, footerY, 76, 30)
                .build());

        addRenderableWidget(Button.builder(Component.literal("NEXT"), button -> {
                    page = Math.min(pages - 1, page + 1);
                    init();
                })
                .bounds(right - 92, footerY, 80, 30)
                .build());
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (NexusClient.KEYBINDS.isCapturing()) {
            NexusClient.KEYBINDS.capture(event.key());
            init();
            return true;
        }
        if (NexusClient.KEYBINDS.hasPendingConflict()
                && event.key() == GLFW.GLFW_KEY_ESCAPE) {
            NexusClient.KEYBINDS.cancelConflictReplacement();
            init();
            return true;
        }
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            Minecraft.getInstance().setScreen(parent);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractBackground(
            GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick
    ) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, 0xA605090C);
        NexusUi.roundedBorder(graphics, panelLeft(), panelTop(),
                panelWidth(), panelHeight(), 14, 1, 0xFF24473D, PANEL);

        List<KeybindManager.Entry> entries = NexusClient.KEYBINDS.entries();
        int size = pageSize();
        int start = page * size;
        int rowHeight = compactLayout() ? 32 : 34;
        int gap = compactLayout() ? 6 : 7;
        int startY = panelTop() + (NexusClient.KEYBINDS.hasPendingConflict() ? 132 : 104);
        for (int i = start; i < Math.min(entries.size(), start + size); i++) {
            int y = startY + (i - start) * (rowHeight + gap);
            NexusUi.roundedFill(graphics, panelLeft() + 10, y - 2,
                    panelWidth() - 20, rowHeight + 4, 7, 0xD0182227);
        }
    }

    @Override
    public void extractRenderState(
            GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick
    ) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        int left = panelLeft();
        int top = panelTop();
        int right = left + panelWidth();
        List<KeybindManager.Entry> entries = NexusClient.KEYBINDS.entries();
        int size = pageSize();
        int pages = Math.max(1, (entries.size() + size - 1) / size);

        graphics.text(font, "NEXUS  /  KEYBINDS", left + 14, top + 16, ACCENT, true);
        graphics.text(font, "MODULE", left + 16, top + 76, MUTED, true);
        graphics.text(font, "CURRENT KEY", left + Math.max(130, panelWidth() / 2), top + 76,
                MUTED, true);
        graphics.text(font, "STATUS", right - 142, top + 76, MUTED, true);

        int rowHeight = compactLayout() ? 32 : 34;
        int gap = compactLayout() ? 6 : 7;
        int startY = top + (NexusClient.KEYBINDS.hasPendingConflict() ? 132 : 104);
        int nameWidth = Math.max(84, panelWidth() - 260);

        for (int i = page * size; i < Math.min(entries.size(), (page + 1) * size); i++) {
            KeybindManager.Entry entry = entries.get(i);
            int y = startY + (i - page * size) * (rowHeight + gap);

            String moduleName = entry.moduleName();
            while (!moduleName.isEmpty() && font.width(moduleName) > nameWidth) {
                moduleName = moduleName.substring(0, moduleName.length() - 1);
            }
            if (!moduleName.equals(entry.moduleName())) {
                moduleName += "…";
            }

            graphics.text(font, moduleName, left + 18, y + 11, TEXT, true);
            graphics.text(font, entry.keyName(),
                    left + Math.max(130, panelWidth() / 2), y + 11, ACCENT, true);
            graphics.text(font, entry.enabled() ? "ON" : "OFF",
                    right - 142, y + 11, entry.enabled() ? ACCENT : MUTED, true);
        }

        if (NexusClient.KEYBINDS.hasPendingConflict()) {
            graphics.text(font, "KEY ALREADY BOUND TO  " + NexusClient.KEYBINDS.pendingConflictModule(),
                    left + 14, top + 48, DANGER, true);
            graphics.text(font, "Replace its binding with " + NexusClient.KEYBINDS.pendingModule()
                    + " or cancel the operation.", left + 14, top + 62, TEXT, false);
        } else if (NexusClient.KEYBINDS.isCapturing()) {
            graphics.text(font, "PRESS A KEY  •  ESC CANCEL  •  BACKSPACE CLEAR",
                    left + 14, top + 48, DANGER, true);
            graphics.text(font, "WAITING FOR: " + NexusClient.KEYBINDS.capturingModule(),
                    left + 14, top + 62, TEXT, false);
        } else {
            graphics.text(font, "Tap BIND, then press a key. Right Shift is reserved for ClickGUI.",
                    left + 14, top + 48, MUTED, false);
        }

        graphics.text(font, "PAGE " + (page + 1) + " / " + pages,
                left + 104, top + panelHeight() - 31, MUTED, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return true;
    }
}
