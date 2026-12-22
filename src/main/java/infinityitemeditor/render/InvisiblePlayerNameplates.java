package infinityitemeditor.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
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
 * A LibsDisguises mob replacement keeps the player's entity ID but has a different UUID.
 * We remember the ID when the real player spawn arrives, then follow that ID after the
 * server replaces the player entity with its disguised mob.
 */
public final class InvisiblePlayerNameplates {
    private static final Map<UUID, ArmorStand> PLAYER_PLATES = new HashMap<>();
    private static final Map<Integer, TrackedPlayer> PLAYER_ENTITIES = new HashMap<>();
    private static final Map<Integer, ArmorStand> DISGUISE_PLATES = new HashMap<>();
    private static Level activeLevel;
    private static long clientTick;

    private InvisiblePlayerNameplates() {
    }

    /** Called by the packet mixin after a real player entity spawn is handled. */
    public static void rememberPlayerSpawn(int entityId, UUID playerId, String playerName) {
        if (playerName == null || playerName.isBlank()) return;
        PLAYER_ENTITIES.put(entityId, new TrackedPlayer(playerId, playerName, clientTick));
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
        Set<UUID> wantedPlayers = new HashSet<>();
        for (Player player : level.players()) {
            if (player == minecraft.player || !player.isInvisibleTo(minecraft.player)) continue;
            UUID uuid = player.getUUID();
            wantedPlayers.add(uuid);

            ArmorStand plate = PLAYER_PLATES.get(uuid);
            if (plate == null || plate.isRemoved()) {
                plate = createPlate(level, player.getName());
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

            // Keep a short grace period because LibsDisguises destroys and respawns the same
            // entity ID when applying or removing a disguise.
            if (entity == null) return clientTick - tracked.lastSeenTick > 100;
            tracked.lastSeenTick = clientTick;

            // A normal player entity already renders its own name. Never add a second label.
            if (entity instanceof Player || !(entity instanceof LivingEntity)) {
                removeDisguisePlate(entityId);
                return false;
            }

            wantedDisguises.add(entityId);
            ArmorStand plate = DISGUISE_PLATES.get(entityId);
            if (plate == null || plate.isRemoved()) {
                plate = createPlate(level, net.minecraft.network.chat.Component.literal(tracked.name));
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

    private static ArmorStand createPlate(Level level, net.minecraft.network.chat.Component name) {
        ArmorStand plate = new ArmorStand(level, 0, 0, 0);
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
        activeLevel = null;
        clientTick = 0;
    }

    private static final class TrackedPlayer {
        private final UUID playerId;
        private final String name;
        private long lastSeenTick;

        private TrackedPlayer(UUID playerId, String name, long lastSeenTick) {
            this.playerId = playerId;
            this.name = name;
            this.lastSeenTick = lastSeenTick;
        }
    }
}
