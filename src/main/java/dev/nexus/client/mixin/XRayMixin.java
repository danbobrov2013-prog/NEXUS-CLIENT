package dev.nexus.client.mixin;

import dev.nexus.client.visual.XRayControllerModule;
import net.minecraft.client.renderer.block.BlockModelRenderer;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockModelRenderer.class)
public class XRayMixin {

    // В 26.1.2 рендер блоков переписан; пробуем отменить отрисовку на уровне BlockModelRenderer.
    @Inject(method = "renderBlock", at = @At("HEAD"), cancellable = true)
    private void nexus$xraySkipBlock(
            BlockState state,
            CallbackInfo ci
    ) {
        if (XRayControllerModule.get().isEnabled()
                && !XRayControllerModule.get().shouldRender(state)) {
            ci.cancel();
        }
    }
}
