package dev.nexus.client.hud.elements;

import dev.nexus.client.NexusClient;
import dev.nexus.client.hud.AbstractHudElement;
import dev.nexus.client.hud.HudRenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Collectors;

public final class ItemCounterElement extends AbstractHudElement {
    private final Set<String> configured = new LinkedHashSet<>(
            Set.of("arrow", "food", "totem_of_undying"));
    private String cached = "AR 0  FOOD 0  TOTEM 0";

    public ItemCounterElement(int x, int y) { super("items", "Item Counter", false, x, y); }
    @Override public int getWidth(Minecraft mc) { return HudRenderUtil.width(mc, cached); }
    @Override public int getHeight(Minecraft mc) { return 10; }

    public Set<String> configuredItems() { return Set.copyOf(configured); }

    public void setConfiguredItems(String commaSeparated) {
        configured.clear();
        if (commaSeparated != null) {
            for (String item : commaSeparated.split(",")) {
                String value = item.trim().toLowerCase(Locale.ROOT);
                if (value.matches("[a-z0-9_]+")) configured.add(value);
            }
        }
        saveSettings();
    }

    public void loadSettings() {
        Path path = path();
        if (!Files.isRegularFile(path)) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            p.load(in);
            String list = p.getProperty("items", "arrow,food,totem_of_undying");
            configured.clear();
            for (String item : list.split(",")) {
                String value = item.trim().toLowerCase(Locale.ROOT);
                if (value.matches("[a-z0-9_]+")) configured.add(value);
            }
        } catch (IOException ex) {
            NexusClient.LOGGER.warn("Could not load item counter settings", ex);
        }
    }

    public void saveSettings() {
        Properties p = new Properties();
        p.setProperty("items", configured.stream().collect(Collectors.joining(",")));
        try {
            Files.createDirectories(path().getParent());
            try (OutputStream out = Files.newOutputStream(path())) {
                p.store(out, "NEXUS item counter; supported names: arrow, food, totem_of_undying");
            }
        } catch (IOException ex) {
            NexusClient.LOGGER.warn("Could not save item counter settings", ex);
        }
    }

    @Override public void update(Minecraft mc) {
        if (mc.player == null) { cached = "ITEMS: --"; return; }
        int arrows = 0, food = 0, totems = 0;
        for (ItemStack stack : mc.player.getInventory().getNonEquipmentItems()) {
            if (stack.isEmpty()) continue;
            if (configured.contains("arrow") && (stack.is(Items.ARROW)
                    || stack.is(Items.SPECTRAL_ARROW) || stack.is(Items.TIPPED_ARROW))) arrows += stack.getCount();
            if (configured.contains("food") && stack.get(DataComponents.FOOD) != null) food += stack.getCount();
            if (configured.contains("totem_of_undying") && stack.is(Items.TOTEM_OF_UNDYING)) totems += stack.getCount();
        }
        cached = "AR " + arrows + "  FOOD " + food + "  TOTEM " + totems;
    }

    @Override public void render(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y,
                                 float scale, float opacity) {
        HudRenderUtil.text(gfx, mc, cached, x, y, 0xFFF1F7F4, opacity);
    }

    private Path path() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config")
                .resolve("nexus-item-counter.properties");
    }
}
