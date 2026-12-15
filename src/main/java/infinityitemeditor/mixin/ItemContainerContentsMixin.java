package infinityitemeditor.mixin;

import infinityitemeditor.config.Config;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/** With the grid preview on, the "Item x3 / and 5 more..." text lines are left out, as in the original. */
@Mixin(ItemContainerContents.class)
public abstract class ItemContainerContentsMixin {
    @Inject(method = "addToTooltip", at = @At("HEAD"), cancellable = true)
    private void infinityitemeditor$hideTextList(Item.TooltipContext context, Consumer<Component> consumer, TooltipFlag flag,
                                                 DataComponentGetter components, CallbackInfo ci) {
        if (Config.get().containerTooltipPreview && ((ItemContainerContents) (Object) this).nonEmptyItemCopyStream().findAny().isPresent()) {
            ci.cancel();
        }
    }
}
