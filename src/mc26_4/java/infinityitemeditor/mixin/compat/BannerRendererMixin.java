package infinityitemeditor.mixin.compat;

import infinityitemeditor.render.SpectrumShield;
import net.minecraft.client.renderer.blockentity.BannerRenderer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.ColorCollection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** While a Spectrum Shield is drawn, white pattern layers take the rainbow color (26.4). */
@Mixin(BannerRenderer.class)
public abstract class BannerRendererMixin {
    @Redirect(method = "submitPatternLayer",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/ColorCollection;pick(Lnet/minecraft/world/item/DyeColor;)Ljava/lang/Object;"))
    private static Object infinityitemeditor$rainbow(ColorCollection<?> colors, DyeColor color) {
        if (color == DyeColor.WHITE && SpectrumShield.ACTIVE.get()) return SpectrumShield.color();
        return colors.pick(color);
    }
}
