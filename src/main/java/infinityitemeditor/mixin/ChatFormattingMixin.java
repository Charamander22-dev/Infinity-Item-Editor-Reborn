package infinityitemeditor.mixin;

import infinityitemeditor.config.Config;
import net.minecraft.ChatFormatting;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The original's TextFormattingMixin: formatting codes are not stripped from text, so colors
 * typed with the section sign stay where the game would otherwise remove them.
 */
@Mixin(ChatFormatting.class)
public abstract class ChatFormattingMixin {
    @Inject(method = "stripFormatting", at = @At("HEAD"), cancellable = true)
    private static void infinityitemeditor$keepFormatting(@Nullable String string, CallbackInfoReturnable<String> cir) {
        if (Config.get().keepFormattingCodes) cir.setReturnValue(string);
    }
}
