package infinityitemeditor.mixin.compat;

import infinityitemeditor.render.SpectrumShield;
import net.minecraft.client.renderer.blockentity.BannerRenderer;
import net.minecraft.world.item.DyeColor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** While a Spectrum Shield is drawn, white pattern layers take the rainbow color (26.3). */
@Mixin(BannerRenderer.class)
public abstract class BannerRendererMixin {
    @Redirect(method = "submitPatternLayer",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/DyeColor;getTextureDiffuseColor()I"))
    private static int infinityitemeditor$rainbow(DyeColor color) {
        if (color == DyeColor.WHITE && SpectrumShield.ACTIVE.get()) return SpectrumShield.color();
        return color.getTextureDiffuseColor();
    }
}
