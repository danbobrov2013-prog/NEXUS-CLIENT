package dev.nexus.client.visual;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Set;

/**
 * Compatibility placeholder for the former XRay controller.
 *
 * Hidden-block filtering is intentionally disabled. This class remains so
 * existing UI/config references do not break while the renderer hook is absent.
 */
public final class XRayControllerModule {
    private static final XRayControllerModule INSTANCE = new XRayControllerModule();

    private boolean enabled;

    private XRayControllerModule() {
    }

    public static XRayControllerModule get() {
        return INSTANCE;
    }

    public void onTick(Minecraft mc, float dt) {
        // No world-render filtering is performed.
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean value) {
        enabled = value;
    }

    public void toggle() {
        setEnabled(!enabled);
    }

    public Set<Block> getAllowedBlocks() {
        return Set.of();
    }

    public boolean shouldRender(BlockState state) {
        return true;
    }
}
