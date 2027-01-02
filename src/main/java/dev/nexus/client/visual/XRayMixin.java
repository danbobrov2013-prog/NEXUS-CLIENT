package dev.nexus.client.mixin;

import dev.nexus.client.visual.XRayControllerModule;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockRenderDispatcher.class)
public class XRayMixin {

    @Inject(method = "renderSingleBlock", at = @At("HEAD"), cancellable = true)
    private void nexus$xraySkipBlock(
            BlockState state,
            BlockPos pos,
            com.mojang.blaze3d.vertex.PoseStack poseStack,
            com.mojang.blaze3d.vertex.VertexConsumer consumer,
            boolean checkSides,
            net.minecraft.world.level.Level level,
            CallbackInfo ci
    ) {
        if (XRayControllerModule.get().isEnabled()
                && !XRayControllerModule.get().shouldRender(state)) {
            ci.cancel();
        }
    }
}
