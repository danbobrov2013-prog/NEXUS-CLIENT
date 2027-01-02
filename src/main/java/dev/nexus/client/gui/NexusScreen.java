package dev.nexus.client.gui;

import dev.nexus.client.NexusClient;
import dev.nexus.client.combat.TargetInspectorModule;
import dev.nexus.client.gui.HudEditorScreen;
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

public final class NexusScreen extends Screen {
    private static final int PANEL = 0xF0181B27;
    private static final int PANEL_LIGHT = 0xFF202638;
    private static final int ACCENT = 0xFF8B6CFF;
    private static final int TEXT = 0xFFF2F3FA;
    private static final int MUTED = 0xFF9AA3B7;

    private final ModuleManager modules;
    private ModuleCategory selectedCategory = ModuleCategory.VISUALS;
    private String search = "";
    private boolean targetHudSettings;

    public NexusScreen(ModuleManager modules) {
        super(Component.literal("NEXUS CLIENT"));
        this.modules = modules;
    }

    @Override
    protected void init() {
        rebuildNexusWidgets();
    }

    private void rebuildNexusWidgets() {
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
                        targetHudSettings = false;
                        rebuildNexusWidgets();
                    })
                    .bounds(left + 18, categoryY, 142, 20)
                    .build());
            categoryY += 31;
        }

        if (targetHudSettings) {
            addTargetHudSettingsWidgets(left, top);
        } else {
            addModuleWidgets(left, top);
        }

        addRenderableWidget(Button.builder(Component.literal("CLOSE"), button -> onClose())
                .bounds(left + 500, top + 345, 80, 20)
                .build());
    }

    private void addModuleWidgets(int left, int top) {
        List<Module> visible = modules.byCategory(selectedCategory).stream()
                .filter(module -> search.isBlank()
                        || module.name().toLowerCase(Locale.ROOT)
                        .contains(search.toLowerCase(Locale.ROOT)))
                .toList();

        int rowY = top + 92;
        for (Module module : visible) {
            boolean isTargetHud = module.name().equalsIgnoreCase("Target HUD");
            int moduleButtonWidth = isTargetHud ? 292 : 390;

            addRenderableWidget(Button.builder(
                    Component.literal(module.name() + (module.isEnabled() ? "   [ON]" : "   [OFF]")),
                    button -> {
                        module.toggle();
                        rebuildNexusWidgets();
                    })
                    .bounds(left + 190, rowY, moduleButtonWidth, 20)
                    .build());

            if (isTargetHud) {
                addRenderableWidget(Button.builder(
                        Component.literal("SETTINGS"),
                        button -> {
                            targetHudSettings = true;
                            selectedCategory = ModuleCategory.HUD;
                            rebuildNexusWidgets();
                        })
                        .bounds(left + 490, rowY, 90, 20)
                        .build());
            }

            rowY += 38;
        }
    }

    private void addTargetHudSettingsWidgets(int left, int top) {
        TargetInspectorModule hud = NexusClient.TARGET_HUD;

        int firstRow = top + 108;
        int secondRow = top + 148;
        int thirdRow = top + 188;
        int fourthRow = top + 228;

        addRenderableWidget(Button.builder(Component.literal("-"), button -> {
            hud.setRange(hud.getRange() - 0.5F);
            rebuildNexusWidgets();
        }).bounds(left + 430, firstRow, 34, 20).build());

        addRenderableWidget(Button.builder(Component.literal("+"), button -> {
            hud.setRange(hud.getRange() + 0.5F);
            rebuildNexusWidgets();
        }).bounds(left + 474, firstRow, 34, 20).build());

        addRenderableWidget(Button.builder(Component.literal("-"), button -> {
            hud.setFov(hud.getFov() - 10.0F);
            rebuildNexusWidgets();
        }).bounds(left + 430, secondRow, 34, 20).build());

        addRenderableWidget(Button.builder(Component.literal("+"), button -> {
            hud.setFov(hud.getFov() + 10.0F);
            rebuildNexusWidgets();
        }).bounds(left + 474, secondRow, 34, 20).build());

        addRenderableWidget(Button.builder(
                Component.literal("CHANGE"),
                button -> {
                    hud.setSort(nextSort(hud.getSort()));
                    rebuildNexusWidgets();
                })
                .bounds(left + 430, thirdRow, 110, 20)
                .build());

        addRenderableWidget(Button.builder(
                Component.literal("CHANGE"),
                button -> {
                    hud.setHudAnchor(hud.getHudAnchor().next());
                    rebuildNexusWidgets();
                })
                .bounds(left + 430, fourthRow, 110, 20)
                .build());

        addRenderableWidget(Button.builder(
                Component.literal("RESET DEFAULTS"),
                button -> {
                    hud.resetSettings();
                    rebuildNexusWidgets();
                })
                .bounds(left + 190, top + 278, 150, 20)
                .build());

        addRenderableWidget(Button.builder(
                Component.literal("HUD EDITOR"),
                button -> Minecraft.getInstance().setScreen(
                        new HudEditorScreen(hud, () ->
                                Minecraft.getInstance().setScreen(new NexusScreen(modules)))
                ))
                .bounds(left + 360, top + 278, 120, 20)
                .build());

        addRenderableWidget(Button.builder(
                Component.literal("SAVE SETTINGS"),
                button -> hud.saveSettings())
                .bounds(left + 190, top + 310, 150, 20)
                .build());

        addRenderableWidget(Button.builder(
                Component.literal("BACK"),
                button -> {
                    targetHudSettings = false;
                    rebuildNexusWidgets();
                })
                .bounds(left + 400, top + 345, 80, 20)
                .build());
    }

    private TargetInspectorModule.TargetSort nextSort(
            TargetInspectorModule.TargetSort current
    ) {
        TargetInspectorModule.TargetSort[] values =
                TargetInspectorModule.TargetSort.values();
        return values[(current.ordinal() + 1) % values.length];
    }

    @Override
    public void extractBackground(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);

        int panelWidth = 620;
        int panelHeight = 390;
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;

        graphics.fill(left, top, left + panelWidth, top + panelHeight, PANEL);
        graphics.fill(left, top, left + panelWidth, top + 3, ACCENT);
        graphics.fill(left + 1, top + 1, left + 170, top + panelHeight - 1, PANEL_LIGHT);
        graphics.fill(left + 170, top + 54, left + 171, top + panelHeight - 18, 0x553B4358);
    }

    @Override
    public void extractRenderState(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        int left = (width - 620) / 2;
        int top = (height - 390) / 2;

        graphics.text(font, "NEXUS", left + 20, top + 18, TEXT, false);
        graphics.text(font, "CLIENT  /  26.1.2", left + 78, top + 19, ACCENT, false);
        graphics.text(font, "MODULAR CLIENT INTERFACE", left + 20, top + 43, MUTED, false);

        if (targetHudSettings) {
            TargetInspectorModule hud = NexusClient.TARGET_HUD;
            graphics.text(font, "TARGET HUD SETTINGS",
                    left + 190, top + 66, TEXT, false);
            graphics.text(font,
                    String.format(Locale.ROOT, "RANGE    %.1f BLOCKS", hud.getRange()),
                    left + 200, top + 116, MUTED, false);
            graphics.text(font,
                    String.format(Locale.ROOT, "FIELD OF VIEW    %.0f DEG", hud.getFov()),
                    left + 200, top + 156, MUTED, false);
            graphics.text(font, "TARGET SORT    " + hud.getSort().name(),
                    left + 200, top + 196, MUTED, false);
            graphics.text(font, "HUD POSITION    " + hud.getHudAnchor().label(),
                    left + 200, top + 236, MUTED, false);
            graphics.text(font,
                    String.format(Locale.ROOT, "PANEL SCALE    %.2f", hud.getScale()),
                    left + 200, top + 252, MUTED, false);
            graphics.text(font,
                    "Applies to non-player entities in local singleplayer.",
                    left + 200, top + 268, MUTED, false);
        } else {
            graphics.text(font, selectedCategory.title().toUpperCase(),
                    left + 190, top + 66, TEXT, false);
            graphics.text(font,
                    "Modules are local toggles; visual tools are for worlds you control.",
                    left + 190, top + 82, MUTED, false);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
