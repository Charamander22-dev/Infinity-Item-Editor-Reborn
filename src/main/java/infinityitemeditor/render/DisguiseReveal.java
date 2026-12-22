package infinityitemeditor.render;

import infinityitemeditor.config.Config;
import infinityitemeditor.core.InventoryCopy;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reveals the real player username above disguised mobs (e.g. LibsDisguises).
 * Fast path matches the entity UUID against the online player list; when the server spoofs
 * the entity UUID as well, uses a throttled op NBT query (same mechanism as PotionHitLog)
 * and caches the result per entity ID.
 */
public final class DisguiseReveal {
    private static final double QUERY_RANGE_SQ = 36.0 * 36.0;
    private static final long QUERY_INTERVAL_MS = 120L;
    private static final int MAX_CACHE = 512;

    private static ClientLevel lastLevel;
    private static final Map<Integer, String> CACHE = new ConcurrentHashMap<>();
    private static final Set<Integer> IN_FLIGHT = ConcurrentHashMap.newKeySet();
    private static long nextQueryMs = 0L;

    private DisguiseReveal() {}

    public static void extract(LivingEntity entity, LivingEntityRenderState state, float partialTicks) {
        if (!Config.get().disguiseNametagsEnabled) return;
        if (entity instanceof Player) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.getConnection() == null) return;
        if (mc.level != lastLevel) {
            lastLevel = mc.level;
            CACHE.clear();
            IN_FLIGHT.clear();
        }
        if (state.distanceToCameraSq > QUERY_RANGE_SQ) return;

        String realName = resolveRealPlayerName(mc, entity);
        if (realName == null || realName.isEmpty()) return;

        state.nameTag = Component.literal("[Disguise] ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(realName).withStyle(ChatFormatting.YELLOW));
        if (state.nameTagAttachment == null) {
            state.nameTagAttachment = entity.getAttachments().getNullable(
                    EntityAttachment.NAME_TAG, 0, entity.getYRot(partialTicks));
        }
    }

    private static String resolveRealPlayerName(Minecraft mc, LivingEntity entity) {
        // 1) Fast path: disguised entity kept the player's real UUID
        PlayerInfo direct = mc.getConnection().getPlayerInfo(entity.getUUID());
        if (direct != null && direct.getProfile() != null) {
            return direct.getProfile().name();
        }

        // 2) Cached server-query result ("" = confirmed normal mob)
        int id = entity.getId();
        String cached = CACHE.get(id);
        if (cached != null) return cached;

        // 3) Throttled op NBT query when LibsDisguises spoofed the UUID too
        if (!InventoryCopy.canFetch(mc)) return null;
        long now = System.currentTimeMillis();
        if (now < nextQueryMs || !IN_FLIGHT.add(id)) return null;
        nextQueryMs = now + QUERY_INTERVAL_MS;
        if (CACHE.size() > MAX_CACHE) CACHE.clear();

        mc.getConnection().getDebugQueryHandler().queryEntityTag(id, tag -> {
            IN_FLIGHT.remove(id);
            String name = extractPlayerName(mc, tag);
            CACHE.put(id, name == null ? "" : name);
        });
        return null;
    }

    private static String extractPlayerName(Minecraft mc, CompoundTag tag) {
        if (tag == null) return null;
        boolean isPlayer = tag.contains("playerGameType")
                || tag.contains("abilities")
                || (tag.contains("Inventory") && tag.contains("XpLevel"));
        if (!isPlayer) return null;
        UUID uuid = tag.getIntArray("UUID").map(UUIDUtil::uuidFromIntArray).orElse(null);
        if (uuid != null && mc.getConnection() != null) {
            PlayerInfo info = mc.getConnection().getPlayerInfo(uuid);
            if (info != null && info.getProfile() != null) {
                return info.getProfile().name();
            }
            return uuid.toString();
        }
        return null;
    }
}
