package infinityitemeditor.mixin;

import infinityitemeditor.config.Config;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * The chat reveal toggle: while on, each chat line is drawn with its obfuscated (§k) parts as
 * plain text. Only the drawing changes, so turning it off scrambles them again.
 */
@Mixin(targets = {
        "net.minecraft.client.gui.components.ChatComponent$DrawingBackgroundGraphicsAccess",
        "net.minecraft.client.gui.components.ChatComponent$DrawingFocusedGraphicsAccess"
})
public abstract class ChatLineMixin {
    @ModifyVariable(method = "handleMessage", at = @At("HEAD"), argsOnly = true)
    private FormattedCharSequence infinityitemeditor$reveal(FormattedCharSequence message) {
        if (!Config.get().chatRevealObfuscated) return message;
        return sink -> message.accept((position, style, codepoint) ->
                sink.accept(position, style.isObfuscated() ? style.withObfuscated(false) : style, codepoint));
    }
}
