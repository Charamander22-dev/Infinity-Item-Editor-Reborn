package infinityitemeditor.mixin;

import infinityitemeditor.config.Config;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.util.StringDecomposer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The original's TextProcessingMixin: a section sign that does not start a formatting code is
 * drawn instead of being swallowed together with the character after it. Valid codes still format.
 */
@Mixin(StringDecomposer.class)
public abstract class StringDecomposerMixin {
    @Inject(method = "iterateFormatted(Ljava/lang/String;ILnet/minecraft/network/chat/Style;Lnet/minecraft/network/chat/Style;Lnet/minecraft/util/FormattedCharSink;)Z",
            at = @At("HEAD"), cancellable = true)
    private static void infinityitemeditor$showSectionSigns(String string, int offset, Style currentStyle, Style resetStyle, FormattedCharSink output,
                                                            CallbackInfoReturnable<Boolean> cir) {
        if (!Config.get().showSectionSigns) return;
        int size = string.length();
        Style style = currentStyle;
        for (int i = offset; i < size; i++) {
            char ch = string.charAt(i);
            if (ch == 167 && i + 1 < size) {
                ChatFormatting formatting = ChatFormatting.getByCode(string.charAt(i + 1));
                if (formatting != null) {
                    style = formatting == ChatFormatting.RESET ? resetStyle : style.applyLegacyFormat(formatting);
                    i++;
                    continue;
                }
            }
            if (Character.isHighSurrogate(ch)) {
                if (i + 1 >= size) {
                    if (!output.accept(i, style, 65533)) {
                        cir.setReturnValue(false);
                        return;
                    }
                    break;
                }
                char low = string.charAt(i + 1);
                if (Character.isLowSurrogate(low)) {
                    if (!output.accept(i, style, Character.toCodePoint(ch, low))) {
                        cir.setReturnValue(false);
                        return;
                    }
                    i++;
                } else if (!output.accept(i, style, 65533)) {
                    cir.setReturnValue(false);
                    return;
                }
            } else if (!output.accept(i, style, Character.isSurrogate(ch) ? 65533 : ch)) {
                cir.setReturnValue(false);
                return;
            }
        }
        cir.setReturnValue(true);
    }
}
