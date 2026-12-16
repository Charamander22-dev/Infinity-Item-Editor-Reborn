package infinityitemeditor.core;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.TypedEntityData;

import java.util.ArrayList;
import java.util.Optional;
import java.util.Set;

/**
 * Picks a mob as its own spawn egg carrying the mob's full data (name, equipment, variant, effects,
 * attributes...). Vanilla's pick-with-data only does this for player-like entities.
 */
public final class EntityEggs {
    /** Data that belongs to this one entity in this world, not to the kind of mob it is. */
    private static final Set<String> PER_INSTANCE = Set.of("id", "UUID", "Pos", "Motion", "Rotation", "FallDistance",
            "fall_distance", "Fire", "Air", "OnGround", "PortalCooldown", "HurtTime", "HurtByTimestamp", "DeathTime",
            "Brain", "Owner", "owner", "last_hurt_by_player", "last_hurt_by_player_memory_time", "last_hurt_by_mob",
            "ticks_since_last_hurt_by_mob", "sleeping_pos", "Leash", "leash", "Passengers", "WorldUUIDLeast", "WorldUUIDMost");

    private EntityEggs() {
    }

    /**
     * Starts the pick. Returns false when it cannot be done here (no op, no egg for this mob), so
     * the caller falls back to vanilla.
     */
    public static boolean pick(Minecraft mc, Entity target) {
        if (mc.getConnection() == null || !InventoryCopy.canFetch(mc)) return false;
        EntityType<?> type = target.getType();
        Optional<Holder<Item>> egg = SpawnEggItem.byId(type);
        if (egg.isEmpty()) return false;
        Component name = target.getName();
        Component customName = target.getCustomName();
        mc.getConnection().getDebugQueryHandler().queryEntityTag(target.getId(), tag -> {
            ItemStack stack = new ItemStack(egg.get());
            // A named mob gives an egg with its name, shown as the mob shows it (not in italics).
            if (customName != null) {
                stack.set(DataComponents.CUSTOM_NAME, customName.copy().withStyle(style -> style.withItalic(false)));
            }
            if (tag != null) {
                CompoundTag data = tag.copy();
                for (String key : new ArrayList<>(data.keySet())) {
                    if (PER_INSTANCE.contains(key) || key.startsWith("Paper.") || key.startsWith("Spigot.")
                            || key.startsWith("Bukkit.")) {
                        data.remove(key);
                    }
                }
                if (!data.isEmpty()) stack.set(DataComponents.ENTITY_DATA, TypedEntityData.of(type, data));
            }
            ItemStack valid = ItemStack.validateStrict(stack).result().orElse(new ItemStack(egg.get()));
            if (ItemActions.give(valid) && mc.player != null) {
                mc.player.sendOverlayMessage(Component.translatable(tag != null ? "gui.pickdata.entity" : "gui.pickdata.entity.plain", name));
            }
        });
        return true;
    }
}
