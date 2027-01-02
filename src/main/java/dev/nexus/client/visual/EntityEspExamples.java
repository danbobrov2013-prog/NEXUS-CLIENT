package dev.nexus.client.visual;

import imgui.ImDrawList;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import java.util.function.Predicate;

/**
 * Usage examples for EntityEspRenderer.
 * Create this class once and reuse it from the host ImGui render callback.
 */
public final class EntityEspExamples {
    private final EntityEspRenderer mobRenderer =
            createRenderer(Mob.class::isInstance);

    private final EntityEspRenderer livingRenderer =
            createRenderer(LivingEntity.class::isInstance);

    private static EntityEspRenderer createRenderer(
            Predicate<LivingEntity> filter
    ) {
        EntityEspRenderer renderer = new EntityEspRenderer(filter, entity -> {});
        renderer.setColor(EntityEspRenderer.rgba(53, 230, 154, 230));
        renderer.setMaxDistance(64.0F);
        renderer.setRenderCallback(renderer::renderAllFeatures);
        return renderer;
    }

    /** Mob.class example. */
    public void renderMobs(ImDrawList drawList, Minecraft minecraft) {
        mobRenderer.render(drawList, minecraft, 32.0F, Mob.class::isInstance);
    }

    /** LivingEntity.class example; matches all LivingEntity subclasses. */
    public void renderLivingEntities(ImDrawList drawList, Minecraft minecraft) {
        livingRenderer.render(
                drawList,
                minecraft,
                48.0F,
                LivingEntity.class::isInstance
        );
    }
}
