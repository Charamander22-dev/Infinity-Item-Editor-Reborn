package infinityitemeditor.mixin;

import infinityitemeditor.config.Config;
import net.minecraft.world.level.block.BarrierBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.StructureVoidBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The barrier toggle (B): while on, the invisible blocks a player can place render as solid
 * blocks: barriers (with the barrier texture, as in the original mod), light blocks (with their
 * level icon) and structure voids. The models are the overrides in assets/minecraft/models/block.
 */
@Mixin({BarrierBlock.class, LightBlock.class, StructureVoidBlock.class})
public abstract class BarrierBlockMixin {
    @Inject(method = "getRenderShape", at = @At("HEAD"), cancellable = true)
    private void infinityitemeditor$visibleBarrier(BlockState state, CallbackInfoReturnable<RenderShape> cir) {
        Config config = Config.get();
        if (!config.barriersVisible) return;
        Object block = this;
        boolean shown = block instanceof BarrierBlock ? config.barrierShowBarriers
                : block instanceof LightBlock ? config.barrierShowLightBlocks
                : config.barrierShowStructureVoids;
        if (shown) cir.setReturnValue(RenderShape.MODEL);
    }
}
