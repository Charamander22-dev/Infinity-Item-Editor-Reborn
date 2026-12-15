package infinityitemeditor.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix4f;
import infinityitemeditor.config.Config;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.PlayerHeadSpecialRenderer;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Spinning player head items (the original's HeadRenderer, which turned the head by
 * {@code millis / 30 % 360} degrees). Off unless spinningPlayerHeads is set in the config.
 */
@Mixin(PlayerHeadSpecialRenderer.class)
public abstract class PlayerHeadSpecialRendererMixin {
    @Unique
    private boolean infinityitemeditor$pushed;

    @Inject(method = "submit(Lnet/minecraft/client/renderer/PlayerSkinRenderCache$RenderInfo;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IIZI)V", at = @At("HEAD"))
    private void infinityitemeditor$spin(PlayerSkinRenderCache.@Nullable RenderInfo argument, PoseStack poseStack, SubmitNodeCollector collector,
                                         int light, int overlay, boolean foil, int outline, CallbackInfo ci) {
        infinityitemeditor$pushed = Config.get().spinningPlayerHeads;
        if (!infinityitemeditor$pushed) return;
        poseStack.pushPose();
        poseStack.mulPose(new Matrix4f().rotateY((float) Math.toRadians(Util.getMillis() / 30 % 360)));
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/PlayerSkinRenderCache$RenderInfo;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IIZI)V", at = @At("TAIL"))
    private void infinityitemeditor$spinEnd(PlayerSkinRenderCache.@Nullable RenderInfo argument, PoseStack poseStack, SubmitNodeCollector collector,
                                            int light, int overlay, boolean foil, int outline, CallbackInfo ci) {
        if (infinityitemeditor$pushed) poseStack.popPose();
        infinityitemeditor$pushed = false;
    }
}
