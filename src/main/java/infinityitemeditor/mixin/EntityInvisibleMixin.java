package infinityitemeditor.mixin;

import infinityitemeditor.config.Config;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Client-side toggle to render invisible players, armor stands, item frames, and other entities
 * as completely visible (as if invisibility were not applied).
 */
@Mixin(Entity.class)
public abstract class EntityInvisibleMixin {
    @Shadow
    public abstract Level level();

    @Inject(method = "isInvisible", at = @At("HEAD"), cancellable = true)
    private void infinity$showInvisible(CallbackInfoReturnable<Boolean> cir) {
        if (Config.get().invisibleEntitiesVisible && level() != null && level().isClientSide()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "isInvisibleTo", at = @At("HEAD"), cancellable = true)
    private void infinity$showInvisibleTo(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (Config.get().invisibleEntitiesVisible && level() != null && level().isClientSide()) {
            cir.setReturnValue(false);
        }
    }
}
