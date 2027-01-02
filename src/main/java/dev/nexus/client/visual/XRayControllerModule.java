package dev.nexus.client.visual;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class XRayControllerModule {
    private static final XRayControllerModule INSTANCE = new XRayControllerModule();

    private boolean enabled = false;

    private static final List<String> DEFAULT_IDS = List.of(
            "diamond_ore", "deepslate_diamond_ore", "ancient_debris",
            "gold_ore", "deepslate_gold_ore",
            "iron_ore", "deepslate_iron_ore",
            "redstone_ore", "deepslate_redstone_ore",
            "lapis_ore", "deepslate_lapis_ore",
            "emerald_ore", "deepslate_emerald_ore",
            "coal_ore", "deepslate_coal_ore",
            "copper_ore", "deepslate_copper_ore",
            "nether_gold_ore", "nether_quartz_ore"
    );

    private final Set<Block> allowedBlocks = new HashSet<>();

    private XRayControllerModule() {
        for (String id : DEFAULT_IDS) {
            Block b = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("minecraft:" + id));
            if (b != null) allowedBlocks.add(b);
        }
    }

    public static XRayControllerModule get() {
        return INSTANCE;
    }

    public void onTick(Minecraft mc, float dt) { }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean v) { this.enabled = v; }
    public void toggle() { setEnabled(!enabled); }

    public Set<Block> getAllowedBlocks() { return allowedBlocks; }

    public boolean shouldRender(BlockState state) {
        if (!enabled) return true;
        return allowedBlocks.contains(state.getBlock());
    }
}
