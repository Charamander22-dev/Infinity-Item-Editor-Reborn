package infinityitemeditor.collection;

import com.mojang.serialization.Dynamic;
import infinityitemeditor.InfinityItemEditor;
import infinityitemeditor.core.ItemData;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Item collections saved by the original mod, in infinityitemeditor-data/ItemCollections/*.nbt
 * (each holds "Name", "DataVersion" and an "Items" list). Their items are brought up to the
 * current version with the game's data fixer and shown, as the original did, as purple
 * shulker boxes of 27 items each, named "Name 1/3" and so on.
 */
public final class LegacyCollections {
    /** The version the original assumed for a file without DataVersion (DataSaveable.update). */
    private static final int DEFAULT_VERSION = 1343;
    /** DataSaveable.FORMAT_VERSION of the original. */
    private static final int FORMAT_VERSION = 1;
    private static final int PER_BOX = 27;
    private static List<ItemStack> boxes;

    private LegacyCollections() {
    }

    private static Path dir() {
        return FabricLoader.getInstance().getGameDir().resolve(InfinityItemEditor.MODID + "-data").resolve("ItemCollections");
    }

    /** The collections as shulker boxes. Read once, then cached; call {@link #reload()} to read again. */
    public static List<ItemStack> boxes() {
        if (boxes == null) boxes = load();
        return boxes;
    }

    public static void reload() {
        boxes = null;
    }

    /**
     * Saves items as a new collection file in the same format (the original's debug key, which
     * turned a held purple shulker box into a collection). Returns false if nothing was saved.
     */
    public static boolean save(String name, List<ItemStack> items) {
        if (items.isEmpty()) return false;
        CompoundTag nbt = new CompoundTag();
        nbt.putString("Name", name);
        // The original's DataSaveable header: times, creator, format and data version.
        long now = System.currentTimeMillis();
        nbt.putLong("CreatedAt", now);
        nbt.putLong("ModifiedAt", now);
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        java.util.UUID creator = mc.player != null ? mc.player.getUUID() : new java.util.UUID(0L, 0L);
        nbt.put("CreatedBy", new net.minecraft.nbt.IntArrayTag(net.minecraft.core.UUIDUtil.uuidToIntArray(creator)));
        nbt.putInt("FormatVersion", FORMAT_VERSION);
        nbt.putInt("DataVersion", SharedConstants.getCurrentVersion().dataVersion().version());
        ListTag list = new ListTag();
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) list.add(ItemData.toTag(stack));
        }
        nbt.put("Items", list);
        try {
            Files.createDirectories(dir());
            NbtIo.writeCompressed(nbt, dir().resolve(java.util.UUID.randomUUID() + ".nbt"));
            reload();
            return true;
        } catch (Exception e) {
            InfinityItemEditor.LOGGER.warn("Could not save item collection {}: {}", name, e.toString());
            return false;
        }
    }

    private static List<ItemStack> load() {
        List<ItemStack> result = new ArrayList<>();
        Path dir = dir();
        if (!Files.isDirectory(dir)) return result;
        try (Stream<Path> files = Files.list(dir)) {
            for (Path file : files.sorted().toList()) {
                if (!Files.isRegularFile(file)) continue;
                try {
                    result.addAll(fromFile(file));
                } catch (Exception e) {
                    InfinityItemEditor.LOGGER.warn("Could not read item collection {}: {}", file.getFileName(), e.toString());
                }
            }
        } catch (Exception e) {
            InfinityItemEditor.LOGGER.warn("Could not list item collections: {}", e.toString());
        }
        return result;
    }

    private static List<ItemStack> fromFile(Path file) throws Exception {
        CompoundTag nbt = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
        String name = nbt.getStringOr("Name", file.getFileName().toString().replaceFirst("\\.nbt$", ""));
        int version = nbt.getIntOr("DataVersion", DEFAULT_VERSION);
        int current = SharedConstants.getCurrentVersion().dataVersion().version();
        List<ItemStack> items = new ArrayList<>();
        ListTag list = nbt.getListOrEmpty("Items");
        for (Tag element : list) {
            if (!(element instanceof CompoundTag itemTag)) continue;
            try {
                Tag fixed = DataFixers.getDataFixer()
                        .update(References.ITEM_STACK, new Dynamic<>(NbtOps.INSTANCE, (Tag) itemTag), version, current)
                        .getValue();
                ItemData.fromTag(fixed).result().ifPresent(stack -> {
                    if (!stack.isEmpty()) items.add(stack);
                });
            } catch (RuntimeException e) {
                // An item that no longer exists: skip it, keep the rest.
            }
        }
        List<ItemStack> result = new ArrayList<>();
        int count = (items.size() + PER_BOX - 1) / PER_BOX;
        for (int i = 0; i < count; i++) {
            List<ItemStack> part = items.subList(i * PER_BOX, Math.min(items.size(), (i + 1) * PER_BOX));
            ItemStack box = new ItemStack(ItemData.itemById("minecraft:purple_shulker_box").orElse(Items.SHULKER_BOX));
            box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(new ArrayList<>(part)));
            box.set(DataComponents.CUSTOM_NAME, Component.literal(name + " " + (i + 1) + "/" + count));
            result.add(box);
        }
        return result;
    }
}
