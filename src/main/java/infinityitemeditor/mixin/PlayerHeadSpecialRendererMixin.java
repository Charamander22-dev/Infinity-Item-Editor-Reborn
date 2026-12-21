package infinityitemeditor.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import infinityitemeditor.config.Config;
import infinityitemeditor.gui.screen.HeadCollectionScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.PlayerHeadSpecialRenderer;
import net.minecraft.util.Util;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Spinning player head items (the original's HeadRenderer, which turned the head by
 * {@code millis / 30 % 360} degrees). Off by default, always disabled inside HeadCollectionScreen,
 * and centered around (0.5, 0, 0.5) so heads spin in place instead of orbiting off-center.
 */
@Mixin(PlayerHeadSpecialRenderer.class)
public abstract class PlayerHeadSpecialRendererMixin {
    @Unique
    private boolean infinityitemeditor$pushed;

    @Inject(method = "submit(Lnet/minecraft/client/renderer/PlayerSkinRenderCache$RenderInfo;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IIZI)V", at = @At("HEAD"))
    private void infinityitemeditor$spin(PlayerSkinRenderCache.@Nullable RenderInfo argument, PoseStack poseStack, SubmitNodeCollector collector,
                                         int light, int overlay, boolean foil, int outline, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        boolean inHeadDb = mc.gui != null && mc.gui.screen() instanceof HeadCollectionScreen;
        infinityitemeditor$pushed = Config.get().spinningPlayerHeads && !inHeadDb;
        if (!infinityitemeditor$pushed) return;
        poseStack.pushPose();
        poseStack.translate(0.5f, 0.0f, 0.5f);
        poseStack.mulPose(new Matrix4f().rotateY((float) Math.toRadians(Util.getMillis() / 30 % 360)));
        poseStack.translate(-0.5f, 0.0f, -0.5f);
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/PlayerSkinRenderCache$RenderInfo;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IIZI)V", at = @At("TAIL"))
    private void infinityitemeditor$spinEnd(PlayerSkinRenderCache.@Nullable RenderInfo argument, PoseStack poseStack, SubmitNodeCollector collector,
                                            int light, int overlay, boolean foil, int outline, CallbackInfo ci) {
        if (infinityitemeditor$pushed) poseStack.popPose();
        infinityitemeditor$pushed = false;
    }
}
