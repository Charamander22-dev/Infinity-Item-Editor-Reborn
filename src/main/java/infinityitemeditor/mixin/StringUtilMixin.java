package infinityitemeditor.mixin;

import infinityitemeditor.config.Config;
import net.minecraft.util.StringUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * As in the original: the section sign can be typed in text fields, so color codes work in
 * world names, server names, signs and books. Vanilla servers reject it in chat messages.
 */
@Mixin(StringUtil.class)
public abstract class StringUtilMixin {
    @Inject(method = "isAllowedChatCharacter", at = @At("HEAD"), cancellable = true)
    private static void infinityitemeditor$allowSectionSign(int c, CallbackInfoReturnable<Boolean> cir) {
        if (c == '§' && Config.get().allowSectionSign) cir.setReturnValue(true);
    }
}
