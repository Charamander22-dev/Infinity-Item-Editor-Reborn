package infinityitemeditor.mixin;

import infinityitemeditor.render.DisguiseReveal;
import infinityitemeditor.render.MobHeldItems;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fills in any mob's held items for {@link MobHeldItems} and reveals disguised player nametags. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL"))
    private void infinityitemeditor$hands(LivingEntity entity, LivingEntityRenderState state, float partialTicks, CallbackInfo ci) {
        MobHeldItems.extract((LivingEntityRenderer<?, ?, ?>) (Object) this, entity, state);
        DisguiseReveal.extract(entity, state, partialTicks);
    }
}
