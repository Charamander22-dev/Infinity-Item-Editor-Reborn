package infinityitemeditor.mixin;

import infinityitemeditor.render.InvisiblePlayerNameplates;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/**
 * Captures the real player entity ID before LibsDisguises can replace that entity
 * with a mob spawn carrying a different UUID.
 */
@Mixin(ClientPacketListener.class)
public abstract class LibsDisguisesNameplateMixin {
    @Inject(method = "handleAddEntity", at = @At("TAIL"))
    private void infinityitemeditor$capturePlayerEntity(ClientboundAddEntityPacket packet, CallbackInfo ci) {
        if (packet.getType() != EntityType.PLAYER) return;

        Minecraft minecraft = Minecraft.getInstance();
        ClientPacketListener connection = (ClientPacketListener) (Object) this;
        UUID playerId = packet.getUUID();
        PlayerInfo info = connection.getPlayerInfo(playerId);
        if (info == null) return;

        InvisiblePlayerNameplates.rememberPlayerSpawn(
                packet.getId(), playerId, info.getProfile().getName());
    }
}
