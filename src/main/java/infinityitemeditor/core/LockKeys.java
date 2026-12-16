package infinityitemeditor.core;

import net.minecraft.advancements.predicates.ItemPredicate;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.LockCode;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.TypedEntityData;
import org.jspecify.annotations.Nullable;

/**
 * Builds the key that opens a locked container. A lock (minecraft:lock, on the item or in its
 * block_entity_data) is an item predicate: which items, how many, and components the key must
 * have exactly. The key gets the first allowed item, a matching count, and those components.
 * Partial "predicates" (enchantment ranges and such) cannot always be met, so they are reported.
 */
public final class LockKeys {
    private LockKeys() {
    }

    /** The key, plus whether the lock also has partial predicates the key may not meet. */
    public record Key(ItemStack stack, boolean partialIgnored) {
    }

    /** The lock on an item: its own lock component, or the one in its block entity data. */
    public static @Nullable LockCode lockOf(ItemStack stack) {
        LockCode own = stack.get(DataComponents.LOCK);
        if (own != null && own != LockCode.NO_LOCK) return own;
        TypedEntityData<?> data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if (data == null || !data.contains("lock")) return null;
        var tag = data.copyTagWithoutId().get("lock");
        if (tag == null) return null;
        return LockCode.CODEC.parse(ItemData.ops(), tag).result().orElse(null);
    }

    /**
     * A lock that only this key opens: the key's item, any count, and every component the key
     * has beyond its item's defaults (name, lore, custom data...), matched exactly.
     */
    public static LockCode lockMatching(ItemStack key) {
        var exact = net.minecraft.core.component.DataComponentExactPredicate.allOf(key.getComponentsPatch().split().added()
                .filter(type -> !type.isTransient()));
        return new LockCode(new ItemPredicate(
                java.util.Optional.of(net.minecraft.core.HolderSet.direct(key.getItem().builtInRegistryHolder())),
                net.minecraft.advancements.predicates.MinMaxBounds.Ints.ANY,
                new net.minecraft.advancements.predicates.DataComponentMatchers(exact, java.util.Map.of())));
    }

    /**
     * A new key: a tripwire hook with the given name, a gray lore line and a random id in its
     * custom data, so a renamed hook cannot copy it.
     */
    public static ItemStack newKey(String name) {
        ItemStack key = new ItemStack(Items.TRIPWIRE_HOOK);
        String shown = name == null || name.isBlank() ? "Container Key" : name;
        key.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal(shown)
                .withStyle(s -> s.withItalic(false).withColor(net.minecraft.ChatFormatting.GOLD)));
        key.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(java.util.List.of(
                net.minecraft.network.chat.Component.literal("Opens a locked container")
                        .withStyle(s -> s.withItalic(false).withColor(net.minecraft.ChatFormatting.GRAY)))));
        net.minecraft.nbt.CompoundTag id = new net.minecraft.nbt.CompoundTag();
        id.putString("infinityitemeditor_key", java.util.UUID.randomUUID().toString().substring(0, 8));
        key.set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(id));
        return key;
    }

    /** Whether a placed copy of this item is a container that keeps a lock. */
    public static boolean canLock(ItemStack stack) {
        if (!(stack.getItem() instanceof net.minecraft.world.item.BlockItem block)) return false;
        if (!(block.getBlock() instanceof net.minecraft.world.level.block.EntityBlock entity)) return false;
        try {
            var be = entity.newBlockEntity(net.minecraft.core.BlockPos.ZERO, block.getBlock().defaultBlockState());
            return be instanceof net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static @Nullable Key keyFor(ItemStack locked) {
        LockCode lock = lockOf(locked);
        if (lock == null) return null;
        ItemPredicate p = lock.predicate();
        Item item = p.items()
                .flatMap(set -> set.stream().findFirst())
                .map(Holder::value)
                .orElse(Items.TRIPWIRE_HOOK);
        ItemStack key = new ItemStack(item);
        key.applyComponents(p.components().exact().asPatch());
        int max = Math.max(1, key.getMaxStackSize());
        int count = p.count().min().orElse(1);
        int upper = p.count().max().orElse(max);
        count = Math.max(1, Math.min(count, Math.min(upper, max)));
        key.setCount(count);
        return new Key(key, !p.components().partial().isEmpty());
    }
}
