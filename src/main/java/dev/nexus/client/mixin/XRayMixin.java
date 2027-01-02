package dev.nexus.client.mixin;

import dev.nexus.client.visual.XRayControllerModule;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockRenderView;
import net.minecraft.world.level.block.state.BlockState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockRenderManager.class)
public class XRayMixin {

    @Inject(method = "renderBlock", at = @At("HEAD"), cancellable = true)
    private void nexus$xraySkipBlock(
            BlockState state,
            BlockPos pos,
            BlockRenderView world,
            PoseStack poseStack,
            VertexConsumer consumer,
            boolean cull,
            RandomSource random,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (XRayControllerModule.get().isEnabled()
                && !XRayControllerModule.get().shouldRender(state)) {
            cir.setReturnValue(false);
        }
    }
}
