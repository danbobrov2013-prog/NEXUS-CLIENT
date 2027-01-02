package dev.nexus.client.gui;

import dev.nexus.client.NexusClient;
import dev.nexus.client.config.ClientConfig;
import dev.nexus.client.config.ProfileManager;
import dev.nexus.client.config.ThemeManager;
import dev.nexus.client.hud.HudElement;
import dev.nexus.client.hud.HudEditor;
import dev.nexus.client.hud.HudManager;
import dev.nexus.client.ui.ToastManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;

/** One mobile-friendly home for HUD controls, profiles, themes and changelog. */
public final class NexusToolsScreen extends Screen {
    private enum Page { HUD, PROFILES, ABOUT }
    private final Screen parent;
    private final ProfileManager profiles = NexusClient.CONFIG_PROFILES;
    private Page page = Page.HUD;
    private String profileName = "default";
    private int listPage;

    public NexusToolsScreen(Screen parent) {
        super(Component.literal("NEXUS TOOLS"));
        this.parent = parent;
    }

    private int pageSize() {
        return Math.max(1, Math.min(9, (height - 220) / 34));
    }

    private ThemeManager.Theme theme() {
        return ThemeManager.INSTANCE.current();
    }

    @Override
    protected void init() {
        clearWidgets();
        int margin = 8;
        int gap = 6;
        int buttonHeight = 32;
        int tabWidth = Math.max(48, (width - margin * 2 - gap * 2) / 3);
        addRenderableWidget(Button.builder(Component.literal("HUD"), b -> {
            page = Page.HUD; listPage = 0; init();
        }).bounds(margin, 28, tabWidth, buttonHeight).build());
        addRenderableWidget(Button.builder(Component.literal("PROFILES"), b -> {
            page = Page.PROFILES; init();
        }).bounds(margin + tabWidth + gap, 28, tabWidth, buttonHeight).build());
        addRenderableWidget(Button.builder(Component.literal("ABOUT"), b -> {
            page = Page.ABOUT; init();
        }).bounds(margin + (tabWidth + gap) * 2, 28, tabWidth, buttonHeight).build());

        int footerY = height - 42;
        addRenderableWidget(Button.builder(Component.literal("BACK"), b ->
                Minecraft.getInstance().setScreen(parent))
                .bounds(8, footerY, 76, 32).build());

        if (page == Page.HUD) {
            buildHudPage();
        } else if (page == Page.PROFILES) {
            buildProfilesPage();
        } else {
            buildAboutPage();
        }
    }

    private void buildHudPage() {
        List<HudElement> elements = HudManager.INSTANCE.getAll();
        int size = pageSize();
        int maxPages = Math.max(1, (elements.size() + size - 1) / size);
        listPage = Math.max(0, Math.min(listPage, maxPages - 1));
        int start = listPage * size;
        int rowY = 110;
        int rowGap = 34;
        int toggleWidth = 74;

        for (int i = start; i < Math.min(elements.size(), start + size); i++) {
            HudElement element = elements.get(i);
            int y = rowY + (i - start) * rowGap;
            int toggleX = width - toggleWidth - 10;
            addRenderableWidget(Button.builder(Component.literal(element.isEnabled() ? "ON" : "OFF"), b -> {
                element.setEnabled(!element.isEnabled());
                HudManager.INSTANCE.save();
                init();
            }).bounds(toggleX, y, toggleWidth, 30).build());
        }

        int footerY = height - 80;
        addRenderableWidget(Button.builder(Component.literal("EDIT HUD"), b ->
                Minecraft.getInstance().setScreen(new HudEditor(this)))
                .bounds(92, footerY, 98, 32).build());
        addRenderableWidget(Button.builder(Component.literal("RESET POS"), b -> {
            HudManager.INSTANCE.resetPositions();
            HudManager.INSTANCE.save();
            ToastManager.INSTANCE.push("HUD positions reset");
        }).bounds(196, footerY, 92, 32).build());
        addRenderableWidget(Button.builder(Component.literal("SAVE"), b -> {
            HudManager.INSTANCE.save();
            ToastManager.INSTANCE.push("HUD saved");
        }).bounds(Math.max(8, width - 84), footerY, 76, 32).build());

        if (maxPages > 1) {
            addRenderableWidget(Button.builder(Component.literal("PREV"), b -> {
                listPage = Math.max(0, listPage - 1); init();
            }).bounds(width / 2 - 84, height - 42, 74, 32).build());
            addRenderableWidget(Button.builder(Component.literal("NEXT"), b -> {
                listPage = Math.min(maxPages - 1, listPage + 1); init();
            }).bounds(width / 2 + 10, height - 42, 74, 32).build());
        }
        addRenderableWidget(Button.builder(Component.literal("PERF " +
                (ClientConfig.INSTANCE.isPerformanceMode() ? "ON" : "OFF")), b -> {
            ClientConfig.INSTANCE.setPerformanceMode(!ClientConfig.INSTANCE.isPerformanceMode());
            init();
        }) .bounds(width - 116, 64, 106, 30).build());
    }

    private void buildProfilesPage() {
        int left = 10;
        int gap = 6;
        int footerY = height - 80;
        int btnW = Math.max(48, (width - left * 2 - gap * 2) / 3);

        addRenderableWidget(Button.builder(Component.literal("NAME −"), b -> {
            if (!profileName.isEmpty()) profileName = profileName.substring(0, profileName.length() - 1);
        }).bounds(left, 82, btnW, 32).build());
        addRenderableWidget(Button.builder(Component.literal("NEW"), b -> {
            if (profiles.createProfile(profileName)) {
                profiles.switchProfile(profileName);
                ToastManager.INSTANCE.push("Profile created");
            } else ToastManager.INSTANCE.push("Name exists or is invalid");
            init();
        }).bounds(left + btnW + gap, 82, btnW, 32).build());
        addRenderableWidget(Button.builder(Component.literal("SAVE"), b -> {
            ToastManager.INSTANCE.push(profiles.saveProfile(profileName) ? "Profile saved" : "Save failed");
        }).bounds(left + (btnW + gap) * 2, 82, btnW, 32).build());

        addRenderableWidget(Button.builder(Component.literal("LOAD"), b -> {
            ToastManager.INSTANCE.push(profiles.switchProfile(profileName) ? "Profile loaded" : "Profile not found");
        }).bounds(left, 122, btnW, 32).build());
        addRenderableWidget(Button.builder(Component.literal("DELETE"), b -> {
            ToastManager.INSTANCE.push(profiles.deleteProfile(profileName) ? "Profile deleted" : "Delete failed");
            init();
        }).bounds(left + btnW + gap, 122, btnW, 32).build());
        addRenderableWidget(Button.builder(Component.literal("RENAME"), b -> {
            String current = profiles.activeProfile();
            ToastManager.INSTANCE.push(profiles.renameProfile(current, profileName) ? "Profile renamed" : "Rename failed");
            init();
        }).bounds(left + (btnW + gap) * 2, 122, btnW, 32).build());

        addRenderableWidget(Button.builder(Component.literal("EXPORT"), b -> {
            String json = profiles.exportProfile(profileName);
            if (!json.isBlank()) {
                Minecraft.getInstance().keyboardHandler.setClipboard(json);
                ToastManager.INSTANCE.push("JSON copied to clipboard");
            } else ToastManager.INSTANCE.push("Profile not found");
        }).bounds(left, footerY, btnW, 32).build());
        addRenderableWidget(Button.builder(Component.literal("IMPORT"), b -> {
            String clipboard = Minecraft.getInstance().keyboardHandler.getClipboard();
            ToastManager.INSTANCE.push(profiles.importProfile(clipboard) ? "Profile imported" : "Invalid JSON");
            init();
        }).bounds(left + btnW + gap, footerY, btnW, 32).build());

        List<String> names = profiles.listProfiles();
        addRenderableWidget(Button.builder(Component.literal("NEXT PROFILE"), b -> {
            if (!names.isEmpty()) {
                int index = names.indexOf(profileName);
                profileName = names.get((index + 1 + names.size()) % names.size());
            }
            init();
        }).bounds(left + (btnW + gap) * 2, footerY, btnW, 32).build());
    }

    private void buildAboutPage() {
        int footerY = height - 80;
        int themeColumns = ThemeManager.Theme.values().length;
        int themeGap = 6;
        int w = Math.max(42, (width - 20 - themeGap * (themeColumns - 1)) / themeColumns);
        int themeY = Math.max(228, height - 120);
        for (int i = 0; i < ThemeManager.Theme.values().length; i++) {
            ThemeManager.Theme selected = ThemeManager.Theme.values()[i];
            addRenderableWidget(Button.builder(Component.literal(selected.name()), b -> {
                ThemeManager.INSTANCE.setTheme(selected);
                init();
            }).bounds(10 + i * (w + 6), themeY, w, 32).build());
        }

        addRenderableWidget(Button.builder(Component.literal("RESET ALL"), b ->
                Minecraft.getInstance().setScreen(new NexusResetConfirmScreen(this)))
                .bounds(10, footerY, Math.max(100, width - 20), 32).build());
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (page == Page.PROFILES && event.isAllowedChatCharacter()
                && profileName.length() < 32) {
            profileName += event.codepointAsString();
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (page == Page.PROFILES && event.key() == GLFW.GLFW_KEY_BACKSPACE) {
            if (!profileName.isEmpty()) profileName = profileName.substring(0, profileName.length() - 1);
            return true;
        }
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            Minecraft.getInstance().setScreen(parent);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor gfx, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(gfx, mouseX, mouseY, partialTick);
        gfx.fill(0, 0, width, height, theme().background);
        gfx.fill(0, 0, width, 22, theme().accent1);
        gfx.text(font, "NEXUS TOOLS  /  " + page.name(), 10, 7, theme().background, true);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gfx, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(gfx, mouseX, mouseY, partialTick);
        gfx.text(font, "NEXUS CLIENT  " + NexusClient.VERSION, 10, 12,
                theme().text, false);

        if (page == Page.HUD) {
            gfx.text(font, "HUD ELEMENTS", 10, 64, theme().accent1, true);
            List<HudElement> elements = HudManager.INSTANCE.getAll();
            int size = pageSize();
            int start = listPage * size;
            for (int i = start; i < Math.min(elements.size(), start + size); i++) {
                HudElement element = elements.get(i);
                int y = 122 + (i - start) * 34;
                gfx.fill(8, y - 3, width - 8, y + 29, theme().background | 0xCC000000);
                gfx.text(font, element.getDisplayName(), 16, y + 9, theme().text, true);
            }
        } else if (page == Page.PROFILES) {
            gfx.text(font, "PROFILE NAME  (TYPE HERE)", 10, 64, theme().accent1, true);
            gfx.fill(8, 82, width - 8, 114, 0xCC141D22);
            gfx.text(font, profileName + "_", 16, 94, theme().text, true);
            gfx.text(font, "ACTIVE: " + profiles.activeProfile(), 10, 164, theme().text, false);
            gfx.text(font, "SAVED: " + String.join(", ", profiles.listProfiles()), 10, 180, theme().text, false);
        } else {
            gfx.text(font, "VERSION  " + NexusClient.VERSION, 10, 64, theme().accent1, true);
            gfx.text(font, "AUTHORS  NEXUS CONTRIBUTORS", 10, 84, 0xFFF1F7F4, false);
            gfx.text(font, "GITHUB  github.com/danbobrov2013-prog/NEXUS-CLIENT",
                    10, 104, theme().accent2, false);
            gfx.text(font, "CHANGELOG", 10, 138, theme().accent1, true);
            gfx.text(font, "• Native HUD registry and touch HUD editor", 10, 158, theme().text, false);
            gfx.text(font, "• JSON profiles, theme presets and toast queue", 10, 174, theme().text, false);
            gfx.text(font, "• FCL sizing, keybinds and performance option", 10, 190, theme().text, false);
            gfx.text(font, "• Local Zoom, Fullbright, AutoTool and Sprint", 10, 206, theme().text, false);
        }
    }

    @Override public boolean isPauseScreen() { return false; }
}
