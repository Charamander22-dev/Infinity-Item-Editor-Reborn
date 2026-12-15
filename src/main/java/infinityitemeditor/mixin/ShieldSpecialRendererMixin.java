package infinityitemeditor.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import infinityitemeditor.config.Config;
import infinityitemeditor.render.SpectrumShield;
import net.minecraft.client.model.object.equipment.ShieldModel;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BannerRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.ShieldSpecialRenderer;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Unit;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Objects;

/**
 * The original's Spectrum Shield: a shield named "Spectrum", "Creative" or "Chroma" always
 * draws its pattern layers, and its white layers cycle through the rainbow.
 */
@Mixin(ShieldSpecialRenderer.class)
public abstract class ShieldSpecialRendererMixin {
    @Shadow
    @Final
    private SpriteGetter sprites;
    @Shadow
    @Final
    private ShieldModel model;

    @Inject(method = "submit(Lnet/minecraft/core/component/DataComponentMap;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IIZI)V",
            at = @At("HEAD"), cancellable = true)
    private void infinityitemeditor$spectrum(DataComponentMap components, PoseStack poseStack, SubmitNodeCollector collector,
                                             int light, int overlay, boolean foil, int outline, CallbackInfo ci) {
        if (!Config.get().spectrumShieldEnabled || !SpectrumShield.isSpectrum(components)) return;
        ci.cancel();
        BannerPatternLayers patterns = components.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
        DyeColor baseColor = components.get(DataComponents.BASE_COLOR);
        collector.submitModel(model, Unit.INSTANCE, poseStack, light, overlay, -1, Sheets.SHIELD_BASE, sprites, outline);
        SpectrumShield.ACTIVE.set(Boolean.TRUE);
        try {
            BannerRenderer.submitPatterns(sprites, poseStack, collector, light, overlay, model, Unit.INSTANCE, false,
                    Objects.requireNonNullElse(baseColor, DyeColor.WHITE), patterns);
        } finally {
            SpectrumShield.ACTIVE.set(Boolean.FALSE);
        }
        if (foil) {
            collector.order(patterns.layers().size() + 2).submitModel(model, Unit.INSTANCE, poseStack, RenderTypes.patternedShieldGlint(),
                    light, overlay, -1, sprites.get(Sheets.SHIELD_BASE), 0);
        }
    }
}
