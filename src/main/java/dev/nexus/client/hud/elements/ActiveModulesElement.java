package dev.nexus.client.hud.elements;

import dev.nexus.client.NexusClient;
import dev.nexus.client.hud.AbstractHudElement;
import dev.nexus.client.hud.HudRenderUtil;
import dev.nexus.client.module.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.stream.Collectors;

public final class ActiveModulesElement extends AbstractHudElement {
    private String cached = "ACTIVE: —";
    public ActiveModulesElement(int x, int y) { super("active_modules", "Active Modules", false, x, y); }
    @Override public void update(Minecraft mc) {
        String names = NexusClient.MODULES.all().stream()
                .filter(Module::isEnabled).map(Module::name).limit(8)
                .collect(Collectors.joining(", "));
        cached = names.isEmpty() ? "ACTIVE: —" : "ACTIVE: " + names;
    }
    @Override public int getWidth(Minecraft mc) { return HudRenderUtil.width(mc, cached); }
    @Override public int getHeight(Minecraft mc) { return 10; }
    @Override public void render(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                                 float scale, float opacity) {
        HudRenderUtil.text(gfx, mc, cached, x, y, 0xFF35E69A, opacity);
    }
}
