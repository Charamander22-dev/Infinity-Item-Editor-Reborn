package infinityitemeditor.mixin;

import infinityitemeditor.config.Config;
import net.minecraft.world.level.block.BarrierBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The barrier toggle (B): while on, barriers render as solid blocks with the barrier texture,
 * as in the original mod. The model is the override in assets/minecraft/models/block/barrier.json.
 */
@Mixin(BarrierBlock.class)
public abstract class BarrierBlockMixin {
    @Inject(method = "getRenderShape", at = @At("HEAD"), cancellable = true)
    private void infinityitemeditor$visibleBarrier(BlockState state, CallbackInfoReturnable<RenderShape> cir) {
        if (Config.get().barriersVisible) cir.setReturnValue(RenderShape.MODEL);
    }
}
