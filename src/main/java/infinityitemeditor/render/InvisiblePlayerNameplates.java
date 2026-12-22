package infinityitemeditor.render;

import infinityitemeditor.core.InventoryCopy;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Client-only nameplates for invisible players and LibsDisguises mob disguises.
 *
 * LibsDisguises keeps the disguised player's entity ID when it spawns the replacement mob,
 * while assigning the replacement a different UUID. Remembering the original player spawn
 * lets the client follow that entity ID after the replacement arrives.
 */
public final class InvisiblePlayerNameplates {
    private static final Map<UUID, ArmorStand> PLAYER_PLATES = new HashMap<>();
    private static final Map<Integer, TrackedPlayer> PLAYER_ENTITIES = new HashMap<>();
    private static final Map<Integer, ArmorStand> DISGUISE_PLATES = new HashMap<>();
    /** Mobs the server has already been asked about, so each is asked once. */
    private static final Set<Integer> ASKED = new HashSet<>();
    private static long askedAt;
    private static boolean waiting;
    private static Level activeLevel;
    private static long clientTick;

    private InvisiblePlayerNameplates() {
    }

    /** Called by the packet mixin after a real player entity spawn is handled. */
    public static void rememberPlayerSpawn(int entityId, UUID playerId, String playerName) {
        if (playerName == null || playerName.isBlank()) return;
        ASKED.remove(entityId);
        PLAYER_ENTITIES.put(entityId, new TrackedPlayer(playerName, clientTick));
    }

    public static void tick(Minecraft minecraft, boolean enabled) {
        if (minecraft.level == null || minecraft.player == null) {
            clear();
            return;
        }

        Level level = minecraft.level;
        if (activeLevel != level) {
            clear();
            activeLevel = level;
        }

        if (!enabled) {
            clear();
            return;
        }

        clientTick++;
        askServer(minecraft);
        Set<UUID> wantedPlayers = new HashSet<>();
        for (Player player : level.players()) {
            if (player == minecraft.player || !player.isInvisibleTo(minecraft.player)) continue;

            UUID uuid = player.getUUID();
            wantedPlayers.add(uuid);
            ArmorStand plate = PLAYER_PLATES.get(uuid);
            if (plate == null || plate.isRemoved()) {
                plate = createPlate(level, player.getX(), player.getY(), player.getZ(), player.getName());
                if (!level.addFreshEntity(plate) || !plate.startRiding(player)) {
                    plate.discard();
                    continue;
                }
                PLAYER_PLATES.put(uuid, plate);
            } else {
                updatePlate(plate, player.getName(), player);
            }
        }

        PLAYER_PLATES.entrySet().removeIf(entry -> {
            if (wantedPlayers.contains(entry.getKey()) && !entry.getValue().isRemoved()) return false;
            discard(entry.getValue());
            return true;
        });

        Set<Integer> wantedDisguises = new HashSet<>();
        PLAYER_ENTITIES.entrySet().removeIf(entry -> {
            int entityId = entry.getKey();
            TrackedPlayer tracked = entry.getValue();
            Entity entity = level.getEntity(entityId);

            // LibsDisguises can destroy and respawn the same entity ID while changing disguises.
            // Keep the association briefly across that remove/spawn gap.
            if (entity == null) return clientTick - tracked.lastSeenTick > 100;
            tracked.lastSeenTick = clientTick;

            // Ordinary players render their own name. Only create a plate for a replacement mob.
            if (entity instanceof Player || !(entity instanceof LivingEntity)) {
                removeDisguisePlate(entityId);
                return false;
            }

            wantedDisguises.add(entityId);
            ArmorStand plate = DISGUISE_PLATES.get(entityId);
            if (plate == null || plate.isRemoved()) {
                plate = createPlate(level, entity.getX(), entity.getY(), entity.getZ(),
                        net.minecraft.network.chat.Component.literal(tracked.name));
                if (!level.addFreshEntity(plate) || !plate.startRiding(entity)) {
                    plate.discard();
                    return false;
                }
                DISGUISE_PLATES.put(entityId, plate);
            } else {
                updatePlate(plate, net.minecraft.network.chat.Component.literal(tracked.name), entity);
            }
            return false;
        });

        DISGUISE_PLATES.entrySet().removeIf(entry -> {
            if (wantedDisguises.contains(entry.getKey()) && !entry.getValue().isRemoved()) return false;
            discard(entry.getValue());
            return true;
        });
    }

    /**
     * For mobs that were already disguised when they came into view: with op, the server's
     * data for the entity says whether it is really a player. One request at a time, because
     * the query handler keeps a single callback.
     */
    private static void askServer(Minecraft minecraft) {
        if (minecraft.getConnection() == null || !InventoryCopy.canFetch(minecraft) || InventoryCopy.busy()) return;
        long since = clientTick - askedAt;
        if (since < 10 || waiting && since < 60) return;
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            int id = entity.getId();
            if (!(entity instanceof LivingEntity) || entity instanceof Player
                    || PLAYER_PLATES.containsValue(entity) || DISGUISE_PLATES.containsValue(entity)
                    || PLAYER_ENTITIES.containsKey(id) || ASKED.contains(id)
                    || entity.distanceToSqr(minecraft.player) > 64 * 64) continue;
            Level level = minecraft.level;
            askedAt = clientTick;
            waiting = true;
            minecraft.getConnection().getDebugQueryHandler().queryEntityTag(id, tag -> {
                waiting = false;
                if (minecraft.level != level || tag == null) return;
                ASKED.add(id);
                String name = playerName(minecraft, tag);
                if (name != null) rememberPlayerSpawn(id, null, name);
            });
            return;
        }
    }

    /** The name in the player list for this entity data, or null if it is not a listed player. */
    private static String playerName(Minecraft minecraft, CompoundTag tag) {
        if (!tag.contains("playerGameType") || minecraft.getConnection() == null) return null;
        UUID uuid = tag.getIntArray("UUID").map(UUIDUtil::uuidFromIntArray).orElse(null);
        PlayerInfo info = uuid == null ? null : minecraft.getConnection().getPlayerInfo(uuid);
        return info == null ? null : info.getProfile().name();
    }

    private static ArmorStand createPlate(Level level, double x, double y, double z,
                                          net.minecraft.network.chat.Component name) {
        ArmorStand plate = new ArmorStand(level, x, y, z);
        plate.setInvisible(true);
        plate.setNoBasePlate(true);
        plate.setNoGravity(true);
        plate.setSilent(true);
        plate.setCustomName(name);
        plate.setCustomNameVisible(true);
        return plate;
    }

    private static void updatePlate(ArmorStand plate, net.minecraft.network.chat.Component name, Entity vehicle) {
        if (!name.equals(plate.getCustomName())) plate.setCustomName(name);
        if (plate.getVehicle() != vehicle) {
            plate.stopRiding();
            plate.startRiding(vehicle);
        }
    }

    private static void removeDisguisePlate(int entityId) {
        ArmorStand plate = DISGUISE_PLATES.remove(entityId);
        if (plate != null) discard(plate);
    }

    private static void discard(ArmorStand plate) {
        if (!plate.isRemoved()) plate.discard();
    }

    public static void clear() {
        PLAYER_PLATES.values().forEach(InvisiblePlayerNameplates::discard);
        DISGUISE_PLATES.values().forEach(InvisiblePlayerNameplates::discard);
        PLAYER_PLATES.clear();
        DISGUISE_PLATES.clear();
        PLAYER_ENTITIES.clear();
        ASKED.clear();
        waiting = false;
        askedAt = 0;
        activeLevel = null;
        clientTick = 0;
    }

    private static final class TrackedPlayer {
        private final String name;
        private long lastSeenTick;

        private TrackedPlayer(String name, long lastSeenTick) {
            this.name = name;
            this.lastSeenTick = lastSeenTick;
        }
    }
}
