package infinityitemeditor.mixin;

import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Creative tabs refuse any stack that is not exactly one item ("Stack size must be exactly 1").
 * The editor's tabs show real stacks (nearby blocks, player inventories, containers), so the
 * check sees a count of 1 and the stack keeps its real count in the tab.
 */
@Mixin(targets = "net.minecraft.world.item.CreativeModeTab$ItemDisplayBuilder")
public abstract class ItemDisplayBuilderMixin {
    @Redirect(method = "accept", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getCount()I"))
    private int infinityitemeditor$allowStacks(ItemStack stack) {
        return 1;
    }
}
