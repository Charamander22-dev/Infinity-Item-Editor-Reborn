package infinityitemeditor.mixin;

import infinityitemeditor.tabs.ModTabs;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The game hides a tab with no items, but the editor's world-dependent tabs (saved items, nearby
 * blocks...) are only filled when selected, so they would never show. They are always shown.
 */
@Mixin(CreativeModeTab.class)
public abstract class CreativeModeTabMixin {
    @Inject(method = "shouldDisplay", at = @At("HEAD"), cancellable = true)
    private void infinityitemeditor$alwaysShow(CallbackInfoReturnable<Boolean> cir) {
        if (ModTabs.isDynamic((CreativeModeTab) (Object) this)) cir.setReturnValue(true);
    }
}
