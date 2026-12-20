package infinityitemeditor.mixin;

import com.mojang.datafixers.util.Pair;
import infinityitemeditor.collection.VoidItems;
import infinityitemeditor.config.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * Instant packet-based Void capture: records custom items the exact moment they arrive over the
 * network (entity equipment, dropped items, item frames, item displays, projectiles, containers),
 * with {@link VoidItems#tick} kept as a periodic fallback.
 */
@Mixin(ClientPacketListener.class)
public abstract class VoidPacketCaptureMixin {
    @Inject(method = "handleSetEquipment", at = @At("TAIL"))
    private void infinityitemeditor$captureEquipment(ClientboundSetEquipmentPacket packet, CallbackInfo ci) {
        if (!Config.get().voidTabEnabled) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && packet.getEntity() == mc.player.getId()) return;
        List<ItemStack> batch = null;
        for (Pair<EquipmentSlot, ItemStack> pair : packet.getSlots()) {
            ItemStack stack = pair.getSecond();
            if (stack != null && !stack.isEmpty() && !stack.getComponentsPatch().isEmpty()) {
                if (batch == null) batch = new ArrayList<>();
                batch.add(stack);
            }
        }
        if (batch != null) VoidItems.recordBatch(batch);
    }

    @Inject(method = "handleSetEntityData", at = @At("TAIL"))
    private void infinityitemeditor$captureEntityData(ClientboundSetEntityDataPacket packet, CallbackInfo ci) {
        if (!Config.get().voidTabEnabled) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && packet.id() == mc.player.getId()) return;
        List<ItemStack> batch = null;
        for (SynchedEntityData.DataValue<?> val : packet.packedItems()) {
            if (val.value() instanceof ItemStack stack && !stack.isEmpty() && !stack.getComponentsPatch().isEmpty()) {
                if (batch == null) batch = new ArrayList<>();
                batch.add(stack);
            }
        }
        if (batch != null) VoidItems.recordBatch(batch);
    }

    @Inject(method = "handleContainerContent", at = @At("TAIL"))
    private void infinityitemeditor$captureContainerContent(ClientboundContainerSetContentPacket packet, CallbackInfo ci) {
        if (!Config.get().voidTabEnabled || packet.containerId() == 0) return;
        VoidItems.recordBatch(packet.items());
    }

    @Inject(method = "handleContainerSetSlot", at = @At("TAIL"))
    private void infinityitemeditor$captureContainerSlot(ClientboundContainerSetSlotPacket packet, CallbackInfo ci) {
        if (!Config.get().voidTabEnabled || packet.getContainerId() == 0) return;
        ItemStack stack = packet.getItem();
        if (stack != null && !stack.isEmpty() && !stack.getComponentsPatch().isEmpty()) {
            VoidItems.record(stack);
        }
    }
}
