package infinityitemeditor.mixin;

import infinityitemeditor.config.Config;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ArmorSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Any item can go in a player's armor slots (a block as a hat, and so on), in any game mode,
 * as in the original. On a server without the mod, survival placements are refused there.
 */
@Mixin(ArmorSlot.class)
public abstract class ArmorSlotMixin {
    @Shadow
    @Final
    private LivingEntity owner;

    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void infinityitemeditor$anyItem(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (Config.get().anyItemInArmorSlots && owner instanceof Player && !stack.isEmpty()) {
            cir.setReturnValue(true);
        }
    }
}
