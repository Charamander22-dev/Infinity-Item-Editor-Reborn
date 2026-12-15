package infinityitemeditor.mixin;

import infinityitemeditor.config.Config;
import infinityitemeditor.core.TextFormat;
import infinityitemeditor.players.PlayerInfo;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Avatar;
import net.minecraft.core.ClientAsset;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The original's player nameplate: a line from the player's info file shown under their name
 * when they are close (squared distance below 40, as in the original).
 */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
    private void infinityitemeditor$nameplate(Avatar entity, AvatarRenderState state, float partialTicks, CallbackInfo ci) {
        if (!(entity instanceof Player player)) return;
        // The original's PlayerLayer: a cape from the player's info file.
        if (Config.get().playerCapesEnabled && state.skin != null) {
            try {
                ClientAsset.Texture cape = PlayerInfo.getByUUID(player.getUUID()).getCape();
                if (cape != null) {
                    state.skin = new PlayerSkin(state.skin.body(), cape, state.skin.elytra() != null ? state.skin.elytra() : cape, state.skin.model(), state.skin.secure());
                    state.showCape = true;
                }
            } catch (RuntimeException e) {
                // Keep the player's own skin.
            }
        }
        if (!Config.get().playerNameplatesEnabled) return;
        if (state.distanceToCameraSq >= 40) return;
        try {
            String plate = PlayerInfo.getByUUID(player.getUUID()).getNamePlate();
            if (plate == null || plate.isEmpty()) return;
            Component line = TextFormat.parse(plate);
            state.scoreText = state.scoreText == null ? line : Component.empty().append(state.scoreText).append(" ").append(line);
            if (state.nameTagAttachment == null) {
                state.nameTagAttachment = entity.getAttachments().getNullable(net.minecraft.world.entity.EntityAttachment.NAME_TAG, 0, entity.getYRot(partialTicks));
            }
        } catch (RuntimeException e) {
            // A broken info file never stops a player from rendering.
        }
    }
}
