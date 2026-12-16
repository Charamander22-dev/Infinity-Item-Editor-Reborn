package infinityitemeditor.mixin;

import infinityitemeditor.core.CursedItemLog;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Records the items sent to the server in creative mode, for {@link CursedItemLog}. */
@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {
    @Inject(method = "handleCreativeModeItemAdd", at = @At("HEAD"))
    private void infinityitemeditor$recordAdd(ItemStack clicked, int slot, CallbackInfo ci) {
        CursedItemLog.sent(clicked, "slot " + slot);
    }

    @Inject(method = "handleCreativeModeItemDrop", at = @At("HEAD"))
    private void infinityitemeditor$recordDrop(ItemStack clicked, CallbackInfo ci) {
        CursedItemLog.sent(clicked, "drop");
    }
}
