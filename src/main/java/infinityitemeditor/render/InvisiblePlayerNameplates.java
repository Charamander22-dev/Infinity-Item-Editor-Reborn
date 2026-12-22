package infinityitemeditor.render;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Client-only nameplate passengers for players hidden by invisibility.
 * The marker armor stands have no visible model; their custom-name labels remain renderable.
 */
public final class InvisiblePlayerNameplates {
    private static final Map<UUID, ArmorStand> PLATES = new HashMap<>();
    private static Level activeLevel;

    private InvisiblePlayerNameplates() {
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

        Set<UUID> wanted = new HashSet<>();
        for (Player player : level.players()) {
            if (player == minecraft.player || !player.isInvisibleTo(minecraft.player)) continue;
            UUID uuid = player.getUUID();
            wanted.add(uuid);

            ArmorStand plate = PLATES.get(uuid);
            if (plate == null || plate.isRemoved()) {
                plate = new ArmorStand(EntityType.ARMOR_STAND, level);
                plate.setMarker(true);
                plate.setSmall(true);
                plate.setInvisible(true);
                plate.setInvulnerable(true);
                plate.setNoGravity(true);
                plate.setSilent(true);
                plate.setCustomName(player.getName());
                plate.setCustomNameVisible(true);
                if (!level.addFreshEntity(plate) || !plate.startRiding(player, true)) {
                    plate.discard();
                    continue;
                }
                PLATES.put(uuid, plate);
            } else {
                // Keep the label in sync if the server changes the player's profile display component.
                if (!player.getName().equals(plate.getCustomName())) {
                    plate.setCustomName(player.getName());
                }
                if (plate.getVehicle() != player) {
                    plate.stopRiding();
                    plate.startRiding(player, true);
                }
            }
        }

        PLATES.entrySet().removeIf(entry -> {
            if (wanted.contains(entry.getKey()) && !entry.getValue().isRemoved()) return false;
            entry.getValue().discard();
            return true;
        });
    }

    public static void clear() {
        for (ArmorStand plate : PLATES.values()) {
            if (!plate.isRemoved()) plate.discard();
        }
        PLATES.clear();
        activeLevel = null;
    }
}
